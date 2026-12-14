"""Conservative invoice aliases and spatial association; original evidence is retained."""
import re
import unicodedata
from datetime import datetime
from decimal import Decimal

VERSION = 'invoice-rules-3'
LABELS = {
 'subtotal': [(90,r'\b(?:sub\s*total|net\s*(?:amount|total)|(?:amount|total)\s*(?:before|excluding)\s*(?:tax|vat|gst)|taxable\s*(?:amount|value))\b')],
 'tax': [(90,r'\b(?:total\s*tax|tax\s*amount|vat\s*amount|gst\s*amount|sales\s*tax|value\s*added\s*tax|tax|vat|gst)\b(?!\s*(?:invoice|number|no\b|id\b|registration|rate))')],
 'total': [(100,r'\b(?:grand\s*total|invoice\s*(?:total|amount)|total\s*(?:amount|payable|due)|net\s*payable|amount\s*(?:payable|paid)|paid\s*amount|transferred\s*amount|transfer\s*amount|transaction\s*amount)\b'),(85,r'\b(?:amount\s*due|balance\s*due|payable|total)\b')]
}
NUMBER = re.compile(r'(?<![\w.,])[-+]?\d+(?:[.,\u00a0 ]\d+)*(?![\w.,])')
DATE = re.compile(r'\b(?:\d{4}[-/.]\d{1,2}[-/.]\d{1,2}|\d{1,2}[-/.]\d{1,2}[-/.]\d{4}|\d{1,2}[\s-]+[A-Za-z]{3,9}[\s,-]+\d{4}|[A-Za-z]{3,9}\s+\d{1,2},?\s+\d{4})\b')
CURRENCIES = re.compile(r'\b(LKR|USD|EUR|GBP|JPY|AUD|CAD|INR|SGD|AED|KWD|NZD|CHF|CNY|MYR|SAR|QAR|BHD|OMR)\b',re.I)


def amount(text):
    if re.search(r'[ \u00a0]',text) and not re.fullmatch(r'[-+]?\d{1,3}(?:[ \u00a0]\d{3})+(?:[.,]\d{1,4})?',text):raise ValueError('ambiguous spacing')
    value=text.replace('\u00a0','').replace(' ','').lstrip('+')
    if ',' in value and '.' in value:
        separator=',' if value.rfind(',')>value.rfind('.') else '.'
        grouping='.' if separator==',' else ','
        whole,fraction=value.rsplit(separator,1)
        if not re.fullmatch(r'-?\d{1,3}(?:'+re.escape(grouping)+r'\d{3})*',whole) or not 1<=len(fraction)<=4:raise ValueError('ambiguous separators')
        value=whole.replace(grouping,'')+'.'+fraction
    elif ',' in value:
        if re.fullmatch(r'-?\d{1,3}(?:,\d{3})+',value):value=value.replace(',','')
        elif re.fullmatch(r'-?\d+,\d{1,2}',value):value=value.replace(',','.')
        else:raise ValueError('ambiguous comma')
    if not re.fullmatch(r'-?\d+(?:\.\d{1,4})?',value):raise ValueError('invalid amount')
    result=Decimal(value)
    if abs(result)>=Decimal('1000000000000000'):raise ValueError('amount limit')
    return format(result,'f')


def normalized_date(text):
    for fmt in ('%Y-%m-%d','%Y/%m/%d','%Y.%m.%d','%d %b %Y','%d %B %Y','%d-%b-%Y','%d-%B-%Y','%B %d, %Y','%b %d, %Y','%B %d %Y','%b %d %Y'):
        try:return datetime.strptime(text,fmt).date().isoformat()
        except ValueError:pass
    m=re.fullmatch(r'(\d{1,2})[-/.](\d{1,2})[-/.](\d{4})',text)
    if m:
        a,b,y=map(int,m.groups())
        if a==b or a>12 or b>12:
            day,month=(a,b) if a>12 or a==b else (b,a)
            try:return datetime(y,month,day).date().isoformat()
            except ValueError:pass
    return None


def bounds(line):
    box=line.get('layoutBox',line.get('box',[]))
    return (min(p[0] for p in box),min(p[1] for p in box),max(p[0] for p in box),max(p[1] for p in box)) if box else (0,0,0,0)


