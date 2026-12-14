import { useId, useState, type ReactNode } from 'react'
import { csvCell } from './csv'
import { Download, Settings2 } from 'lucide-react'

export type Column<T> = { key: string; label: string; render: (row: T) => ReactNode; text: (row: T) => string; required?: boolean; sortKey?: string }
export function DataTable<T>({ rows, columns, rowKey, caption, loading = false, empty = 'No records match this view.', page, pages, total, onPage, sort, onSort, error = '' }: {
  rows: T[]; columns: Column<T>[]; rowKey: (row: T) => string; caption: string; loading?: boolean; empty?: string;
  page: number; pages: number; total: number; onPage: (page: number) => void; sort?: string; onSort?: (sort: string) => void; error?: string
}) {
  const [hidden, setHidden] = useState<string[]>([]), [selected, setSelected] = useState<string[]>([]), id = useId()
  const visible = columns.filter(c => !hidden.includes(c.key))
  const selectedRows = rows.filter(row => selected.includes(rowKey(row)))
  const exportRows = () => {
    const output = selectedRows.length ? selectedRows : rows
    const csv = '\uFEFF' + [visible.map(c => csvCell(c.label)).join(','), ...output.map(row => visible.map(c => csvCell(c.text(row))).join(','))].join('\r\n')
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
    const anchor = document.createElement('a'); anchor.href = url; anchor.download = `${caption.toLowerCase().replace(/[^a-z0-9]+/g, '-')}.csv`; anchor.click(); setTimeout(() => URL.revokeObjectURL(url), 1000)
  }
  const changePage = (next: number) => { setSelected([]); onPage(next) }
  return <div className="ui-data-table" aria-busy={loading}>
    <div className="ui-table-tools"><span role="status">{error ? "Records unavailable" : loading ? "Loading records…" : `${total} records`}{selectedRows.length > 0 && ` · ${selectedRows.length} selected on this page`}</span><div className="actions">
      <details className="ui-columns" onKeyDown={e=>{if(e.key==='Escape'){e.currentTarget.open=false;e.currentTarget.querySelector('summary')?.focus()}}}><summary><Settings2 size={16}/>Columns</summary><fieldset><legend className="sr-only">Visible columns</legend>{columns.map(c => <label key={c.key}><input type="checkbox" checked={!hidden.includes(c.key)} disabled={c.required} onChange={e => setHidden(current => e.target.checked ? current.filter(k => k !== c.key) : [...current, c.key])}/>{c.label}</label>)}</fieldset></details>
      <button type="button" className="secondary compact" disabled={!!error || loading || !rows.length} onClick={exportRows}><Download size={16}/>{selectedRows.length ? 'Export selected' : 'Export this page'}</button>
    </div></div>
    {error ? <div className="ledger-empty" role="status"><h2>Results could not be loaded</h2><p>Use the error message above to retry. Previous results are hidden to avoid showing stale data.</p></div> : loading ? <div className="skeleton-list" role="status"><span className="sr-only">Loading {caption}</span>{[1,2,3].map(n => <div className="skeleton" key={n}/>)}</div> : !rows.length ? <div className="ledger-empty"><h2>{empty}</h2><p>Adjust the filters or add a record to get started.</p></div> : <div className="table-scroll" role="region" aria-label={`${caption} table, scroll horizontally for more columns`} tabIndex={0}><table className="ledger-table"><caption className="sr-only">{caption}</caption><thead><tr><th scope="col"><input type="checkbox" aria-label={`Select all ${caption} on this page`} checked={rows.length > 0 && selectedRows.length === rows.length} onChange={e => setSelected(e.target.checked ? rows.map(rowKey) : [])}/></th>{visible.map(c => <th scope="col" key={c.key} aria-sort={Boolean(c.sortKey)&&sort?.split(',')[0]===c.sortKey?(sort?.endsWith(',desc')?'descending':'ascending'):undefined}>{c.sortKey&&onSort?<button type="button" className="table-sort" disabled={loading} aria-label={`Sort by ${c.label}`} onClick={()=>{setSelected([]);onSort(`${c.sortKey},${sort===`${c.sortKey},asc`?'desc':'asc'}`)}}>{c.label}<span aria-hidden="true">{sort===`${c.sortKey},asc`?' ↑':sort===`${c.sortKey},desc`?' ↓':' ↕'}</span></button>:c.label}</th>)}</tr></thead><tbody>{rows.map(row => <tr key={rowKey(row)}><td><input type="checkbox" aria-label={`Select ${columns[0].text(row)}`} checked={selected.includes(rowKey(row))} onChange={e => setSelected(current => e.target.checked ? [...current, rowKey(row)] : current.filter(k => k !== rowKey(row)))}/></td>{visible.map(c => <td key={c.key}>{c.render(row)}</td>)}</tr>)}</tbody></table></div>}
    <div className="pagination"><span id={id}>Page {Math.min(page + 1, Math.max(1,pages))} of {Math.max(1,pages)} · exports contain only this page or its selection</span><div><button type="button" className="secondary compact" disabled={!!error || loading || page === 0} onClick={() => changePage(page - 1)}>Previous</button><button type="button" className="secondary compact" disabled={!!error || loading || page + 1 >= pages} onClick={() => changePage(page + 1)}>Next</button></div></div>
  </div>
}
