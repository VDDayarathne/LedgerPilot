"""Local OCR and exact, human-reviewed accounting drafts. No network or posting."""
import argparse
import csv
from datetime import date
from decimal import Decimal
import json
from pathlib import Path
import re
import shutil
import subprocess
import tempfile


def amount(value):
    if not isinstance(value, str) or not re.fullmatch(r"\d{1,14}(?:\.\d{1,4})?", value):
        raise ValueError("Amounts require nonnegative decimal strings, at most four decimal places")
    return Decimal(value)


def validate(data):
    for key in ("source_filename", "source_sha256", "vendor", "reference", "date", "currency",
                "expense_account", "clearing_account", "evidence", "review_note", "duplicate_check"):
        if not isinstance(data.get(key), str) or not data[key].strip():
            raise ValueError("Missing reviewed field: " + key)
    if not re.fullmatch(r"[a-fA-F0-9]{64}", data["source_sha256"]):
        raise ValueError("Original SHA-256 must contain 64 hexadecimal characters")
    if data.get("reviewed") is not True or data.get("duplicate_status") not in {"clear", "resolved"}:
        raise ValueError("Human confirmation and a resolved duplicate check are required")
    if not re.fullmatch(r"\d{4}-\d{2}-\d{2}", data["date"]):
        raise ValueError("Date must be ISO YYYY-MM-DD")
    date.fromisoformat(data["date"])
    if not re.fullmatch(r"[A-Z]{3}", data["currency"]):
        raise ValueError("Currency requires three uppercase ISO letters")
    net, tax, total = (amount(data.get(k)) for k in ("subtotal", "tax", "total"))
    if total <= 0 or net + tax != total:
        raise ValueError("Positive total must equal subtotal plus tax exactly")
    tax_account = data.get("recoverable_tax_account", "")
    if not isinstance(tax_account, str):
        raise ValueError("Tax account must be text or empty")
    if data["expense_account"].strip() == data["clearing_account"].strip():
        raise ValueError("Expense and clearing accounts must differ")
    if tax_account.strip() and tax_account.strip() in {data["expense_account"].strip(), data["clearing_account"].strip()}:
        raise ValueError("Recoverable tax account must be distinct")
    lines = [(data["expense_account"], net if tax_account.strip() else total, Decimal(0))]
    if tax and tax_account.strip():
        lines.append((tax_account, tax, Decimal(0)))
    lines.append((data["clearing_account"], Decimal(0), total))
    if sum(row[1] for row in lines) != sum(row[2] for row in lines):
        raise ValueError("Journal draft is not balanced")
    return lines


def safe_cell(value):
    text = str(value)
    return "'" + text if text.lstrip().startswith(("=", "+", "-", "@")) or text.startswith(("\t", "\r", "\n")) else text


def write_csv(path, rows):
    with path.open("x", encoding="utf-8-sig", newline="") as stream:
        csv.writer(stream).writerows([[safe_cell(cell) for cell in row] for row in rows])


def draft(source, output):
    data = json.loads(source.read_text(encoding="utf-8-sig"))
    lines = validate(data)
    output.mkdir(parents=False, exist_ok=False)
    keys = ["date", "vendor", "reference", "currency", "subtotal", "tax", "total", "source_filename", "source_sha256"]
    write_csv(output / "expense-draft.csv", [keys, [data[key] for key in keys]])
    write_csv(output / "journal-draft.csv", [["date", "currency", "account", "debit", "credit", "reference", "status"],
              *[[data["date"], data["currency"], account, format(debit, "f"), format(credit, "f"), data["reference"], "DRAFT - HUMAN REVIEW REQUIRED"] for account, debit, credit in lines]])
    (output / "review-summary.md").write_text(
        "# Draft review record\n\nNot approved, imported or posted.\n\n" +
        "\n".join(f"{key}: {data[key]}" for key in keys) +
        f"\n\nEvidence: {data['evidence']}\nReview: {data['review_note']}\nDuplicate review: {data['duplicate_check']}\n" +
        "\nExact totals and debit/credit equality passed. Accountant review of mappings, tax and period remains required.\n", encoding="utf-8")


def ocr(image, output):
    if image.suffix.lower() not in {".png", ".jpg", ".jpeg", ".tif", ".tiff"} or not image.is_file():
        raise ValueError("Select an existing trusted PNG/JPEG/TIFF; export PDF pages locally first")
    if image.stat().st_size > 10 * 1024 * 1024:
        raise ValueError("Image exceeds 10 MiB")
    if output.exists():
        raise ValueError("Refusing to overwrite OCR output")
    tool = shutil.which("tesseract")
    if not tool:
        raise ValueError("Local Tesseract unavailable; provide text or transcribe manually")
    with tempfile.TemporaryDirectory(prefix="invoice-ocr-") as folder:
        result = subprocess.run([tool, str(image.resolve()), str(Path(folder) / "text")],
                                capture_output=True, timeout=120)
        if result.returncode:
            raise ValueError("Local OCR failed; inspect the source manually")
        text = (Path(folder) / "text.txt").read_text(encoding="utf-8")
    with output.open("x", encoding="utf-8") as stream:
        stream.write(text)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    command = commands.add_parser("draft")
    command.add_argument("--input", type=Path, required=True)
    command.add_argument("--output", type=Path, required=True)
    command = commands.add_parser("ocr")
    command.add_argument("--image", type=Path, required=True)
    command.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    try:
        if args.command == "draft":
            draft(args.input, args.output)
        else:
            ocr(args.image, args.output)
        print("Completed locally. Outputs require human review.")
    except (ValueError, OSError, subprocess.TimeoutExpired) as error:
        parser.exit(2, str(error) + "\n")
