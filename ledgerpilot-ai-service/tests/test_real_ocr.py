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

@pytest.mark.parametrize('filename,media',[('column-invoice.png','image/png'),('sideways-invoice.png','image/png'),('multipage-invoice.pdf','application/pdf')])
def test_real_invoice_variants_reach_review_with_mapped_fields(filename,media):
    outcome=process(Path(__file__).parent/'fixtures'/filename,media)
    assert outcome['ok'],outcome
    fields=outcome['result']['fields']
    for key,value in {'subtotal':'100.00','tax':'18.00','total':'118.00','currency':'LKR','date':'2026-12-14'}.items():
        assert fields[key]['value']==value,(filename,key,fields)
    assert 'HUMAN_REVIEW_REQUIRED' in outcome['result']['issues']
    if filename.endswith('.pdf'):assert fields['total']['evidence']['page']==2
    for field in fields.values():
        page=outcome['result']['pages'][field['evidence']['page']-1]
        assert page['lines'][field['evidence']['line']]['text']==field['evidence']['text']
        assert all(0<=coordinate<=1 for point in field['evidence']['box'] for coordinate in point)
