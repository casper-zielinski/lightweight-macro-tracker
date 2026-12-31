import { createContext, useCallback, useContext, useLayoutEffect, useRef, useState, type ReactNode } from 'react'

interface Toast { id: number; text: string; undo?: () => void }

const ToastContext = createContext<(text: string, undo?: () => void) => void>(() => {})
export const useToast = () => useContext(ToastContext)

let nextId = 0

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toast, setToast] = useState<Toast | null>(null)
  const area = useRef<HTMLDivElement>(null)
  // Als Popover neu geöffnet, liegt die Meldung auch über einem offenen Dialog.
  useLayoutEffect(() => {
    if (!toast) return
    area.current?.showPopover()
    return () => area.current?.hidePopover()
  }, [toast])
  const show = useCallback((text: string, undo?: () => void) => {
    const id = ++nextId
    setToast({ id, text, undo })
    setTimeout(() => setToast((t) => (t?.id === id ? null : t)), undo ? 7000 : 3000)
  }, [])
  return (
    <ToastContext value={show}>
      {children}
      <div ref={area} popover="manual" className="toast-area" role="status">
        {toast && (
          <div className="toast" key={toast.id}>
            <span className="grow">{toast.text}</span>
            {toast.undo && <button type="button" onClick={() => { toast.undo?.(); setToast(null) }}>Undo</button>}
          </div>
        )}
      </div>
    </ToastContext>
  )
}
