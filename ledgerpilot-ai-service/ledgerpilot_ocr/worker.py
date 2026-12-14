"""Isolated, time-bounded parser/OCR child. Only structured JSON goes to stdout."""
import io
import json
import os
import shutil
import subprocess
import sys
import tempfile
import warnings
from pathlib import Path

from PIL import Image, ImageOps
from pypdf import PdfReader
from pypdf.generic import DictionaryObject, ArrayObject, IndirectObject
import pypdf.filters

from .extraction import candidates

MAX_PIXELS = 12_000_000
MAX_PAGES = 10
Image.MAX_IMAGE_PIXELS = MAX_PIXELS
pypdf.filters.ZLIB_MAX_OUTPUT_LENGTH = 16_000_000
FORBIDDEN = {"/JavaScript", "/JS", "/A", "/AA", "/OpenAction", "/EF", "/EmbeddedFiles", "/EmbeddedFile", "/AcroForm", "/Launch", "/XFA", "/RichMedia", "/URI", "/SubmitForm", "/ImportData"}


class DocumentSafetyError(ValueError):
    def __init__(self, code):
        super().__init__(code)
        self.code=code


def recognized_lines(engine,image,rotation=0):
    import numpy as np
    rotated=image.rotate(rotation,expand=True) if rotation else image
    result,_=engine(np.asarray(rotated))
    lines=[]
    for box,text,score in result or []:
        points=[]
        layout=[]
        for x,y in box:
            x,y=float(x)/rotated.width,float(y)/rotated.height
            layout.append([round(max(0,min(1,x)),5),round(max(0,min(1,y)),5)])
            if rotation==90:x,y=1-y,x
            elif rotation==270:x,y=y,1-x
            points.append([round(max(0,min(1,x)),5),round(max(0,min(1,y)),5)])
        lines.append({'text':str(text)[:2000],'confidence':round(max(0,min(1,float(score))),4),'box':points,'layoutBox':layout,'_upright':(max(p[0] for p in box)-min(p[0] for p in box))>=(max(p[1] for p in box)-min(p[1] for p in box))})
    if len(lines)>2000:raise ValueError('OCR text limit')
    return lines


def recognition_quality(lines):
    return sum(sum(c.isalnum() for c in line['text'])*line['confidence']*(1 if line.get('_upright',True) else .1) for line in lines)


def safe_image(data: bytes, media: str) -> Image.Image:
    if media == "image/png" and (not data.startswith(b"\x89PNG\r\n\x1a\n") or data[-8:-4] != b"IEND"):
        raise ValueError("Invalid PNG boundary")
    if media == "image/jpeg" and (not data.startswith(b"\xff\xd8\xff") or not data.endswith(b"\xff\xd9")):
        raise ValueError("Invalid JPEG boundary")
    with warnings.catch_warnings():
        warnings.simplefilter("error", Image.DecompressionBombWarning)
        with Image.open(io.BytesIO(data)) as image:
            if image.format != {"image/png": "PNG", "image/jpeg": "JPEG"}[media]:
                raise ValueError("Content mismatch")
            if image.width * image.height > MAX_PIXELS or getattr(image, "n_frames", 1) != 1:
                raise ValueError("Image limit")
            image.verify()
        with Image.open(io.BytesIO(data)) as image:
            result = ImageOps.exif_transpose(image).convert("RGB")
            result.thumbnail((2000, 2000))
            return result.copy()


