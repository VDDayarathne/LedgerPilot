"""Conservative receipt candidates with original text and page/line evidence."""
import re
from datetime import datetime
from decimal import Decimal, InvalidOperation

VERSION = "receipt-rules-2"
AMOUNT = re.compile(r"(?<![\d.,])(?:\d{1,3}(?:,\d{3})+|\d+)\.\d{2}(?!\d)")


def candidates(pages: list[dict]) -> dict:
    lines = [(p["number"], i, line) for p in pages for i, line in enumerate(p["lines"])]
    fields = {}

    def field(name, value, page, index, line, confidence=None):
        if name not in fields:
            fields[name] = {"value": value, "confidence": min(float(line["confidence"]), confidence or 1),
                            "evidence": {"page": page, "line": index, "text": line["text"], "box": line["box"]}}

    for page, index, line in lines:
        text = line["text"].strip()
        # OCR can join a label and its number. Normalize only this boundary; evidence stays original.
        text = re.sub(r"\b(subtotal|total|tax|vat|gst)(?=[0-9])", r"\1 ", text, flags=re.I)
        if "merchant" not in fields and re.search(r"[A-Za-z]{3}", text) and not re.search(r"receipt|invoice|tax|total|date", text, re.I):
            field("merchant", text[:160], page, index, line, .65)
        currency = re.search(r"\b(LKR|USD|EUR|GBP|JPY|AUD|CAD|INR|SGD|AED|KWD)\b", text.upper())
        if currency:
            field("currency", currency.group(), page, index, line, .85)
        date = re.search(r"\b(\d{4}-\d{2}-\d{2})\b", text)
        if date:
            try:
                datetime.strptime(date.group(), "%Y-%m-%d")
                field("date", date.group(), page, index, line, .85)
            except ValueError:
                pass
        reference = re.search(r"(?:invoice|receipt)\s*(?:no\.?|number|#)\s*[:#]?\s*([\w/-]{1,80})", text, re.I)
        if reference:
            field("reference", reference.group(1), page, index, line, .8)
        matches = AMOUNT.findall(text)
        if not matches:
            continue
        try:
            value = format(Decimal(matches[-1].replace(",", "")), "f")
        except InvalidOperation:
            continue
        if re.search(r"\b(sub\s*total|net amount)\b", text, re.I):
            field("subtotal", value, page, index, line, .85)
        elif re.search(r"\b(tax|vat|gst)\b", text, re.I):
            field("tax", value, page, index, line, .8)
        elif re.search(r"\b(total|amount due|balance due)\b", text, re.I):
            field("total", value, page, index, line, .85)

    issues = [f"MISSING_{name.upper()}" for name in ("merchant", "date", "currency", "subtotal", "tax", "total") if name not in fields]
    if all(k in fields for k in ("subtotal", "tax", "total")):
        if Decimal(fields["subtotal"]["value"]) + Decimal(fields["tax"]["value"]) != Decimal(fields["total"]["value"]):
            issues.append("TOTAL_MISMATCH")
    if any(f["confidence"] < .8 for f in fields.values()):
        issues.append("LOW_CONFIDENCE")
    if not lines:
        issues.append("NO_TEXT_DETECTED")
    issues.append("HUMAN_REVIEW_REQUIRED")
    all_scores = [line["confidence"] for _, _, line in lines]
    return {"schemaVersion": 1, "provider": "rapidocr-onnxruntime-1.4.4", "rulesVersion": VERSION,
            "documentType": "INVOICE" if any(re.search(r"\binvoice\b", line["text"], re.I) for _, _, line in lines) else "RECEIPT_OR_OTHER",
            "overallConfidence": round(sum(all_scores) / len(all_scores), 4) if all_scores else 0,
            "pages": pages, "fields": fields, "issues": issues}
