import csv
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('invoice_skill', Path(__file__).resolve().parents[1] / 'distribution/ledgerpilot-local/scripts/invoice_review.py')
skill = importlib.util.module_from_spec(spec)
spec.loader.exec_module(skill)


class InvoiceSkillTests(unittest.TestCase):
    def data(self):
        return dict(source_filename='synthetic.png', source_sha256='a'*64, vendor='Synthetic supplier', reference='TEST-1',
                    date='2026-12-15', currency='LKR', subtotal='100.0001', tax='18.0000', total='118.0001',
                    expense_account='5000', clearing_account='2200', recoverable_tax_account='1400',
                    evidence='Synthetic fixture, page 1, Total label', review_note='Synthetic human-confirmation fixture',
                    duplicate_check='No matching hash/reference in test register', duplicate_status='clear', reviewed=True)

    def test_exact_balanced_recoverable_tax(self):
        lines = skill.validate(self.data())
        self.assertEqual(len(lines), 3)
        self.assertEqual(sum(x[1] for x in lines), sum(x[2] for x in lines))
        self.assertEqual(str(lines[0][1]), '100.0001')

    def test_tax_expensed_unless_explicitly_recoverable(self):
        data = self.data(); data['recoverable_tax_account'] = ''
        lines = skill.validate(data)
        self.assertEqual(len(lines), 2)
        self.assertEqual(str(lines[0][1]), '118.0001')

    def test_invalid_or_unconfirmed_input_never_generates(self):
        for field, value in [('total','119.00'), ('tax','-1'), ('subtotal','1.00001'), ('reviewed',False),
                             ('duplicate_status','unresolved'), ('date','2026-02-30'), ('evidence',''), ('source_sha256','invalid')]:
            with self.subTest(field=field):
                data = self.data(); data[field] = value
                with self.assertRaises(ValueError): skill.validate(data)

    def test_draft_outputs_and_no_overwrite(self):
        with tempfile.TemporaryDirectory() as folder:
            source = Path(folder)/'review.json'; data = self.data(); data['vendor'] = '=SUM(1,2)'
            source.write_text(json.dumps(data)); output = Path(folder)/'draft'
            skill.draft(source, output)
            with (output/'expense-draft.csv').open(encoding='utf-8-sig',newline='') as stream:
                rows = list(csv.reader(stream))
            self.assertEqual(rows[1][1], "'=SUM(1,2)")
            self.assertEqual(len(list(output.iterdir())), 3)
            with self.assertRaises(FileExistsError): skill.draft(source, output)

    def test_missing_local_ocr_has_no_install_or_network_fallback(self):
        with tempfile.TemporaryDirectory() as folder:
            image = Path(folder)/'test.png'; image.write_bytes(b'fixture')
            with patch.object(skill.shutil, 'which', return_value=None):
                with self.assertRaisesRegex(ValueError, 'unavailable'): skill.ocr(image, Path(folder)/'text.txt')
            self.assertFalse((Path(folder)/'text.txt').exists())

    def test_pdf_not_sent_to_image_ocr(self):
        with self.assertRaisesRegex(ValueError, 'PDF'): skill.ocr(Path('invoice.pdf'), Path('never-written.txt'))


if __name__ == '__main__': unittest.main()