def safe_pdf(path: Path) -> PdfReader:
    data = path.read_bytes()
    if not data.startswith(b"%PDF-") or not data.rstrip().endswith(b"%%EOF"):
        raise ValueError("Invalid PDF boundary")
    reader = PdfReader(path, strict=True)
    if reader.is_encrypted or not 1 <= len(reader.pages) <= MAX_PAGES:
        raise DocumentSafetyError("PDF_ENCRYPTED" if reader.is_encrypted else "PDF_PAGE_LIMIT")
    seen = set()
    remaining = 100_000

    def inspect(value, depth=0):
        nonlocal remaining
        remaining -= 1
        if remaining < 0 or depth > 60:
            raise ValueError("PDF structure limit")
        if isinstance(value, IndirectObject):
            key = (value.idnum, value.generation)
            if key in seen:
                return
            seen.add(key)
            inspect(value.get_object(), depth + 1)
        elif isinstance(value, DictionaryObject):
            if FORBIDDEN.intersection(map(str, value.keys())):
                raise DocumentSafetyError("PDF_ACTIVE_CONTENT")
            if str(value.get("/S", "")) in {"/JavaScript", "/Launch", "/URI", "/GoToR", "/GoToE", "/SubmitForm", "/ImportData", "/Rendition"}:
                raise DocumentSafetyError("PDF_ACTIVE_CONTENT")
            if str(value.get("/Type", "")) == "/Filespec":
                raise DocumentSafetyError("PDF_ACTIVE_CONTENT")
            for item in value.values():
                inspect(item, depth + 1)
        elif isinstance(value, ArrayObject):
            for item in value:
                inspect(item, depth + 1)

    inspect(reader.trailer)
    return reader


def render(path: Path, media: str, directory: Path) -> list[Image.Image]:
    if media != "application/pdf":
        return [safe_image(path.read_bytes(), media)]
    reader = safe_pdf(path)
    poppler = os.environ.get("PDFTOPPM_PATH") or shutil.which("pdftoppm")
    if not poppler:
        raise FileNotFoundError("PDF renderer unavailable")
    images = []
    for number in range(1, len(reader.pages) + 1):
        prefix = directory / f"page-{number}"
        subprocess.run([poppler, "-f", str(number), "-l", str(number), "-singlefile", "-scale-to", "2000", "-png", str(path), str(prefix)],
                       check=True, timeout=15, capture_output=True,
                       creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        with Image.open(prefix.with_suffix(".png")) as image:
            if image.width * image.height > MAX_PIXELS:
                raise ValueError("Rendered pixel limit")
            images.append(image.convert("RGB").copy())
    return images


def process(path: Path, media: str) -> dict:
    with tempfile.TemporaryDirectory(prefix="ledgerpilot-render-") as temporary:
        try:
            images = render(path, media, Path(temporary))
        except (FileNotFoundError, subprocess.TimeoutExpired):
            return {"ok": False, "code": "RENDERER_UNAVAILABLE", "retryable": True, "safe": False}
        except DocumentSafetyError as error:
            return {"ok": False, "code": error.code, "retryable": False, "safe": False}
        except Exception:
            return {"ok": False, "code": "UNSAFE_OR_INVALID_DOCUMENT", "retryable": False, "safe": False}
        try:
            import numpy as np
            import onnxruntime
            onnxruntime.disable_telemetry_events()
            from rapidocr_onnxruntime import RapidOCR
            engine = RapidOCR(intra_op_num_threads=2, inter_op_num_threads=1)
            pages = []
            extra_passes=4
            for number,image in enumerate(images,1):
                lines=recognized_lines(engine,image)
                chosen_rotation=0
                # Bounded local orientation fallback only for poor/near-empty recognition.
                if recognition_quality(lines)<30 or (lines and sum(l['confidence'] for l in lines)/len(lines)<.7):
                    for angle in (90,270):
                        if extra_passes<=0:break
                        extra_passes-=1
                        alternate=recognized_lines(engine,image,angle)
                        if recognition_quality(alternate)>recognition_quality(lines)*1.15:
                            lines=alternate;chosen_rotation=angle
                for line in lines:line.pop('_upright',None)
                pages.append({'number':number,'width':image.width,'height':image.height,'ocrRotation':chosen_rotation,'lines':lines})
            return {"ok": True, "safe": True, "result": candidates(pages)}
        except Exception:
            return {"ok": False, "code": "OCR_FAILED", "retryable": True, "safe": True}


if __name__ == "__main__":
    print(json.dumps(process(Path(sys.argv[1]), sys.argv[2]), separators=(",", ":")))
