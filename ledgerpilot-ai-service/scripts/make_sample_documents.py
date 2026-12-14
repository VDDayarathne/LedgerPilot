"""Generate synthetic OCR fixtures; contains no real person or business information."""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont


def main():
    directory = Path(__file__).resolve().parents[1] / "tests" / "fixtures"
    directory.mkdir(parents=True, exist_ok=True)
    fonts = [Path("C:/Windows/Fonts/arial.ttf"), Path("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf")]
    font_path = next((p for p in fonts if p.is_file()), None)
    font = ImageFont.truetype(str(font_path), 46) if font_path else ImageFont.load_default(size=46)
    image = Image.new("RGB", (1200, 1500), "white")
    draw = ImageDraw.Draw(image)
    lines = ["LedgerPilot Sample Store", "Invoice No: DEMO-2026-001", "Date 2026-12-14", "Currency LKR", "",
             "Office supplies", "Subtotal 100.00", "Tax 18.00", "TOTAL 118.00", "", "SYNTHETIC TEST DOCUMENT", "No real purchase or tax advice"]
    for i, text in enumerate(lines):
        draw.text((80, 70 + 105 * i), text, fill="black", font=font)
    image.save(directory / "sample-receipt.png")
    image.save(directory / "sample-receipt.jpg", "JPEG", quality=95)
    image.save(directory / "sample-receipt.pdf", "PDF", resolution=150)
    print("Created synthetic PNG, JPEG, and PDF fixtures.")


if __name__ == "__main__":
    main()
