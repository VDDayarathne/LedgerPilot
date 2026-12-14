import { PageHeader } from '../components/ui/Settings'
import { useConfirmation } from '../components/ui/useConfirmation'
import { StatusBadge } from '../components/ui/StatusBadge'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router-dom'
import { UploadCloud, FileText, ShieldCheck, Download, RefreshCw, ArrowLeft, AlertCircle, CheckCircle2 } from 'lucide-react'
import { api, errorMessage } from '../api/client'
import { DataTable } from '../components/ui/DataTable'
import { useUnsavedChanges } from '../components/ui/useUnsavedChanges'
import { Dialog } from '../components/ui/Dialog'

type Document = {
  id: string; filename: string; mediaType: string; byteSize: number; status: string; scanStatus: string;
  duplicate: boolean; canReview: boolean; canRetry: boolean; version: number; createdAt: string
}
type Field = { value: string; confidence: number; alternatives?: Field[]; evidence: { page: number; line: number; text: string; box: number[][]; label?: {page:number;line:number;text:string;box:number[][]} } }
type Extraction = { id: string; attempt: number; createdAt: string; result: {
  provider: string; rulesVersion?: string; overallConfidence: number; documentType: string; fields: Record<string, Field>;
  issues: string[]; pages: { number: number; width: number; height: number; lines: { text: string; confidence: number; box: number[][] }[] }[]
} }
type ReviewForm = { merchant: string; date: string; currency: string; subtotal: string; tax: string; total: string; reference: string; reason: string; duplicateAcknowledged: boolean }
type Detail = { document: Document; job: { status: string; attempts: number; errorCode: string | null; nextAttemptAt: string }; extractions: Extraction[]; reviews: { id: string; createdAt: string; snapshot: ReviewForm }[] }
const blank: ReviewForm = { merchant: '', date: '', currency: '', subtotal: '', tax: '', total: '', reference: '', reason: '', duplicateAcknowledged: false }
const inFlight = (status: string) => ['QUEUED', 'PROCESSING', 'FAILED_RETRYABLE'].includes(status)
const title = (text: string) => text.toLowerCase().replace(/_/g, ' ').replace(/^./, c => c.toUpperCase())

function Status({ document }: { document: Document }) { return <StatusBadge status={document.status}/> }

