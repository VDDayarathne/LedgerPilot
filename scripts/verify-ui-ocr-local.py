"""Opt-in free local verification: queries and synthetic uploads only, never financial decisions.
Set LEDGERPILOT_REVIEW_EMAIL/PASSWORD; optional --reextract explicitly queues one unreviewed document.
"""
import argparse
import http.cookiejar
import json
import os
from pathlib import Path
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid

BASE='http://127.0.0.1:8080/api/v1'
ROOT=Path(__file__).resolve().parents[1]
parser=argparse.ArgumentParser();parser.add_argument('--reextract');parser.add_argument('--queries-only',action='store_true');args=parser.parse_args()
if args.queries_only and args.reextract:parser.error('--queries-only cannot re-extract documents')
opener=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
token=None

def call(path,body=None,raw=None,media='application/json'):
    data=raw if raw is not None else json.dumps(body).encode() if body is not None else None
    headers={'Content-Type':media}
    if token:headers['Authorization']='Bearer '+token
    if path=='/documents' and raw is not None:headers['Idempotency-Key']=str(uuid.uuid4())
    response=opener.open(urllib.request.Request(BASE+path,data=data,headers=headers),timeout=200)
    payload=response.read()
    return json.loads(payload) if payload else None

def wait_review(document):
    deadline=time.monotonic()+200
    while time.monotonic()<deadline:
        detail=call('/documents/'+document)
        state=detail['document']['status']
        if state=='REVIEW_REQUIRED':return detail
        if state=='FAILED_TERMINAL':raise AssertionError(('OCR terminal',detail['job']['errorCode']))
        time.sleep(1)
    raise AssertionError('OCR review timeout')

try:
    token=call('/auth/login',{'email':os.environ['LEDGERPILOT_REVIEW_EMAIL'],'password':os.environ['LEDGERPILOT_REVIEW_PASSWORD'],'secondFactor':''})['accessToken']
    org=next(o for o in call('/organizations') if o['name']==os.environ.get('LEDGERPILOT_REVIEW_ORG','LedgerPilot Demo Studio'))
    token=call('/organizations/'+org['id']+'/select',{})['accessToken']
    banks=call('/bank-accounts')
    checks=[('/documents','filename'),('/expenses','total'),('/journals','date'),('/ledger/accounts','name'),('/ledger/periods','startDate'),('/ledger/tax-codes','rate'),('/members','displayName'),('/invitations','email')]
    if banks:
        root='/bank-accounts/'+banks[0]['id']
        checks += [(root+'/transactions','amount'),(root+'/ledger-lines','date'),(root+'/imports','filename')]
    for path,key in checks:
        for direction in ('asc','desc'):
            query=urllib.parse.urlencode({'sort':key+','+direction,'size':100})
            rows=call(path+'?'+query)
            for page in range(min(2,len(rows['content']))):
                actual=call(path+'?'+urllib.parse.urlencode({'sort':key+','+direction,'size':1,'page':page}))
                assert actual['content'][0]['id']==rows['content'][page]['id'],(path,key,direction,page)
        try:call(path+'?sort=tenantId,asc');raise AssertionError('Unsafe sort accepted')
        except urllib.error.HTTPError as error:assert error.code==422,(path,error.code)
    print(json.dumps({'sortedListEndpoints':len(checks),'paginationAndUnsafeSortChecks':'passed'}),flush=True)
    for filename,media in ([] if args.queries_only else [('column-invoice.png','image/png'),('sideways-invoice.png','image/png'),('multipage-invoice.pdf','application/pdf')]):
        content=(ROOT/'ledgerpilot-ai-service/tests/fixtures'/filename).read_bytes()
        boundary='ledgerpilot-'+uuid.uuid4().hex
        raw=(f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{filename}"\r\nContent-Type: {media}\r\n\r\n').encode()+content+f'\r\n--{boundary}--\r\n'.encode()
        document=call('/documents',raw=raw,media='multipart/form-data; boundary='+boundary)
        detail=wait_review(document['id']);result=detail['extractions'][0]['result']
        for key,value in {'subtotal':'100.00','tax':'18.00','total':'118.00','currency':'LKR','date':'2026-12-14'}.items():assert result['fields'][key]['value']==value,(filename,key)
        assert result['rulesVersion']=='invoice-rules-3'
        assert not detail['reviews']
        print(json.dumps({'fixture':filename,'documentId':document['id'],'state':'REVIEW_REQUIRED','rulesVersion':result['rulesVersion'],'pages':len(result['pages'])}),flush=True)
    if args.reextract:
        before=call('/documents/'+args.reextract)
        call('/documents/'+args.reextract+'/reextract',{'version':before['document']['version']})
        after=wait_review(args.reextract)
        assert len(after['extractions'])==len(before['extractions'])+1
        assert not after['reviews']
        print(json.dumps({'reextractedDocument':args.reextract,'previousFields':list(before['extractions'][0]['result']['fields']),'currentFields':list(after['extractions'][0]['result']['fields']),'priorEvidencePreserved':True}),flush=True)
finally:
    if token:
        try:call('/auth/logout',{})
        except Exception:pass