def candidates(pages: list[dict]) -> dict:
    fields,pool,issues={},{},[]
    lines=[(p['number'],i,line) for p in pages for i,line in enumerate(p['lines'])]
    def text(line):return re.sub(r'\b(subtotal|total|tax|vat|gst)(?=[0-9])',r'\1 ',unicodedata.normalize('NFKC',line['text']).strip(),flags=re.I)
    def add(name,value,page,index,line,rank=50,cap=.8,label=None):
        evidence={'page':page,'line':index,'text':line['text'],'box':line['box']}
        if label is not None:evidence['label']=label
        pool.setdefault(name,[]).append((rank,{'value':value,'confidence':min(float(line['confidence']),cap),'evidence':evidence}))
    def numbers(value):
        found=[]
        for match in NUMBER.finditer(value):
            if value[match.end():].lstrip().startswith('%'):continue
            try:found.append(amount(match.group()))
            except ValueError:issues.append('AMBIGUOUS_AMOUNT')
        return found
    def nearby(page,index,line):
        left,top,right,bottom=bounds(line);height=max(bottom-top,.008);middle=(top+bottom)/2;options=[]
        for p,j,other in lines:
            if p!=page or j==index:continue
            x,y,r,b=bounds(other)
            if x>=right-.015 and abs((y+b)/2-middle)<=max(height,b-y)*.65:options.append((0,x-right,j,other))
            elif 0<=y-bottom<=height*1.7 and abs(x-left)<.08:options.append((1,y-bottom,j,other))
        return sorted(options,key=lambda item:(item[0],item[1]))
    for page,index,line in lines:
        value=text(line)
        seller=re.match(r'^(?:(?:supplier|vendor|seller|merchant)(?:\s*name)?|issued\s*by|sold\s*by|billed\s*by)\s*[:\-]\s*(.+)',value,re.I)
        if seller:add('merchant',seller[1][:160],page,index,line,100,.85)
        elif index<8 and re.search(r'[A-Za-z]{3}',value) and not re.search(r'invoice|receipt|tax|total|date|amount|bill\s*to|ship\s*to|customer|account|reference|payment|transfer|www\.|@',value,re.I):add('merchant',value[:160],page,index,line,40-index,.65)
        currency=CURRENCIES.search(value)
        if currency:add('currency',currency[1].upper(),page,index,line,90,.85)
        elif '€' in value:add('currency','EUR',page,index,line,85,.8)
        elif '£' in value:add('currency','GBP',page,index,line,85,.8)
        elif re.search(r'\b(?:Rs\.?|SLRs\.?)\b',value,re.I):issues.append('AMBIGUOUS_CURRENCY_SYMBOL')
        if not re.search(r'\b(?:due|delivery|dispatch|expiry)\s*date\b',value,re.I):
            for match in DATE.finditer(re.sub(r'(?<=\d)(?=[A-Za-z])|(?<=[A-Za-z])(?=\d)',' ',value)):
                parsed=normalized_date(match.group())
                if parsed:add('date',parsed,page,index,line,100 if re.search(r'invoice\s*date|issued\s*(?:on|date)',value,re.I) else 60,.85)
                else:issues.append('AMBIGUOUS_OR_INVALID_DATE')
        reference=re.search(r'(?:invoice|receipt|bill|document|transaction|reference|ref)\s*(?:no\.?|number|#|id)?\s*[:#]\s*([\w/-]{1,80})',value,re.I) or re.search(r'(?:invoice|receipt|bill)\s*(?:no\.?|number|#)\s*[:#]?\s*([\w/-]{1,80})',value,re.I)
        if reference:add('reference',reference[1],page,index,line,85,.8)
        elif re.fullmatch(r'(?:invoice|receipt|bill|document|transaction|reference|ref)\s*(?:(?:reference|ref|no\.?|number|id)\s*)*[:#]?',value,re.I):
            for row,_,j,other in nearby(page,index,line):
                cell=text(other).strip()
                if row==0 and re.fullmatch(r'[\w/-]{1,80}',cell):
                    add('reference',cell,page,j,other,75,.7,label={'page':page,'line':index,'text':line['text'],'box':line['box']});break

        for name,patterns in LABELS.items():
            matches=[(rank,re.search(pattern,value,re.I)) for rank,pattern in patterns];matches=[(r,m) for r,m in matches if m]
            if not matches:continue
            rank,match=max(matches,key=lambda pair:pair[0])
            if name=='total' and (re.search(LABELS['subtotal'][0][1],value,re.I) or re.search(LABELS['tax'][0][1],value,re.I)):continue
            tail=value[match.end():];values=numbers(tail)
            if values:add(name,values[-1],page,index,line,rank,.85 if name!='tax' else .8);continue
            if name=='tax' and re.search(r'\b(?:nil|exempt|none|zero)\b',tail,re.I):add('tax','0.00',page,index,line,rank,.8);continue
            for _,_,j,other in nearby(page,index,line):
                other_text=text(other)
                if re.search(r'[A-Za-z]',CURRENCIES.sub('',other_text)):continue
                values=numbers(other_text)
                if len(values)==1:add(name,values[0],page,j,other,rank-5,.75,label={'page':page,'line':index,'text':line['text'],'box':line['box']});break
    for name,options in pool.items():
        options.sort(key=lambda item:-item[0]);best=options[0][1];fields[name]=best;alternatives=[]
        for _,option in options[1:]:
            if option['value']!=best['value'] and not any(c['value']==option['value'] for c in alternatives):alternatives.append(option)
        if alternatives:
            best['alternatives']=alternatives[:8]
            if name!='merchant':issues.append('CONFLICTING_'+name.upper())
    issues += [f'MISSING_{name.upper()}' for name in ('merchant','date','currency','subtotal','tax','total') if name not in fields]
    if all(k in fields for k in ('subtotal','tax','total')) and Decimal(fields['subtotal']['value'])+Decimal(fields['tax']['value'])!=Decimal(fields['total']['value']):issues.append('TOTAL_MISMATCH')
    if any(re.search(r'credit\s*note',line['text'],re.I) for _,_,line in lines):issues.append('CREDIT_NOTE_REQUIRES_REVIEW')
    if any(re.search(r'fund\s*transfer|payment\s*(?:confirmation|receipt)|transaction\s*(?:receipt|confirmation)',line['text'],re.I) for _,_,line in lines):issues.append('PAYMENT_EVIDENCE_NOT_INVOICE')
    if any(f['confidence']<.8 for f in fields.values()):issues.append('LOW_CONFIDENCE')
    if not lines:issues.append('NO_TEXT_DETECTED')
    issues.append('HUMAN_REVIEW_REQUIRED');scores=[line['confidence'] for _,_,line in lines]
    return {'schemaVersion':1,'provider':'rapidocr-onnxruntime-1.4.4','rulesVersion':VERSION,'documentType':'INVOICE' if any(re.search(r'\binvoice\b',line['text'],re.I) for _,_,line in lines) else 'RECEIPT_OR_OTHER','overallConfidence':round(sum(scores)/len(scores),4) if scores else 0,'pages':pages,'fields':fields,'issues':list(dict.fromkeys(issues))}