export function Documents() {
  const [items, setItems] = useState<Document[]>([]), [page, setPage] = useState(0), [pages, setPages] = useState(0), [total, setTotal] = useState(0)
  const [sort,setSort]=useState('createdAt,desc'),[query,setQuery]=useState('')
  const [status, setStatus] = useState(''), [loading, setLoading] = useState(true), [error, setError] = useState(''), [success, setSuccess] = useState('')
  const [canUpload, setCanUpload] = useState(false), [file, setFile] = useState<File | null>(null), [busy, setBusy] = useState(false), [revision, setRevision] = useState(0)
  const [progress, setProgress] = useState<number | null>(null),[uploadedId,setUploadedId]=useState<string|null>(null)
  const uploadKey = useRef(crypto.randomUUID()), input = useRef<HTMLInputElement>(null)

  useEffect(() => {
    const controller = new AbortController()
    api.get('/organization', { signal: controller.signal }).then(r => setCanUpload(['OWNER', 'ACCOUNTANT', 'APPROVER', 'EMPLOYEE'].includes(r.data.role))).catch(() => {})
    return () => controller.abort()
  }, [])
  useEffect(() => {
    let active = true, pending = false
    const controller = new AbortController()
    const load = async () => {
      if (pending) return
      pending = true
      try {
        const { data } = await api.get('/documents', { params: { page, size: 12, status, sort, q:query }, signal: controller.signal })
        if (active) { setItems(data.content); setPages(data.totalPages); setTotal(data.totalElements); setError('') }
      } catch (e) { if (active) setError(errorMessage(e)) }
      finally { pending = false; if (active) setLoading(false) }
    }
    void load()
    const poll = setInterval(() => { if (!document.hidden) void load() }, 3000)
    return () => { active = false; clearInterval(poll); controller.abort() }
  }, [page, status, sort, query, revision])

  const upload = async (e: FormEvent) => {
    e.preventDefault(); if (!file || busy) return
    setError(''); setSuccess('');setUploadedId(null)
    if (!['image/png', 'image/jpeg', 'application/pdf'].includes(file.type) || file.size === 0 || file.size > 10 * 1024 * 1024) {
      setError('Choose a non-empty PNG, JPEG, or PDF no larger than 10 MB.'); return
    }
    const body = new FormData(); body.append('file', file)
    setBusy(true); setProgress(null)
    try {
      const { data } = await api.post<Document>('/documents', body, { headers: { 'Idempotency-Key': uploadKey.current }, onUploadProgress: event => setProgress(event.total ? Math.min(100, Math.floor(event.loaded * 100 / event.total)) : null) })
      setUploadedId(data.id)
      setSuccess(`“${data.filename}” uploaded. Safety checks and local OCR will run in the background.`)
      setFile(null); if (input.current) input.current.value = ''; uploadKey.current = crypto.randomUUID()
      setPage(0); setStatus(''); setRevision(v => v + 1)
    } catch (e) { setError(errorMessage(e)) } finally { setBusy(false) }
  }
  return <section className="page documents-page"><div className="page-heading"><div><PageHeader eyebrow="FROM SOURCE TO STRUCTURE" title="Document inbox" description="Capture receipts and invoices. Review every detail before it goes into your books."/></div><span className="currency-badge"><ShieldCheck size={18}/><b>Local OCR</b></span></div>
    {canUpload && <form className="upload-panel" onSubmit={upload}><UploadCloud size={30}/><div><h2>Add a source document</h2><p>PNG, JPEG, or PDF · Up to 10 MB · Up to 10 PDF pages</p><label className="file-label">Choose a receipt or invoice<input ref={input} type="file" accept=".png,.jpg,.jpeg,.pdf" disabled={busy} required onChange={e => { setFile(e.target.files?.[0] ?? null); uploadKey.current = crypto.randomUUID() }}/></label><small>Files remain quarantined until local safety checks pass.</small></div><button disabled={!file || busy}>{busy ? 'Uploading…' : 'Upload document'}</button></form>}
    {busy && <div className="upload-progress" role="status">{progress === null ? "Uploading document…" : progress === 100 ? "Transfer complete. Waiting for server validation…" : `Uploading document: ${progress}%`}<progress aria-label="Document transfer" max={100} value={progress ?? undefined}/></div>}
    {error && <div className="notice" role="alert"><AlertCircle size={18}/>{error}<button className="text-button" onClick={() => setRevision(v => v + 1)}>Refresh</button></div>}
    {success && <div className="notice ok" role="status"><CheckCircle2 size={18}/>{success}{uploadedId&&<Link to={`/app/documents/${uploadedId}`}>Track processing and review →</Link>}</div>}
    <div className="ledger-workspace"><div className="ledger-toolbar"><div><b>Your documents</b><small className="doc-count">{total} in this view</small></div><label>Search source filename<input type="search" value={query} maxLength={160} onChange={e=>{setLoading(true);setPage(0);setQuery(e.target.value)}}/></label><select className="doc-status-filter" aria-label="Filter document status" value={status} onChange={e => { setLoading(true); setStatus(e.target.value); setPage(0) }}><option value="">All statuses</option>{['QUEUED', 'PROCESSING', 'REVIEW_REQUIRED', 'REVIEWED', 'FAILED_RETRYABLE', 'FAILED_TERMINAL'].map(s => <option key={s} value={s}>{title(s)}</option>)}</select></div>
      <DataTable rows={items} rowKey={d => d.id} caption="Documents" error={error} sort={sort} onSort={value=>{setLoading(true);setPage(0);setSort(value)}} loading={loading} page={page} pages={pages} total={total} onPage={value=>{setLoading(true);setPage(value)}} empty={status ? 'No documents in this status' : 'Your inbox is ready'} columns={[
        {key:'source',sortKey:'filename',label:'Source',required:true,text:d=>d.filename,render:d=><><Link to={`/app/documents/${d.id}`}><b>{d.filename}</b></Link><small>{Math.ceil(d.byteSize/1024)} KB{d.duplicate && ' · Duplicate content detected'}</small></>},
        {key:'uploaded',sortKey:'createdAt',label:'Uploaded',text:d=>d.createdAt,render:d=>new Date(d.createdAt).toLocaleDateString()},
        {key:'status',sortKey:'status',label:'Status',text:d=>title(d.status),render:d=><Status document={d}/>},
        {key:'safety',label:'Safety',text:d=>title(d.scanStatus),render:d=>title(d.scanStatus)},
        {key:'action',label:'Action',text:d=>d.status==='REVIEWED'?'View review':d.status==='REVIEW_REQUIRED'?'Review fields':'Open document',render:d=><Link to={`/app/documents/${d.id}`}>{d.status==='REVIEWED'?'View review':d.status==='REVIEW_REQUIRED'?'Review fields':'Open document'} →</Link>}
      ]}/><p className="footnote" style={{padding:'0 1rem'}}>{items.some(d=>inFlight(d.status))?'Processing statuses update automatically.':'Only documents authorized for your role are shown.'}</p></div>
    <p className="footnote">Originals are encrypted in local storage. OCR runs on this computer without a paid API. Extracted fields are suggestions; confirming a document does not approve an expense or post a journal.</p>
  </section>
}

