import { useState, type DragEvent, type ReactNode } from 'react'
import { ConfirmDialog, Dialog, MacroLine, Menu, round } from './components'
import { useSections, type Library } from './data'
import { db } from './db'
import { addDays, amount, formatDate, isDate, itemMacros, itemTitle, sum, type LogItem, type Section } from './domain'
import { PlusIcon, SourceIcon } from './icons'
import { ItemEditor } from './ItemEditor'
import { saveTemplate } from './AddPanel'
import { useToast } from './toast'

const DRAG_TYPE = 'application/x-macro-log'

/** Die Einträge eines Tages mit ihren Sections. [compact] ist die schmale Spalte im Plan. Mit [onAdd] hat jede Section ein Plus. */
export function DayList({ date, logs, sections, library, compact = false, onAdd }: {
  date: string; logs: LogItem[]; sections: Section[]; library: Library; compact?: boolean; onAdd?: (sectionId: string) => void
}) {
  const [editing, setEditing] = useState<LogItem | null>(null)
  const [renaming, setRenaming] = useState<Section | null>(null)
  const [removing, setRemoving] = useState<Section | null>(null)
  const inSection = (id: string | null) => logs.filter((l) => l.sectionId === id)
  const cards = (group: LogItem[]) =>
    group.map((log) => <LogCard key={log.id} log={log} library={library} compact={compact} onOpen={() => setEditing(log)} />)

  return (
    <div className={compact ? 'day compact' : 'day'}>
      <DropZone date={date} sectionId={null}>{cards(inSection(null))}</DropZone>
      {sections.map((section, index) => {
        const group = inSection(section.id)
        return (
          <DropZone key={section.id} date={date} sectionId={section.id} label={section.name}>
            <div className="row section-head">
              <h3 className="grow">{section.name}</h3>
              <span className="muted">{round(sum(group.map((l) => itemMacros(l, library.foods))).kcal)} cal</span>
              {onAdd && <button type="button" className="icon plus" aria-label={`Add to ${section.name}`} onClick={() => onAdd(section.id)}><PlusIcon /></button>}
              {!compact && (
                <Menu
                  label={`${section.name} options`}
                  actions={[
                    { label: 'Rename', run: () => setRenaming(section) },
                    { label: 'Move up', disabled: index === 0, run: () => db.moveSection(section.id, -1) },
                    { label: 'Move down', disabled: index === sections.length - 1, run: () => db.moveSection(section.id, 1) },
                    { label: 'Remove section', run: () => (group.length ? setRemoving(section) : db.deleteSection(section.id)) },
                  ]}
                />
              )}
            </div>
            {cards(group)}
            {group.length === 0 && <p className="empty">Nothing here yet</p>}
          </DropZone>
        )
      })}
      {editing && <LogEditor key={editing.id} log={editing} library={library} onClose={() => setEditing(null)} />}
      {renaming && (
        <SectionDialog
          title="Rename section"
          name={renaming.name}
          action="Rename"
          onSave={(name) => db.renameSection(renaming.id, name)}
          onClose={() => setRenaming(null)}
        />
      )}
      {removing && (
        <ConfirmDialog
          title={`Remove ${removing.name}?`}
          text="Its items stay in your log, without a section."
          action="Remove"
          onConfirm={() => db.deleteSection(removing.id)}
          onClose={() => setRemoving(null)}
        />
      )}
    </div>
  )
}

function LogCard({ log, library, compact, onOpen }: { log: LogItem; library: Library; compact: boolean; onOpen: () => void }) {
  const macros = itemMacros(log, library.foods)
  const title = itemTitle(log, library.foods)
  return (
    <button
      type="button"
      className="log"
      draggable
      data-log={log.id}
      onDragStart={(e) => { e.dataTransfer.setData(DRAG_TYPE, log.id); e.dataTransfer.effectAllowed = 'move' }}
      onClick={onOpen}
    >
      <SourceIcon source={log.source} size={compact ? 16 : 22} />
      <span className="grow">
        <span className="name">{title}</span>
        {compact ? <span className="macro-line">{amount(log)} · {round(macros.kcal)} cal</span> : <MacroLine macros={macros} prefix={amount(log)} />}
      </span>
    </button>
  )
}

