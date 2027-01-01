import { useEffect, useId, useRef, useState, type PointerEvent, type ReactNode } from 'react'
import { parseNumber, type Macros } from './domain'
import { CloseIcon, MinusIcon, MoreIcon, PlusIcon } from './icons'

export const round = (value: number) => Math.round(value).toLocaleString('en-US')

export function MacroLine({ macros, prefix }: { macros: Macros; prefix?: string }) {
  return (
    <span className="macro-line">
      {prefix && `${prefix} · `}{round(macros.kcal)} cal · P {round(macros.proteinG)} · C {round(macros.carbsG)} · F {round(macros.fatG)}
    </span>
  )
}

export function MacroTotals({ macros }: { macros: Macros }) {
  const values: [string, string][] = [
    [round(macros.kcal), 'cal'], [`${round(macros.proteinG)}g`, 'Protein'], [`${round(macros.carbsG)}g`, 'Carbs'], [`${round(macros.fatG)}g`, 'Fat'],
  ]
  return <div className="totals">{values.map(([value, label]) => <span key={label}><b>{value}</b> {label}</span>)}</div>
}

/** Fragt vor dem Schließen nach, wenn [dirty] gesetzt ist. [action] steht neben dem Titel. */
export function Dialog({ title, onClose, dirty = false, action, className, children }: {
  title: string; onClose: () => void; dirty?: boolean; action?: ReactNode; className?: string; children: ReactNode
}) {
  const ref = useRef<HTMLDialogElement>(null)
  const titleId = useId()
  const [asking, setAsking] = useState(false)
  useEffect(() => {
    const dialog = ref.current
    if (!dialog || dialog.open) return
    dialog.showModal()
    dialog.querySelector<HTMLElement>('[data-autofocus]')?.focus()
  }, [])
  const close = () => (dirty ? setAsking(true) : onClose())
  return (
    <dialog
      ref={ref}
      className={className}
      aria-labelledby={titleId}
      onPointerDown={(e) => { if (e.target === e.currentTarget && isOutside(e)) close() }}
      onCancel={(e) => { e.preventDefault(); if (e.target === e.currentTarget) close() }}
      // Lässt der Browser sich nicht aufhalten (zweimal Escape), muss der State folgen.
      onClose={(e) => { if (e.target === e.currentTarget) onClose() }}
    >
      <header>
        <h2 id={titleId} className="grow">{title}</h2>
        {action}
        <button type="button" className="icon" aria-label="Close" onClick={close}><CloseIcon /></button>
      </header>
      {asking && (
        <div className="notice" role="alert">
          <span>Discard your changes?</span>
          <button type="button" className="text" onClick={() => setAsking(false)}>Keep editing</button>
          <button type="button" className="text danger" onClick={onClose}>Discard</button>
        </div>
      )}
      {children}
    </dialog>
  )
}

/** Ein Klick auf den Hintergrund trifft das Dialog-Element selbst, aber neben seiner Fläche. */
function isOutside(e: PointerEvent<HTMLDialogElement>) {
  const box = e.currentTarget.getBoundingClientRect()
  return e.clientX < box.left || e.clientX > box.right || e.clientY < box.top || e.clientY > box.bottom
}

export function ConfirmDialog({ title, text, action, onConfirm, onClose }: { title: string; text: string; action: string; onConfirm: () => void; onClose: () => void }) {
  return (
    <Dialog title={title} onClose={onClose}>
      <p className="muted">{text}</p>
      <footer>
        <button type="button" className="outline" onClick={onClose}>Cancel</button>
        <button type="button" className="primary danger" onClick={() => { onClose(); onConfirm() }}>{action}</button>
      </footer>
    </Dialog>
  )
}

export interface MenuAction { label: string; run: () => void; disabled?: boolean }

export function Menu({ label, actions }: { label: string; actions: MenuAction[] }) {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (!open) return
    const outside = (e: globalThis.PointerEvent) => { if (!ref.current?.contains(e.target as Node)) setOpen(false) }
    document.addEventListener('pointerdown', outside)
    return () => document.removeEventListener('pointerdown', outside)
  }, [open])
  return (
    <div
      className="menu"
      ref={ref}
      onKeyDown={(e) => { if (e.key === 'Escape' && open) { e.stopPropagation(); setOpen(false) } }}
      onBlur={(e) => { if (e.relatedTarget && !e.currentTarget.contains(e.relatedTarget)) setOpen(false) }}
    >
      <button type="button" className="icon" aria-label={label} aria-expanded={open} onClick={() => setOpen(!open)}><MoreIcon /></button>
      {open && (
        <div className="menu-list">
          {actions.map((a) => (
            <button type="button" key={a.label} disabled={a.disabled} onClick={() => { setOpen(false); a.run() }}>{a.label}</button>
          ))}
        </div>
      )}
    </div>
  )
}

const show = (value: number) => String(Math.round(value * 100) / 100)

/** Minus, Zahl, Plus. Meldet nur gültige Werte über 0, ungültiger Text springt beim Verlassen zurück. */
export function Stepper({ label, value, onChange, previous, next, unit }: {
  label: string; value: number; onChange: (value: number) => void; previous: (value: number) => number; next: (value: number) => number; unit?: string
}) {
  const [text, setText] = useState<string | null>(null)
  const set = (v: number) => { setText(null); onChange(v) }
  return (
    <div className="stepper">
      <button type="button" className="icon" aria-label={`Decrease ${label}`} disabled={previous(value) === value} onClick={() => set(previous(value))}><MinusIcon /></button>
      <input
        aria-label={label}
        inputMode="decimal"
        value={text ?? show(value)}
        onFocus={(e) => e.target.select()}
        onChange={(e) => {
          setText(e.target.value)
          const parsed = parseNumber(e.target.value)
          if (parsed) onChange(parsed)
        }}
        onBlur={() => setText(null)}
      />
      {unit && <span aria-hidden="true">{unit}</span>}
      <button type="button" className="icon" aria-label={`Increase ${label}`} onClick={() => set(next(value))}><PlusIcon /></button>
    </div>
  )
}
