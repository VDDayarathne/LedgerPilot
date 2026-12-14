import { useEffect, useId, useRef, type ReactNode } from 'react'
import { X } from 'lucide-react'

let modalCount = 0
let previousOverflow = ''

export type DialogSize = 'small' | 'medium' | 'large' | 'fullscreen' | 'drawer' | 'split'
/** Native modal supplies focus containment, background inertness and nested-dialog stacking. */
export function Dialog({ open, onClose, title, size = 'medium', busy = false, children }: {
  open: boolean; onClose: () => void; title: string; size?: DialogSize; busy?: boolean; children: ReactNode
}) {
  const ref = useRef<HTMLDialogElement>(null), heading = useId()
  useEffect(() => {
    const dialog = ref.current
    if (!open || !dialog) return
    const previous = document.activeElement as HTMLElement | null
    if (modalCount++ === 0) { previousOverflow = document.body.style.overflow; document.body.style.overflow = 'hidden' }
    dialog.showModal()
    dialog.querySelector<HTMLElement>('input:not([disabled]),textarea:not([disabled]),select:not([disabled])')?.focus()
    return () => { dialog.close(); if (--modalCount === 0) document.body.style.overflow = previousOverflow; previous?.focus() }
  }, [open])
  return <dialog ref={ref} className={`ui-dialog ui-dialog--${size}`} aria-labelledby={heading}
    onCancel={e => { e.preventDefault(); if (!busy) onClose() }}>
    <div className="ui-dialog-heading"><h2 id={heading}>{title}</h2><button type="button" className="secondary" aria-label={`Close ${title}`} disabled={busy} onClick={onClose}><X size={18}/></button></div>
    {open && <div className="ui-dialog-body" aria-busy={busy}>{children}</div>}
  </dialog>
}
