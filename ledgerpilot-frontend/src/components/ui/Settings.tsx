import './settings.css'
import { type ButtonHTMLAttributes, type ReactNode, useId, useState, useEffect } from 'react'

export function Button({variant='primary',size='default',busy=false,children,className='',disabled,type='button',...props}:ButtonHTMLAttributes<HTMLButtonElement>&{variant?:'primary'|'secondary'|'ghost'|'danger';size?:'default'|'small';busy?:boolean}) {
  return <button {...props} type={type} disabled={disabled||busy} aria-busy={busy||undefined} className={`ui-button ui-button--${variant} ui-button--${size} ${className}`}>{busy&&<span className="spinner" aria-hidden="true"/>}{children}</button>
}
export function PageHeader({eyebrow,title,description,actions}:{eyebrow?:string;title:string;description?:string;actions?:ReactNode}) {
  useEffect(()=>{document.title=`${title} · LedgerPilot`},[title])
  return <div className="ui-page-header"><div>{eyebrow&&<div className="eyebrow">{eyebrow}</div>}<h1>{title}</h1>{description&&<p>{description}</p>}</div>{actions&&<div className="ui-page-actions">{actions}</div>}</div>
}
export function Alert({children,tone='error'}:{children:ReactNode;tone?:'error'|'success'|'info'}) {
  return children?<div className={`ui-alert ui-alert--${tone}`} role={tone==='error'?'alert':'status'}>{children}</div>:null
}
export function SettingsSection({title,description,children,tone='default'}:{title:string;description?:string;children:ReactNode;tone?:'default'|'danger'}) {
  const id=useId()
  return <section className={`settings-section settings-section--${tone}`} aria-labelledby={id}><div className="settings-section-heading"><h2 id={id}>{title}</h2>{description&&<p>{description}</p>}</div><div className="settings-section-body">{children}</div></section>
}
export function SettingsLayout({value,onChange,sections,label}:{value:string;onChange:(id:string)=>void;sections:{id:string;label:string;content:ReactNode}[];label:string}) {
  const id=useId(),[mobile,setMobile]=useState(()=>window.matchMedia('(max-width:760px)').matches)
  useEffect(()=>{const media=window.matchMedia('(max-width:760px)');const changed=(event:MediaQueryListEvent)=>setMobile(event.matches);media.addEventListener('change',changed);return()=>media.removeEventListener('change',changed)},[])
  return <div className="settings-layout"><div className="settings-index" role="tablist" aria-label={label} aria-orientation={mobile?'horizontal':'vertical'}>{sections.map((section,index)=><button key={section.id} type="button" role="tab" id={`${id}-${section.id}`} aria-controls={`${id}-${section.id}-panel`} aria-selected={value===section.id} tabIndex={value===section.id?0:-1} onClick={()=>onChange(section.id)} onKeyDown={e=>{let next=index;if(['ArrowDown','ArrowRight'].includes(e.key))next=(index+1)%sections.length;else if(['ArrowUp','ArrowLeft'].includes(e.key))next=(index+sections.length-1)%sections.length;else if(e.key==='Home')next=0;else if(e.key==='End')next=sections.length-1;else return;e.preventDefault();onChange(sections[next].id);document.getElementById(`${id}-${sections[next].id}`)?.focus()}}>{section.label}</button>)}</div><div className="settings-content">{sections.map(section=><div role="tabpanel" id={`${id}-${section.id}-panel`} aria-labelledby={`${id}-${section.id}`} key={section.id} hidden={section.id!==value}>{section.content}</div>)}</div></div>
}
