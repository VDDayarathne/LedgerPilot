import { useEffect, useState, type FormEvent } from 'react'
import { api, errorMessage } from '../api/client'
import { Alert, Button, SettingsSection } from './ui/Settings'
import { useAsyncTask } from './ui/useAsyncTask'

type MfaStatus={enabled:boolean;recoveryCodesRemaining:number}
type Enrollment={secret:string;expiresAt:string}
export function MfaSettings({onDirtyChange,onBusyChange,disabled=false}:{onDirtyChange?:(dirty:boolean)=>void;onBusyChange?:(busy:boolean)=>void;disabled?:boolean}) {
  const [status,setStatus]=useState<MfaStatus|null>(null),[loadError,setLoadError]=useState(''),[revision,setRevision]=useState(0)
  const [password,setPassword]=useState(''),[code,setCode]=useState(''),[enrollment,setEnrollment]=useState<Enrollment|null>(null),[codes,setCodes]=useState<string[]>([]),[ended,setEnded]=useState(false)
  const task=useAsyncTask(),busy=task.busy||disabled
  useEffect(()=>{const controller=new AbortController();api.get<MfaStatus>('/auth/mfa',{signal:controller.signal}).then(r=>{setStatus(r.data);setLoadError('')}).catch(e=>{if(!controller.signal.aborted)setLoadError(errorMessage(e))});return()=>controller.abort()},[revision])
  useEffect(()=>{onDirtyChange?.(Boolean(password||code||enrollment||codes.length))},[password,code,enrollment,codes.length,onDirtyChange])
  useEffect(()=>{onBusyChange?.(task.busy)},[task.busy,onBusyChange])
  function action(e:FormEvent){
    e.preventDefault()
    if(busy||!status)return
    void task.run(async()=>{
      const body={password,code}
      if(!status.enabled&&!enrollment){const {data}=await api.post<Enrollment>('/auth/mfa/enroll',body);setEnrollment(data);return}
      if(enrollment){const {data}=await api.post<string[]>('/auth/mfa/enable',body);setCodes(data);setStatus({enabled:true,recoveryCodesRemaining:data.length})}
      else {await api.post('/auth/mfa/disable',body);setStatus({enabled:false,recoveryCodesRemaining:0})}
      setEnded(true);setEnrollment(null);setPassword('');setCode('')
    })
  }
  return <SettingsSection title="Authenticator app" description="Add a second verification step when you sign in.">
    <Alert>{loadError||task.error}</Alert>
    {loadError&&<Button variant="secondary" disabled={busy} onClick={()=>setRevision(r=>r+1)}>Retry security status</Button>}
    {!status&&!loadError&&<p className="settings-copy" role="status"><span className="spinner" aria-hidden="true"/> Loading authenticator status…</p>}
    {ended?<><Alert tone="success">{codes.length?'Authenticator enabled. All sessions have ended. Save these recovery codes before you leave.':'Authenticator disabled. All sessions have ended.'}</Alert>{codes.length>0&&<><p className="settings-copy">Each recovery code works once. Store them privately outside this app; they will not be shown again.</p><ul className="recovery-code-list">{codes.map(item=><li key={item}><code>{item}</code></li>)}</ul></>}<a className="settings-link" href="/login">Sign in again →</a></>:status&&<><div className="settings-security-state" data-enabled={status.enabled}><span aria-hidden="true"/>{status.enabled?`Enabled · ${status.recoveryCodesRemaining} recovery codes remaining`:'Not configured'}</div><form className="settings-form" onSubmit={action}><label>Current password for MFA<input type="password" autoComplete="current-password" required disabled={busy} value={password} onChange={e=>setPassword(e.target.value)}/></label>{enrollment&&<div className="enrollment-key"><p>Enter this key in your authenticator using SHA-1, six digits and a 30-second interval.</p><code>{enrollment.secret}</code><small>Enrollment expires at {new Date(enrollment.expiresAt).toLocaleTimeString()}.</small></div>}{(enrollment||status.enabled)&&<label>Authenticator or recovery code<input autoComplete="one-time-code" required maxLength={100} disabled={busy} value={code} onChange={e=>setCode(e.target.value.trim())}/></label>}<div className="settings-actions"><Button type="submit" variant={status.enabled?'danger':'secondary'} busy={task.busy} disabled={disabled}>{task.busy?'Saving…':status.enabled?'Disable MFA and sign out':enrollment?'Confirm MFA and show recovery codes':'Set up authenticator'}</Button></div></form>{!status.enabled&&!enrollment&&<p className="settings-footnote">Privileged access requires MFA when production security policies are enabled.</p>}</>}
  </SettingsSection>
}
