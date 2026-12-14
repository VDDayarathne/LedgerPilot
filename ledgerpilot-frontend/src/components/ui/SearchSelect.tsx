import { useId, useState } from 'react'
/** Search narrows only the supplied options. Callers retain server-side source pagination. */
export function SearchSelect({ label, value, onChange, options, placeholder = 'Choose an option', required = false, disabled = false }: {
 label:string;value:string;onChange:(value:string)=>void;options:{value:string;label:string}[];placeholder?:string;required?:boolean;disabled?:boolean
}) {
 const [query,setQuery]=useState(''),id=useId()
 const filtered=options.filter(option=>option.value===value||option.label.toLocaleLowerCase().includes(query.toLocaleLowerCase()))
 return <div className="search-select"><label htmlFor={`${id}-search`}>Search {label.toLocaleLowerCase()}<input id={`${id}-search`} type="search" value={query} disabled={disabled} onChange={e=>setQuery(e.target.value)} placeholder={`Find ${label.toLocaleLowerCase()}…`}/></label><label htmlFor={id}>{label}<select id={id} required={required} disabled={disabled} value={value} onChange={e=>onChange(e.target.value)}><option value="">{placeholder}</option>{filtered.map(option=><option key={option.value} value={option.value}>{option.label}</option>)}</select></label>{query&&<small role="status">{filtered.length} matching or selected options</small>}</div>
}
