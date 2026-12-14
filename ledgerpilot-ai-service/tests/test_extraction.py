from ledgerpilot_ocr.extraction import candidates


def page(*texts):
    return [{"number": 1, "width": 1000, "height": 1000, "lines": [
        {"text": text, "confidence": .96, "box": [[0, i / 10], [1, i / 10], [1, (i + 1) / 10], [0, (i + 1) / 10]]}
        for i, text in enumerate(texts)]}]


def test_candidates_preserve_evidence_and_exact_decimal_strings():
    result = candidates(page("Sample Store", "Invoice No: INV-001", "2026-12-14 USD", "Subtotal 100.00", "Tax 18.00", "TOTAL 118.00"))
    assert result["fields"]["total"]["value"] == "118.00"
    assert result["fields"]["total"]["evidence"]["page"] == 1
    assert result["fields"]["total"]["evidence"]["text"] == "TOTAL 118.00"
    assert result["fields"]["reference"]["value"] == "INV-001"
    assert result["documentType"] == "INVOICE"
    assert "TOTAL_MISMATCH" not in result["issues"]
    assert "HUMAN_REVIEW_REQUIRED" in result["issues"]


def test_missing_ambiguous_values_remain_missing_and_mismatch_is_visible():
    result = candidates(page("Sample Store", "Date 14/12/2026", "Subtotal 0.10", "Tax 0.20", "TOTAL 0.31"))
    assert "date" not in result["fields"]  # Never guess a locale-specific date.
    assert "currency" not in result["fields"]
    assert "TOTAL_MISMATCH" in result["issues"]


def test_empty_ocr_never_fabricates_financial_fields():
    result = candidates(page())
    assert result["fields"] == {}
    assert result["overallConfidence"] == 0
    assert "NO_TEXT_DETECTED" in result["issues"]


def test_joined_ocr_label_is_parsed_without_changing_source_evidence():
    result = candidates(page("Subtotal100.00", "Tax18.00", "TOTAL118.00"))
    assert result["fields"]["total"]["value"] == "118.00"
    assert result["fields"]["total"]["evidence"]["text"] == "TOTAL118.00"
    assert "TOTAL_MISMATCH" not in result["issues"]
