import { PageHeader } from '../components/ui/Settings'
import { DataTable } from '../components/ui/DataTable'
import { StatusBadge } from '../components/ui/StatusBadge'
import { useEffect, useState, type FormEvent } from 'react'
import { BookOpen, CalendarDays, Percent, Plus, Search, CheckCircle2, AlertCircle } from 'lucide-react'
import { Dialog } from '../components/ui/Dialog'
import { api, errorMessage } from '../api/client'

type Account = { id: string; code: string; name: string; type: string; active: boolean; version: number }
type Period = { id: string; name: string; startDate: string; endDate: string; closed: boolean; version: number }
type Tax = { id: string; code: string; name: string; rate: string; accountId: string; recoverable: boolean; active: boolean; version: number }
type Summary = { currency: string; accounts: number; activeAccounts: number; openPeriods: number; activeTaxCodes: number; canManage: boolean }
type Tab = 'accounts' | 'periods' | 'tax-codes'
const types = ['ASSET', 'LIABILITY', 'EQUITY', 'INCOME', 'EXPENSE']
const emptyForm = { code: '', name: '', type: 'EXPENSE', startDate: '', endDate: '', rate: '', accountId: '', recoverable: true }

export function LedgerSetup() {
  const [tab, setTab] = useState<Tab>('accounts'),[sort,setSort]=useState('code,asc')
  const [summary, setSummary] = useState<Summary | null>(null)
  const [accounts, setAccounts] = useState<Account[]>([]), [periods, setPeriods] = useState<Period[]>([]), [taxes, setTaxes] = useState<Tax[]>([])
  const [page, setPage] = useState(0), [totalPages, setTotalPages] = useState(0), [total, setTotal] = useState(0)
  const [q, setQ] = useState(''), [type, setType] = useState(''), [status, setStatus] = useState('')
  const [loading, setLoading] = useState(true), [busy, setBusy] = useState(false), [revision, setRevision] = useState(0)
  const [error, setError] = useState(''), [success, setSuccess] = useState(''), [adding, setAdding] = useState(false)
  const [form, setForm] = useState(emptyForm), [options, setOptions] = useState<Account[]>([])
  const [optionQuery, setOptionQuery] = useState('')
  const [editing, setEditing] = useState<Account | null>(null), [confirmPeriod, setConfirmPeriod] = useState<Period | null>(null), [reason, setReason] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    const delay = setTimeout(() => {
      setLoading(true); setError('')
      Promise.all([api.get<Summary>('/ledger/summary', { signal: controller.signal }), api.get(`/ledger/${tab}`, {
        signal: controller.signal, params: { page, size: 20, sort, ...(tab === 'accounts' ? { q, type: type || undefined, active: status || undefined } : {}) },
      })]).then(([s, rows]) => {
        setSummary(s.data); setTotalPages(rows.data.totalPages); setTotal(rows.data.totalElements)
        if (tab === 'accounts') setAccounts(rows.data.content)
        if (tab === 'periods') setPeriods(rows.data.content)
        if (tab === 'tax-codes') setTaxes(rows.data.content)
      }).catch(e => { if (!controller.signal.aborted) setError(errorMessage(e)) }).finally(() => { if (!controller.signal.aborted) setLoading(false) })
    }, 180)
    return () => { clearTimeout(delay); controller.abort() }
  }, [tab, page, q, type, status, sort, revision])

  useEffect(() => {
    if (!adding || tab !== 'tax-codes') return
    const controller = new AbortController()
    const delay = setTimeout(() => {
      api.get('/ledger/accounts', { signal: controller.signal, params: { active: true, type: form.recoverable ? 'ASSET' : 'LIABILITY', q: optionQuery, size: 200 } })
        .then(r => setOptions(r.data.content)).catch(e => { if (!controller.signal.aborted) setError(errorMessage(e)) })
    }, 180)
    return () => { clearTimeout(delay); controller.abort() }
  }, [adding, tab, form.recoverable, optionQuery])

  const close = () => { if (!busy) { setAdding(false); setEditing(null); setConfirmPeriod(null); setReason(''); setError('') } }
  const reload = (message: string) => { setSuccess(message); setRevision(r => r + 1) }
  const create = async (e: FormEvent) => {
    e.preventDefault(); setBusy(true); setError(''); setSuccess('')
    const payload = tab === 'accounts' ? { code: form.code, name: form.name, type: form.type }
      : tab === 'periods' ? { name: form.name, startDate: form.startDate, endDate: form.endDate }
        : { code: form.code, name: form.name, rate: form.rate, accountId: form.accountId, recoverable: form.recoverable }
    try { await api.post(`/ledger/${tab}`, payload); setAdding(false); setForm(emptyForm); reload('Record created and added to your organization’s ledger setup.') }
    catch (e) { setError(errorMessage(e)) } finally { setBusy(false) }
  }
  const saveAccount = async (e: FormEvent) => {
    e.preventDefault(); if (!editing) return; setBusy(true); setError('')
    try { await api.put(`/ledger/accounts/${editing.id}`, { name: editing.name, active: editing.active, version: editing.version }); setEditing(null); reload('Account updated.') }
    catch (e) { setError(errorMessage(e)) } finally { setBusy(false) }
  }
  const updatePeriod = async (e: FormEvent) => {
    e.preventDefault(); if (!confirmPeriod) return; setBusy(true); setError('')
    try { await api.patch(`/ledger/periods/${confirmPeriod.id}`, { closed: !confirmPeriod.closed, reason, version: confirmPeriod.version }); setConfirmPeriod(null); setReason(''); reload('Period status updated. Your reason is recorded in the audit trail.') }
    catch (e) { setError(errorMessage(e)) } finally { setBusy(false) }
  }
  const toggleTax = async (t: Tax) => {
    setBusy(true); setError(''); setSuccess('')
    try { await api.patch(`/ledger/tax-codes/${t.id}`, { active: !t.active, version: t.version }); reload('Tax code status updated.') }
    catch (e) { setError(errorMessage(e)) } finally { setBusy(false) }
  }
  const changeTab = (next: Tab) => { setLoading(true);setSort(next==='periods'?'startDate,desc':'code,asc');setTab(next); setPage(0); setError(''); setSuccess('') }
  const noun = tab === 'accounts' ? 'account' : tab === 'periods' ? 'period' : 'tax code'
  const modalOpen = adding || !!editing || !!confirmPeriod

  return <section className="page ledger-page">
    <div className="page-heading"><div><PageHeader eyebrow="THE FOUNDATION OF YOUR BOOKS" title="Ledger setup" description="Organize your accounts, define your periods, and map your taxes."/></div><span className="currency-badge">Base currency <b>{summary?.currency ?? '—'}</b></span></div>
    <div className="metric-grid"><article><BookOpen size={20}/><span>Active accounts</span><strong>{summary?.activeAccounts ?? '—'}</strong><small>{summary ? `${summary.accounts} accounts in your chart` : 'Loading your chart'}</small></article><article><CalendarDays size={20}/><span>Open periods</span><strong>{summary?.openPeriods ?? '—'}</strong><small>Dates available for future postings</small></article><article><Percent size={20}/><span>Active tax codes</span><strong>{summary?.activeTaxCodes ?? '—'}</strong><small>Mapped to your ledger accounts</small></article></div>
    <div className="ledger-workspace"><div className="ledger-toolbar"><div className="tabs" role="tablist" aria-label="Ledger setup sections">{([['accounts', 'Chart of accounts'], ['periods', 'Accounting periods'], ['tax-codes', 'Tax codes']] as const).map(([value, title]) => <button key={value} role="tab" id={`tab-${value}`} aria-controls="ledger-tab-panel" aria-selected={tab === value} tabIndex={tab===value?0:-1} onKeyDown={e=>{const tabs:Tab[]=['accounts','periods','tax-codes'];const i=tabs.indexOf(value);const n=e.key==='ArrowRight'?(i+1)%3:e.key==='ArrowLeft'?(i+2)%3:e.key==='Home'?0:e.key==='End'?2:-1;if(n>=0){e.preventDefault();changeTab(tabs[n]);document.getElementById(`tab-${tabs[n]}`)?.focus()}}} onClick={() => changeTab(value)}>{title}</button>)}</div>{summary?.canManage && <button className="compact" onClick={() => { setForm(emptyForm); setOptionQuery(''); setOptions([]); setError(''); setAdding(true) }}><Plus size={16}/> Add {noun}</button>}</div>
      <div id="ledger-tab-panel" role="tabpanel" aria-labelledby={`tab-${tab}`}>
      {tab === 'accounts' && <div className="filter-bar"><label className="search-field"><Search size={17}/><input aria-label="Search accounts" placeholder="Search by account name or code…" value={q} onChange={e => { setQ(e.target.value); setPage(0) }}/></label><select aria-label="Filter by account type" value={type} onChange={e => { setType(e.target.value); setPage(0) }}><option value="">All account types</option>{types.map(t => <option key={t}>{t}</option>)}</select><select aria-label="Filter by account status" value={status} onChange={e => { setStatus(e.target.value); setPage(0) }}><option value="">All statuses</option><option value="true">Active</option><option value="false">Inactive</option></select></div>}
      {!modalOpen && error && <div className="notice" role="alert"><AlertCircle size={16}/>{error}<button className="text-button" onClick={() => setRevision(r => r + 1)}>Retry</button></div>}
      {success && <div className="notice ok" role="status"><CheckCircle2 size={16}/>{success}</div>}
      {tab==='accounts' && <DataTable rows={accounts} rowKey={a=>a.id} caption="Chart of accounts" error={error} loading={loading} page={page} pages={totalPages} total={total} onPage={value=>{setLoading(true);setPage(value)}} sort={sort} onSort={value=>{setLoading(true);setPage(0);setSort(value)}} columns={[
        {key:'code',sortKey:'code',label:'Code',required:true,text:a=>a.code,render:a=><code>{a.code}</code>},
        {key:'name',sortKey:'name',label:'Account name',text:a=>a.name,render:a=><b>{a.name}</b>},
        {key:'type',sortKey:'type',label:'Type',text:a=>a.type,render:a=>a.type},
        {key:'status',sortKey:'active',label:'Status',text:a=>a.active?'Active':'Inactive',render:a=><StatusBadge status={a.active?'ACTIVE':'INACTIVE'}/>},
        {key:'action',label:'Action',text:()=>'',render:a=>summary?.canManage&&<button className="text-button" aria-label={`Edit ${a.name}`} onClick={()=>{setError('');setEditing(a)}}>Edit</button>}
      ]}/>}
      {tab==='periods' && <DataTable rows={periods} rowKey={p=>p.id} caption="Accounting periods" error={error} loading={loading} page={page} pages={totalPages} total={total} onPage={value=>{setLoading(true);setPage(value)}} sort={sort} onSort={value=>{setLoading(true);setPage(0);setSort(value)}} columns={[
        {key:'name',sortKey:'name',label:'Period',required:true,text:p=>p.name,render:p=>p.name},
        {key:'start',sortKey:'startDate',label:'Start date',text:p=>p.startDate,render:p=>p.startDate},
        {key:'end',sortKey:'endDate',label:'End date',text:p=>p.endDate,render:p=>p.endDate},
        {key:'status',sortKey:'closed',label:'Status',text:p=>p.closed?'Closed':'Open',render:p=><StatusBadge status={p.closed?'CLOSED':'OPEN'}/>},
        {key:'action',label:'Action',text:()=>'',render:p=>summary?.canManage&&<button className="text-button" onClick={()=>{setError('');setConfirmPeriod(p)}}>{p.closed?'Reopen':'Close'} period</button>}
      ]}/>}
      {tab==='tax-codes' && <DataTable rows={taxes} rowKey={t=>t.id} caption="Tax codes" error={error} loading={loading} page={page} pages={totalPages} total={total} onPage={value=>{setLoading(true);setPage(value)}} sort={sort} onSort={value=>{setLoading(true);setPage(0);setSort(value)}} columns={[
        {key:'code',sortKey:'code',label:'Code',required:true,text:t=>t.code,render:t=><code>{t.code}</code>},
        {key:'name',sortKey:'name',label:'Tax name',text:t=>t.name,render:t=>t.name},
        {key:'rate',sortKey:'rate',label:'Rate',text:t=>t.rate,render:t=>`${t.rate}%`},
        {key:'treatment',label:'Treatment',text:t=>t.recoverable?'Recoverable':'Payable',render:t=>t.recoverable?'Recoverable':'Payable'},
        {key:'status',sortKey:'active',label:'Status',text:t=>t.active?'Active':'Inactive',render:t=><StatusBadge status={t.active?'ACTIVE':'INACTIVE'}/>},
        {key:'action',label:'Action',text:()=>'',render:t=>summary?.canManage&&<button className="text-button" disabled={busy} onClick={()=>toggleTax(t)}>{t.active?'Deactivate':'Activate'}</button>}
      ]}/>}</div></div>
    <p className="footnote">Changes apply only to your active organization. Account codes, types, tax rates, and period dates are preserved for accounting history.</p>
    <Dialog open={Boolean(adding || editing || confirmPeriod)} title={adding ? `Add ${noun}` : editing ? 'Edit account' : `${confirmPeriod?.closed ? 'Reopen' : 'Close'} period`} onClose={close} busy={busy}>

      {adding && <form onSubmit={create} className="dialog-form">
        {tab !== 'periods' && <label>Code<input autoFocus required maxLength={20} pattern="[A-Z0-9][A-Z0-9_-]{0,19}" value={form.code} onChange={e => setForm({ ...form, code: e.target.value.toUpperCase() })}/><small>Up to 20 letters, numbers, underscores, or hyphens.</small></label>}
        <label>{tab === 'periods' ? 'Period name' : 'Name'}<input autoFocus={tab === 'periods'} required maxLength={tab === 'periods' ? 100 : 160} value={form.name} onChange={e => setForm({ ...form, name: e.target.value })}/></label>
        {tab === 'accounts' && <label>Account type<select value={form.type} onChange={e => setForm({ ...form, type: e.target.value })}>{types.map(t => <option key={t}>{t}</option>)}</select></label>}
        {tab === 'periods' && <div className="row"><label>Start date<input type="date" required value={form.startDate} onChange={e => setForm({ ...form, startDate: e.target.value })}/></label><label>End date<input type="date" required min={form.startDate} value={form.endDate} onChange={e => setForm({ ...form, endDate: e.target.value })}/></label></div>}
        {tab === 'tax-codes' && <><label>Tax rate (%)<input inputMode="decimal" required pattern="(?:0|[1-9][0-9]{0,2})(?:\.[0-9]{1,4})?" placeholder="e.g. 18.0000" value={form.rate} onChange={e => setForm({ ...form, rate: e.target.value })}/><small>Enter the rate applicable to your business, from 0 to 100.</small></label><label>Treatment<select value={String(form.recoverable)} onChange={e => setForm({ ...form, recoverable: e.target.value === 'true', accountId: '' })}><option value="true">Recoverable input tax (asset)</option><option value="false">Payable output tax (liability)</option></select></label><label>Find a mapping account<input placeholder="Search active accounts…" value={optionQuery} onChange={e => setOptionQuery(e.target.value)}/></label><label>Mapped account<select required value={form.accountId} onChange={e => setForm({ ...form, accountId: e.target.value })}><option value="">Select an active {form.recoverable ? 'asset' : 'liability'} account</option>{options.map(a => <option key={a.id} value={a.id}>{a.code} · {a.name}</option>)}</select><small>Showing up to 200 matches. Narrow the search to find an account.</small></label></>}
        {error && <div className="notice" role="alert">{error}</div>}<div className="dialog-actions"><button type="button" className="secondary" disabled={busy} onClick={close}>Cancel</button><button disabled={busy}>{busy ? 'Creating…' : `Create ${noun}`}</button></div>
      </form>}
      {editing && <form onSubmit={saveAccount} className="dialog-form"><p className="muted">{editing.code} · {editing.type}</p><label>Account name<input autoFocus required maxLength={160} value={editing.name} onChange={e => setEditing({ ...editing, name: e.target.value })}/></label><label>Status<select value={String(editing.active)} onChange={e => setEditing({ ...editing, active: e.target.value === 'true' })}><option value="true">Active</option><option value="false">Inactive</option></select></label><p className="muted">An account used by an active tax code must stay active.</p>{error && <div className="notice" role="alert">{error}</div>}<div className="dialog-actions"><button type="button" className="secondary" disabled={busy} onClick={close}>Cancel</button><button disabled={busy}>{busy ? 'Saving…' : 'Save account'}</button></div></form>}
      {confirmPeriod && <form onSubmit={updatePeriod} className="dialog-form"><p>{confirmPeriod.name} · {confirmPeriod.startDate} to {confirmPeriod.endDate}</p><p className="muted">{confirmPeriod.closed ? 'Reopening makes these dates available to future posting workflows.' : 'Closing blocks future posting workflows for these dates.'} This change is audited.</p><label>Reason<textarea autoFocus required maxLength={500} value={reason} onChange={e => setReason(e.target.value)}/></label>{error && <div className="notice" role="alert">{error}</div>}<div className="dialog-actions"><button type="button" className="secondary" disabled={busy} onClick={close}>Cancel</button><button disabled={busy}>{busy ? 'Saving…' : 'Confirm status change'}</button></div></form>}
    </Dialog>
  </section>
}