export function DocumentReview() {
  const { id } = useParams()
  return <DocumentReviewContent key={id}/>
}

function DocumentReviewContent() {
  const { id } = useParams()
  const [data, setData] = useState<Detail | null>(null), [form, setForm] = useState<ReviewForm>(blank)
  const [error, setError] = useState(''), [success, setSuccess] = useState(''), [busy, setBusy] = useState(false), [revision, setRevision] = useState(0), [preview, setPreview] = useState<string | null>(null), [viewerOpen, setViewerOpen] = useState(false)
  const confirmation=useConfirmation()
  const prefilled = useRef(''), dirty = useRef(false)
  const guard = useUnsavedChanges(() => dirty.current)
  const [extractionChanged, setExtractionChanged] = useState(false)
  const updateForm = (patch: Partial<ReviewForm>) => { dirty.current = true; setForm(current => ({ ...current, ...patch })) }
  useEffect(() => {
    let active = true, pending = false
    const controller = new AbortController()
    const load = async () => {
      if (pending) return
      pending = true
      try {
        const { data: result } = await api.get<Detail>(`/documents/${id}`, { signal: controller.signal })
        if (!active) return
        setData(result)
        const extraction = result.extractions[0], key = `${id}:${extraction?.id ?? 'manual'}`
        if (prefilled.current !== key) {
          prefilled.current = key
          if (dirty.current) setExtractionChanged(true)
          else setForm({ ...blank, ...Object.fromEntries(Object.entries(extraction?.result.fields ?? {}).filter(([key, value]) => ['merchant', 'date', 'currency', 'subtotal', 'tax', 'total', 'reference'].includes(key) && typeof value.value === 'string').map(([key, value]) => [key, value.value])) })
        }
      } catch (e) { if (active) setError(errorMessage(e)) }
      finally { pending = false }
    }
    void load()
    const poll = setInterval(() => { if (!document.hidden) void load() }, 3000)
    return () => { active = false; clearInterval(poll); controller.abort() }
  }, [id, revision])
  useEffect(() => () => { if (preview) URL.revokeObjectURL(preview) }, [preview])
  const content = async (image: boolean) => {
    setError(''); setBusy(true)
    try {
      const response = await api.get(`/documents/${id}/content`, { responseType: 'blob' })
      const url = URL.createObjectURL(response.data)
      if (image) { setPreview(url); setViewerOpen(true) }
      else { const a = document.createElement('a'); a.href = url; a.download = data?.document.filename ?? 'document'; a.click(); setTimeout(() => URL.revokeObjectURL(url), 1000) }
    } catch (e) { setError(errorMessage(e)) } finally { setBusy(false) }
  }
  const retry = async () => {
    setError(''); setBusy(true)
    try { await api.post(`/documents/${id}/retry`, { version: data?.document.version }); setSuccess('Processing queued again.'); setRevision(v => v + 1) }
    catch (e) { setError(errorMessage(e)); setRevision(v => v + 1) } finally { setBusy(false) }
  }
  const reextract = async () => {
    if(busy)return
    setBusy(true);setError('');setSuccess('')
    try {await api.post(`/documents/${id}/reextract`,{version:data?.document.version});setSuccess('Local OCR queued again. Earlier extraction evidence and your current edits are preserved.');setRevision(v=>v+1)}catch(e){setError(errorMessage(e))}finally{setBusy(false)}
  }
  const confirm = async (e: FormEvent) => {
    e.preventDefault(); setError(''); setSuccess(''); setBusy(true)
    try {
      await api.post(`/documents/${id}/reviews`, { ...form, version: data?.document.version })
      dirty.current = false; guard.allowNavigation(); setSuccess('Document review saved. No expense approval or journal posting was created.'); setRevision(v => v + 1)
    } catch (e) { setError(errorMessage(e)); setRevision(v => v + 1) } finally { setBusy(false) }
  }
  if (!data) return <section className="page"><Link className="text-link" to="/app/documents">← Back to inbox</Link>{error ? <div className="notice" role="alert">{error}</div> : <p className="lead">Loading document…</p>}</section>
  const d = data.document, extraction = data.extractions[0], reviewed = data.reviews[0]
  const canConfirm = d.canReview && d.scanStatus === 'CLEAN' && ['REVIEW_REQUIRED', 'FAILED_RETRYABLE', 'FAILED_TERMINAL'].includes(d.status)
  return <section className="page document-detail">{guard.warning}{confirmation.dialog}<Link className="back-link" to="/app/documents"><ArrowLeft size={16}/>Document inbox</Link><div className="page-heading"><div><div className="eyebrow">SOURCE DOCUMENT</div><PageHeader title={d.filename}/><p className="lead">{title(d.mediaType.split('/')[1])} · {Math.ceil(d.byteSize / 1024)} KB · Uploaded {new Date(d.createdAt).toLocaleString()}</p></div><Status document={d}/></div>
    <ol className="form-steps" aria-label="Document workflow"><li>1. Uploaded</li><li aria-current={inFlight(d.status)?'step':undefined}>2. Safety and extraction</li><li aria-current={canConfirm?'step':undefined}>3. {reviewed?'Review saved':'Human review'}</li><li>4. Expense draft</li></ol>
    {canConfirm && <div className="notice review-ready" role="status"><div><strong>Ready for your review</strong><p>{Object.keys(extraction?.result.fields??{}).length} suggested fields. Missing or conflicting values can be corrected below; they do not block opening the review.</p><a className="button" href="#document-review-fields">Review and correct fields ↓</a></div></div>}
    {error && <div className="notice" role="alert"><AlertCircle size={18}/>{error}</div>}{success && <div className="notice ok" role="status"><CheckCircle2 size={18}/>{success}</div>}
    {d.duplicate && <div className="document-warning"><AlertCircle size={18}/><span>This organization has another upload with identical content. Check that it does not represent the same expense.</span></div>}
    {extractionChanged && !reviewed && <div className="document-warning" role="status">A newer extraction arrived. Your edits were kept; compare them with the updated evidence before confirming.</div>}
    <div className="document-actions"><span className="muted"><ShieldCheck size={16}/>Safety: {title(d.scanStatus)} · Attempt {data.job.attempts}</span>{d.scanStatus === 'CLEAN' && <><button className="secondary compact" disabled={busy} onClick={() => content(false)}><Download size={16}/>Download original</button>{d.mediaType.startsWith('image/') && <button className="secondary compact" disabled={busy} onClick={() => content(true)}>View image</button>}</>}{d.canRetry && d.status==='REVIEW_REQUIRED' && d.scanStatus==='CLEAN' && <button className="secondary compact" disabled={busy||data.job.attempts>=6} onClick={reextract}><RefreshCw size={16}/>Run improved OCR again</button>}{d.canRetry && d.status.startsWith('FAILED') && d.scanStatus !== 'REJECTED' && <button className="secondary compact" disabled={busy || data.job.attempts >= 6} onClick={retry}><RefreshCw size={16}/>Retry processing</button>}</div>
    {inFlight(d.status) && <div className="processing-note" role="status"><span className="spinner"/><span>{d.status === 'FAILED_RETRYABLE' ? 'The processor will retry automatically. Manual review becomes available if safety checks have already passed.' : 'Local safety checks and OCR are running. This page updates automatically.'}</span></div>}
    {data.job.errorCode && <div className="notice" role="status">Processing: {title(data.job.errorCode)}. {d.scanStatus === 'CLEAN' ? 'You can review and enter the fields manually.' : d.scanStatus === 'REJECTED' ? 'This original is blocked. PDFs with active content, encryption, or unsupported structure cannot enter review. Export a static PDF without links/forms/scripts/attachments, or upload a clear PNG/JPEG. The original record stays preserved.' : 'The original stays quarantined. Check the local OCR/scanner service, then retry.'}</div>}
    <Dialog open={viewerOpen} onClose={() => setViewerOpen(false)} title="Original document" size="fullscreen">{preview && <img className="receipt-preview" src={preview} alt={`Original receipt: ${d.filename}`}/>}</Dialog>
    {extractionChanged&&!reviewed&&<button className="secondary" disabled={busy} onClick={()=>confirmation.ask('Replace edits with latest suggestions?','This replaces the unsaved review fields with the latest OCR candidates. Earlier extraction evidence is preserved.',async()=>{setForm({...blank,...Object.fromEntries(Object.entries(extraction?.result.fields??{}).filter(([key])=>['merchant','date','currency','subtotal','tax','total','reference'].includes(key)).map(([key,field])=>[key,field.value]))});dirty.current=false;setExtractionChanged(false)})}>Use latest OCR suggestions</button>}
    <div className="document-review-grid"><section className="source-panel"><div className="section-heading"><h2>Extraction evidence</h2><small>{extraction ? `Version ${extraction.attempt}` : 'No extraction yet'}</small></div>{preview && <img className="receipt-preview" src={preview} alt={`Original receipt: ${d.filename}`}/>}
      {extraction ? <><p className="muted">OCR score {Math.round(extraction.result.overallConfidence * 100)}% · {extraction.result.provider} · {extraction.result.rulesVersion??'Earlier rules'}. Scores describe recognition output, not verified accuracy.</p><div className="evidence-fields">{Object.entries(extraction.result.fields).map(([key, value]) => <article key={key}><div><b>{title(key)}</b><span>{Math.round(value.confidence * 100)}% OCR score</span></div><strong>{value.value}</strong><small>Page {value.evidence.page}: “{value.evidence.text}”{value.evidence.label&&<> · Matched label: “{value.evidence.label.text}”</>}</small>{value.alternatives?.length? <details><summary>Other candidate values — compare before confirming</summary>{value.alternatives.map((alternative,i)=><p key={i}>{alternative.value} · page {alternative.evidence.page}: “{alternative.evidence.text}”</p>)}</details>:null}</article>)}</div><div className="extraction-issues">{extraction.result.issues.map(issue => <span className="pill" key={issue}>{title(issue)}</span>)}</div>{extraction.result.pages.map(page => <details key={page.number}><summary>Page {page.number} · {page.lines.length} recognized lines</summary><ol className="ocr-lines">{page.lines.map((line, i) => <li key={i}>{line.text}</li>)}</ol></details>)}{data.extractions.length > 1 && <details><summary>Earlier extraction versions</summary>{data.extractions.slice(1).map(v => <p key={v.id}>Attempt {v.attempt} · {new Date(v.createdAt).toLocaleString()} · {v.result.pages.length} pages preserved</p>)}</details>}</> : <div className="ledger-empty"><FileText size={30}/><h2>Keep the source in view.</h2><p>{d.scanStatus === 'CLEAN' ? 'OCR did not return fields. Download the safe original and enter its details manually.' : 'Evidence appears after local processing. The original cannot be opened while quarantined.'}</p></div>}
    </section><section className="review-panel" id="document-review-fields"><div className="section-heading"><h2>{reviewed ? 'Confirmed document' : 'Review the details'}</h2><small>{reviewed ? 'Saved snapshot' : 'Human confirmation required'}</small></div>
      {reviewed ? <><div className="notice ok"><ShieldCheck size={18}/>Reviewed {new Date(reviewed.createdAt).toLocaleString()}</div><dl className="review-snapshot">{(['merchant', 'date', 'reference', 'currency', 'subtotal', 'tax', 'total', 'reason'] as const).map(key => <div key={key}><dt>{title(key)}</dt><dd>{reviewed.snapshot[key] || '—'}</dd></div>)}</dl><p className="footnote">This document snapshot is preserved. Expense approval and posting are separate.</p>{d.canReview && <Link className="button" to={`/app/expenses/new?documentId=${d.id}`}>Create expense from this document</Link>}</> : <form className="review-form" onSubmit={confirm}><p className="muted">Compare each field with the original. Missing or uncertain values need your input.</p><fieldset disabled={!canConfirm || busy}><label>Merchant or vendor<input required maxLength={160} value={form.merchant} onChange={e => updateForm({ merchant: e.target.value })}/></label><div className="row"><label>Document date<input required type="date" value={form.date} onChange={e => updateForm({ date: e.target.value })}/></label><label>Currency<input required maxLength={3} pattern="[A-Z]{3}" placeholder="LKR" value={form.currency} onChange={e => updateForm({ currency: e.target.value.toUpperCase() })}/></label></div><label>Invoice or receipt reference<input maxLength={80} value={form.reference} onChange={e => updateForm({ reference: e.target.value })}/></label><div className="money-inputs">{(['subtotal', 'tax', 'total'] as const).map(key => <label key={key}>{title(key)}<input required inputMode="decimal" pattern="(?:0|[1-9][0-9]{0,14})(?:\.[0-9]{1,4})?" placeholder="0.00" value={form[key]} onChange={e => updateForm({ [key]: e.target.value })}/></label>)}</div><small className="muted">Subtotal + tax must equal total. Confirm zero tax explicitly where applicable.</small><label>Review note<textarea required maxLength={500} placeholder="How did you verify or correct these fields?" value={form.reason} onChange={e => updateForm({ reason: e.target.value })}/></label>{d.duplicate && <label className="checkbox-label"><input type="checkbox" required checked={form.duplicateAcknowledged} onChange={e => updateForm({ duplicateAcknowledged: e.target.checked })}/>I checked the duplicate warning and want to preserve this document review.</label>}<button disabled={!canConfirm || busy}>{busy ? 'Saving…' : 'Confirm document review'}</button></fieldset>{!canConfirm && <p className="footnote">{d.canReview ? 'Review becomes available after safety checks and active processing finish.' : 'Your role can inspect this document but cannot confirm its review.'}</p>}<p className="footnote">Confirmation records your reviewed snapshot. Expense approval and accounting posting are separate later steps.</p></form>}
    </section></div>
  </section>
}