/** Nimmt gezogene Einträge an: auf einer Karte davor, sonst ans Ende. */
function DropZone({ date, sectionId, label, children }: { date: string; sectionId: string | null; label?: string; children: ReactNode }) {
  const [over, setOver] = useState(false)
  const accepts = (e: DragEvent) => e.dataTransfer.types.includes(DRAG_TYPE)
  return (
    <section
      className={over ? 'group over' : 'group'}
      aria-label={label ?? 'Without section'}
      onDragOver={(e) => { if (accepts(e)) { e.preventDefault(); setOver(true) } }}
      onDragLeave={(e) => { if (!e.currentTarget.contains(e.relatedTarget as Node | null)) setOver(false) }}
      onDrop={(e) => {
        setOver(false)
        if (!accepts(e)) return
        e.preventDefault()
        const before = (e.target as Element).closest<HTMLElement>('[data-log]')?.dataset.log ?? null
        void db.moveLog(e.dataTransfer.getData(DRAG_TYPE), date, sectionId, before)
      }}
    >
      {children}
    </section>
  )
}

function LogEditor({ log, library, onClose }: { log: LogItem; library: Library; onClose: () => void }) {
  const [date, setDate] = useState(log.date)
  const [sectionId, setSectionId] = useState(log.sectionId)
  const toast = useToast()
  const sections = useSections(date)
  const section = sections.some((s) => s.id === sectionId) ? sectionId : null
  const moved = date !== log.date || section !== log.sectionId

  return (
    <ItemEditor
      title="Edit item"
      item={{ name: log.name, portions: log.portions }}
      library={library}
      dirty={moved && sections.length + Number(date !== log.date) > 0}
      onClose={onClose}
      extra={
        <div className="row place">
          <label className="field">Day<input type="date" value={date} onChange={(e) => { if (isDate(e.target.value)) setDate(e.target.value) }} /></label>
          <label className="field">
            Section
            <select value={section ?? ''} onChange={(e) => setSectionId(e.target.value || null)}>
              <option value="">No section</option>
              {sections.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
            </select>
          </label>
          <button
            type="button"
            className="text danger"
            onClick={async () => {
              const deleted = await db.deleteLog(log.id)
              onClose()
              if (deleted) toast(`${itemTitle(deleted, library.foods)} deleted`, () => db.restoreLog(deleted))
            }}
          >
            Delete
          </button>
        </div>
      }
      actions={[
        { label: 'Save', run: async (item) => { await db.updateLog(log.id, item); if (moved) await db.moveLog(log.id, date, section); onClose() } },
        { label: 'Save to My Meals', needsName: true, run: async (item) => { await saveTemplate(item); toast('Saved to My Meals') } },
      ]}
    />
  )
}

export function SectionDialog({ title, name = '', action, onSave, onClose }: {
  title: string; name?: string; action: string; onSave: (name: string) => void; onClose: () => void
}) {
  const [value, setValue] = useState(name)
  return (
    <Dialog title={title} onClose={onClose}>
      <form onSubmit={(e) => { e.preventDefault(); if (value.trim()) { onSave(value.trim()); onClose() } }}>
        <label className="field">Name<input data-autofocus value={value} onChange={(e) => setValue(e.target.value)} /></label>
        <footer>
          <button type="button" className="outline" onClick={onClose}>Cancel</button>
          <button type="submit" className="primary" disabled={!value.trim()}>{action}</button>
        </footer>
      </form>
    </Dialog>
  )
}

export function CopyDayDialog({ date, onClose }: { date: string; onClose: () => void }) {
  const [target, setTarget] = useState(addDays(date, 1))
  const toast = useToast()
  const long = (d: string) => formatDate(d, { weekday: 'long', month: 'short', day: 'numeric' })
  return (
    <Dialog title={`Copy ${long(date)}`} onClose={onClose}>
      <form
        onSubmit={async (e) => {
          e.preventDefault()
          const count = await db.copyDay(date, target)
          onClose()
          toast(`${count} ${count === 1 ? 'item' : 'items'} copied to ${long(target)}`)
        }}
      >
        <p className="muted">The items are added below what is already there. Nothing gets replaced.</p>
        <label className="field">To<input type="date" value={target} onChange={(e) => { if (isDate(e.target.value)) setTarget(e.target.value) }} /></label>
        <footer>
          <button type="button" className="outline" onClick={onClose}>Cancel</button>
          <button type="submit" className="primary" disabled={target === date}>Copy day</button>
        </footer>
      </form>
    </Dialog>
  )
}
