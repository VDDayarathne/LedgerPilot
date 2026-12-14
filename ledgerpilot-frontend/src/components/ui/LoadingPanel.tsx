import { FileText } from 'lucide-react'
export function LoadingPanel({label='Loading workspace'}:{label?:string}){
 return <div className="skeleton-list" role="status" aria-label={label}><span className="muted"><FileText size={16} aria-hidden="true"/> {label}…</span>{[1,2,3].map(n=><div className="skeleton" key={n}/>)}</div>
}
