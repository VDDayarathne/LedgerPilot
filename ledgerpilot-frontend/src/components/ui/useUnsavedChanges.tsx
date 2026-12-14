import { useRef, type ReactNode } from 'react'
import { useBeforeUnload, useBlocker } from 'react-router-dom'
import { Dialog } from './Dialog'

export function useUnsavedChanges(dirty: boolean | (() => boolean)) {
  const saved = useRef(false)
  const blocker = useBlocker(({ currentLocation, nextLocation }) => (typeof dirty === 'function' ? dirty() : dirty) && !saved.current && (currentLocation.pathname !== nextLocation.pathname || currentLocation.search !== nextLocation.search))
  useBeforeUnload(event => { if ((typeof dirty === 'function' ? dirty() : dirty) && !saved.current) { event.preventDefault(); event.returnValue = '' } })
  const warning: ReactNode = <Dialog title="Leave unsaved changes?" size="small" open={blocker.state === 'blocked'} onClose={() => blocker.reset?.()}><p>Your edits have not been saved. Stay here to finish, or discard them and continue.</p><div className="dialog-actions"><button type="button" className="secondary" onClick={() => blocker.reset?.()}>Keep editing</button><button type="button" onClick={() => blocker.proceed?.()}>Discard changes</button></div></Dialog>
  return { warning, allowNavigation: () => { saved.current = true } }
}
