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
    result = candidates(page("Sample Store", "Date 04/12/2026", "Subtotal 0.10", "Tax 0.20", "TOTAL 0.31"))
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


def test_equivalent_labels_formats_and_dates():
    result=candidates(page('Supplier: Example Ltd','Bill number: B-42','Invoice date: 14/12/2026','EUR','Taxable value 1.000,00','VAT amount 180,00','Grand total 1.180,00'))
    fields=result['fields']
    assert fields['merchant']['value']=='Example Ltd'
    assert fields['reference']['value']=='B-42'
    assert fields['date']['value']=='2026-12-14'
    assert fields['subtotal']['value']=='1000.00'
    assert fields['tax']['value']=='180.00'
    assert fields['total']['value']=='1180.00'
    assert 'TOTAL_MISMATCH' not in result['issues']


def test_amount_due_never_overrides_invoice_total_and_conflicts_keep_evidence():
    result=candidates(page('Amount due 20.00','Invoice total 118.00','VAT rate 18%','Due date 2027-01-01','Invoice date 14 December 2026'))
    assert result['fields']['total']['value']=='118.00'
    assert result['fields']['total']['alternatives'][0]['value']=='20.00'
    assert 'CONFLICTING_TOTAL' in result['issues']
    assert 'tax' not in result['fields']
    assert result['fields']['date']['value']=='2026-12-14'


def test_columns_are_joined_spatially_with_both_sources_preserved():
    def cell(text,x,y,w=.2):return {'text':text,'confidence':.98,'box':[[x,y],[x+w,y],[x+w,y+.025],[x,y+.025]]}
    lines=[cell('Grand total',.1,.8),cell('Net amount',.1,.7),cell('VAT amount',.1,.75),cell('118.00',.7,.8),cell('100.00',.7,.7),cell('18.00',.7,.75)]
    result=candidates([{'number':2,'width':1000,'height':1000,'lines':lines}])
    assert result['fields']['total']['value']=='118.00'
    assert result['fields']['subtotal']['value']=='100.00'
    assert result['fields']['tax']['value']=='18.00'
    evidence=result['fields']['total']['evidence']
    assert evidence['page']==2 and evidence['text']=='118.00' and evidence['label']['text']=='Grand total'
    assert result['fields']['total']['confidence']<.8


def test_never_associates_amounts_across_pages_or_invents_tax():
    pages=page('Grand total')+[{**page('999.00')[0],'number':2}]
    result=candidates(pages)
    assert 'total' not in result['fields']
    result=candidates(page('TOTAL 118.00','Tax included','Rs. 118.00'))
    assert 'tax' not in result['fields'] and 'currency' not in result['fields']
    assert 'AMBIGUOUS_CURRENCY_SYMBOL' in result['issues']


def test_credit_notes_and_payment_evidence_are_explicitly_flagged():
    result=candidates(page('CREDIT NOTE','Total -118.00'))
    assert result['fields']['total']['value']=='-118.00'
    assert 'CREDIT_NOTE_REQUIRES_REVIEW' in result['issues']
    assert 'PAYMENT_EVIDENCE_NOT_INVOICE' in candidates(page('Fund transfer confirmation','Transferred amount 118.00'))['issues']


def test_transaction_amount_alias_is_reviewable_payment_evidence():
    result=candidates(page('Fund Transfer','Transaction Amount: LKR 2500.00','Transaction Date Time: 14 December 2026'))
    assert result['fields']['total']['value']=='2500.00'
    assert result['fields']['date']['value']=='2026-12-14'
    assert 'PAYMENT_EVIDENCE_NOT_INVOICE' in result['issues']
    assert 'subtotal' not in result['fields'] and 'tax' not in result['fields']
