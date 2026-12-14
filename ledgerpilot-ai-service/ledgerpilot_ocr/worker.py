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
        raise ValueError("PDF page/encryption limit")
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
                raise ValueError("Active PDF content")
            if str(value.get("/S", "")) in {"/JavaScript", "/Launch", "/URI", "/GoToR", "/GoToE", "/SubmitForm", "/ImportData", "/Rendition"}:
                raise ValueError("Active PDF action")
            if str(value.get("/Type", "")) == "/Filespec":
                raise ValueError("Embedded file")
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
        except Exception:
            return {"ok": False, "code": "UNSAFE_OR_INVALID_DOCUMENT", "retryable": False, "safe": False}
        try:
            import numpy as np
            import onnxruntime
            onnxruntime.disable_telemetry_events()
            from rapidocr_onnxruntime import RapidOCR
            engine = RapidOCR(intra_op_num_threads=2, inter_op_num_threads=1)
            pages = []
            for number, image in enumerate(images, 1):
                result, _ = engine(np.asarray(image))
                lines = []
                for box, text, score in result or []:
                    lines.append({"text": str(text)[:2000], "confidence": round(max(0, min(1, float(score))), 4),
                                  "box": [[round(max(0, min(1, float(x) / image.width)), 5), round(max(0, min(1, float(y) / image.height)), 5)] for x, y in box]})
                if len(lines) > 2000:
                    raise ValueError("OCR text limit")
                pages.append({"number": number, "width": image.width, "height": image.height, "lines": lines})
            return {"ok": True, "safe": True, "result": candidates(pages)}
        except Exception:
            return {"ok": False, "code": "OCR_FAILED", "retryable": True, "safe": True}


if __name__ == "__main__":
    print(json.dumps(process(Path(sys.argv[1]), sys.argv[2]), separators=(",", ":")))
