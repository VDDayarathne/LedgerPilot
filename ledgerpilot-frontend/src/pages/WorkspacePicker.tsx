import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ArrowRight, Plus, Search } from 'lucide-react'
import { api, errorMessage } from '../api/client'
import { useAuth } from '../auth/AuthContext'
import { Brand } from '../components/Brand'
import { ThemeToggle } from '../components/ThemeToggle'
import { Dialog } from '../components/ui/Dialog'
import { LoadingPanel } from '../components/ui/LoadingPanel'
import { useAsyncTask } from '../components/ui/useAsyncTask'
import { useConfirmation } from '../components/ui/useConfirmation'
import { Alert, Button, PageHeader } from '../components/ui/Settings'

type Workspace={id:string;name:string;slug:string;status:string;role:string}
const title=(text:string)=>text.toLowerCase().replaceAll('_',' ').replace(/^./,c=>c.toUpperCase())
export function OrganizationList(){
  const {user,selectTenant,logout}=useAuth(),navigate=useNavigate()
  const [items,setItems]=useState<Workspace[]>([]),[loading,setLoading]=useState(true),[error,setError]=useState(''),[revision,setRevision]=useState(0)
  const [query,setQuery]=useState(''),[name,setName]=useState(''),[creating,setCreating]=useState(false),[opening,setOpening]=useState('')
  const selection=useAsyncTask(),creation=useAsyncTask(),confirmation=useConfirmation()
  useEffect(()=>{document.title='Choose a workspace · LedgerPilot';const controller=new AbortController();api.get<Workspace[]>('/organizations',{signal:controller.signal}).then(r=>{setItems(r.data);setError('')}).catch(e=>{if(!controller.signal.aborted)setError(errorMessage(e))}).finally(()=>{if(!controller.signal.aborted)setLoading(false)});return()=>controller.abort()},[revision])
  const choose=(workspace:Workspace)=>void selection.run(async()=>{setOpening(workspace.id);await selectTenant(workspace.id);navigate('/app')}).finally(()=>setOpening(''))
  const closeCreate=()=>{if(creation.busy)return;if(name.trim())confirmation.ask('Discard workspace details?','The workspace has not been created. Discard this name and close the form.',async()=>{setName('');setCreating(false)});else setCreating(false)}
  const visible=items.filter(item=>item.name.toLocaleLowerCase().includes(query.trim().toLocaleLowerCase()))
  return <div className="workspace-gateway"><header className="workspace-topbar"><Brand/><div className="workspace-account"><span>{user?.displayName}</span><ThemeToggle/><Button variant="ghost" size="small" disabled={selection.busy||creation.busy} onClick={()=>void selection.run(async()=>{await logout();navigate('/login')})}>Sign out</Button></div></header>
    <main className="workspace-main"><PageHeader eyebrow="WORKSPACES" title="Choose a workspace" description="Open an organization to continue. Your role applies within each workspace."/>
      <Alert>{error||selection.error}</Alert>
      <div className="workspace-layout"><section className="workspace-directory" aria-label="Your workspaces"><div className="workspace-list-heading"><h2>Your organizations</h2>{!loading&&!error&&<span>{items.length} workspace{items.length===1?'':'s'}</span>}</div>
        {items.length>4&&<label className="workspace-search"><Search size={16} aria-hidden="true"/><span className="sr-only">Search workspaces</span><input type="search" value={query} onChange={e=>setQuery(e.target.value)} placeholder="Search by workspace name"/></label>}
        {loading?<LoadingPanel label="Loading workspaces"/>:error?<div className="workspace-empty"><p>Your workspaces could not be loaded.</p><Button variant="secondary" onClick={()=>{setLoading(true);setRevision(r=>r+1)}}>Try again</Button></div>:!items.length?<div className="workspace-empty"><h3>No workspaces yet</h3><p>Create an organization, or ask an owner to invite you to an existing one.</p><Button onClick={()=>setCreating(true)}>Create workspace</Button></div>:!visible.length?<div className="workspace-empty"><p>No workspace matches “{query}”.</p><Button variant="ghost" onClick={()=>setQuery('')}>Clear search</Button></div>:<><div className="workspace-column-head" aria-hidden="true"><span>Workspace</span><span>Your role</span><span>Status</span><span/></div><ul className="workspace-rows" aria-busy={selection.busy}>{visible.map(item=><li key={item.id}><button className="workspace-row" disabled={selection.busy||creation.busy||item.status!=='ACTIVE'} onClick={()=>choose(item)}><span className="workspace-row-name"><strong>{item.name}</strong><small>{item.slug}</small></span><span className="workspace-role">{title(item.role)}</span><span className="workspace-state" data-active={item.status==='ACTIVE'}>{title(item.status)}</span><span className="workspace-open">{selection.busy&&opening===item.id?<span className="spinner" aria-label="Opening workspace"/>:<ArrowRight size={18} aria-hidden="true"/>}</span></button></li>)}</ul></>}
      </section><aside className="workspace-create"><h2>A separate set of books?</h2><p>Create a workspace for another business. Its members and financial records stay separate.</p><Button variant="secondary" disabled={selection.busy||creation.busy} onClick={()=>setCreating(true)}><Plus size={16} aria-hidden="true"/>Create workspace</Button><p className="workspace-help">To join an existing organization, use the invitation sent by its owner.</p></aside></div>
      <footer className="workspace-footer">Signed in as <strong>{user?.email}</strong></footer>
    </main>
    <Dialog title="Create workspace" open={creating} onClose={closeCreate} busy={creation.busy}><p className="muted">Start an organization with its own members, documents and ledger.</p><form className="settings-form" onSubmit={e=>{e.preventDefault();void creation.run(async()=>{const {data}=await api.post<{id:string}>('/organizations',{name});await selectTenant(data.id);navigate('/app')})}}><label>Workspace name<input autoFocus required maxLength={160} value={name} onChange={e=>setName(e.target.value)} placeholder="Your business name" disabled={creation.busy}/></label><Alert>{creation.error}</Alert><div className="settings-actions"><Button variant="secondary" disabled={creation.busy} onClick={closeCreate}>Cancel</Button><Button type="submit" busy={creation.busy}>{creation.busy?'Creating workspace…':'Create workspace'}</Button></div></form></Dialog>{confirmation.dialog}
  </div>
}
