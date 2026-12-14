import io
from pathlib import Path

import pytest
from PIL import Image
from pypdf import PdfWriter
from pypdf.generic import DictionaryObject, NameObject, TextStringObject

from ledgerpilot_ocr.worker import safe_image, safe_pdf
from pypdf.actions import JavaScript


def png():
    stream = io.BytesIO()
    Image.new("RGB", (50, 50), "white").save(stream, format="PNG")
    return stream.getvalue()


def test_images_reject_type_mismatch_trailing_payload_and_bad_content():
    assert safe_image(png(), "image/png").size == (50, 50)
    with pytest.raises(ValueError):
        safe_image(png(), "image/jpeg")
    with pytest.raises(ValueError):
        safe_image(png() + b"<script>bad()</script>", "image/png")
    with pytest.raises(Exception):
        safe_image(b"\x89PNG\r\n\x1a\ncorrupt", "image/png")


def test_pdf_rejects_active_content_and_encrypted_documents(tmp_path: Path):
    path = tmp_path / "active.pdf"
    writer = PdfWriter()
    writer.add_blank_page(width=300, height=300)
    writer.add_open_action(JavaScript("app.alert('unsafe');"))
    writer.write(path)
    with pytest.raises(ValueError):
        safe_pdf(path)
    writer = PdfWriter()
    writer.add_blank_page(width=300, height=300)
    writer.encrypt("not-a-real-password")
    writer.write(path)
    with pytest.raises(ValueError):
        safe_pdf(path)


def test_pdf_launch_action_and_large_images_are_rejected(tmp_path, monkeypatch):
    from ledgerpilot_ocr import worker
    monkeypatch.setattr(worker, "MAX_PIXELS", 100)
    with pytest.raises(ValueError):
        safe_image(png(), "image/png")
    path = tmp_path / "launch.pdf"
    writer = PdfWriter()
    writer.add_blank_page(width=300, height=300)
    writer._root_object.update({NameObject("/CustomAction"): DictionaryObject({NameObject("/S"): NameObject("/Launch"), NameObject("/F"): TextStringObject("unsafe.exe")})})
    writer.write(path)
    with pytest.raises(ValueError):
        safe_pdf(path)


def test_pdf_page_limit_and_normal_file(tmp_path):
    path = tmp_path / "pages.pdf"
    writer = PdfWriter()
    writer.add_blank_page(width=300, height=300)
    writer.write(path)
    assert len(safe_pdf(path).pages) == 1
    for _ in range(10):
        writer.add_blank_page(width=300, height=300)
    writer.write(path)
    with pytest.raises(ValueError):
        safe_pdf(path)


def test_worker_explains_pdf_rejections_without_running_ocr(tmp_path):
    from ledgerpilot_ocr.worker import process
    path=tmp_path/'blocked.pdf'
    writer=PdfWriter();writer.add_blank_page(width=300,height=300);writer.encrypt('synthetic-password');writer.write(path)
    result=process(path,'application/pdf')
    assert result['code']=='PDF_ENCRYPTED' and not result['ok'] and not result['safe']
    writer=PdfWriter();writer.add_blank_page(width=300,height=300);writer.add_open_action(JavaScript("app.alert('synthetic');"));writer.write(path)
    result=process(path,'application/pdf')
    assert result['code']=='PDF_ACTIVE_CONTENT' and not result['retryable'] and not result['safe']
    writer=PdfWriter()
    for _ in range(11):writer.add_blank_page(width=300,height=300)
    writer.write(path)
    assert process(path,'application/pdf')['code']=='PDF_PAGE_LIMIT'
