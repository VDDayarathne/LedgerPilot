"""Synthetic two-column, multipage and sideways invoice evaluation fixtures."""
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont

def main():
    target=Path(__file__).resolve().parents[1]/'tests'/'fixtures'
    paths=[Path('C:/Windows/Fonts/arial.ttf'),Path('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf')]
    font_path=next((p for p in paths if p.is_file()),None)
    font=ImageFont.truetype(str(font_path),42) if font_path else ImageFont.load_default(size=42)
    def image(rows):
        result=Image.new('RGB',(1400,1500),'white');draw=ImageDraw.Draw(result)
        for left,right,y in rows:
            draw.text((65,y),left,font=font,fill='black')
            if right:draw.text((1050,y),right,font=font,fill='black')
        return result
    header=[('Supplier: LedgerPilot Layout Fixture','',70),('Bill number: LAYOUT-UI-001','',160),('Invoice date: 14 December 2026','',250),('Currency LKR','',340)]
    totals=[('Net amount','100.00',650),('VAT amount','18.00',750),('Grand total','118.00',850),('SYNTHETIC TEST INVOICE - NO REAL PURCHASE','',1250)]
    full=image(header+totals);full.save(target/'column-invoice.png');full.rotate(90,expand=True).save(target/'sideways-invoice.png')
    first=image(header+[('Net amount','100.00',650)])
    last=image([('Invoice LAYOUT-UI-001 - continued','',70),*totals[1:]])
    first.save(target/'multipage-invoice.pdf',save_all=True,append_images=[last],resolution=150)
if __name__=='__main__':main()
