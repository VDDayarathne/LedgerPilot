const success = new Set(['ACTIVE','CLEAN','APPROVE','APPROVED','REVIEWED','POSTED','COMMITTED','CONFIRMED','IMPORTED','RECONCILED'])
const failure = new Set(['REJECTED','REJECT','CONFLICT','FAILED_TERMINAL','FAILED_RETRYABLE'])
const neutral = new Set(['DRAFT','INACTIVE','CANCELLED','UNMATCHED'])
export function StatusBadge({status}:{status:string}){
 const tone=success.has(status)?'success':failure.has(status)?'error':neutral.has(status)?'neutral':'pending'
 const label=status.toLowerCase().replaceAll('_',' ').replace(/^./,c=>c.toUpperCase())
 return <span className={`ui-status ui-status--${tone}`}><span aria-hidden="true"/>{label}</span>
}
