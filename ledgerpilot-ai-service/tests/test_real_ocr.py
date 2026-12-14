from pathlib import Path

import pytest

from ledgerpilot_ocr.worker import process


@pytest.mark.parametrize("extension,media", [("png", "image/png"), ("jpg", "image/jpeg"), ("pdf", "application/pdf")])
def test_real_cpu_ocr_returns_traceable_receipt_fields(extension, media):
    path = Path(__file__).parent / "fixtures" / f"sample-receipt.{extension}"
    outcome = process(path, media)
    assert outcome["ok"], outcome
    result = outcome["result"]
    assert result["fields"]["total"]["value"] == "118.00"
    assert result["fields"]["subtotal"]["value"] == "100.00"
    assert result["fields"]["tax"]["value"] == "18.00"
    assert result["fields"]["currency"]["value"] == "LKR"
    assert result["fields"]["date"]["value"] == "2026-12-14"
    assert result["fields"]["total"]["evidence"]["page"] == 1
    assert len(result["fields"]["total"]["evidence"]["box"]) == 4
    assert "HUMAN_REVIEW_REQUIRED" in result["issues"]
