import { useEffect, useRef, useState } from 'react'
import { exportBackup, importBackup, InvalidBackupError } from './backup'
import { ConfirmDialog, Menu } from './components'
import { useLibrary } from './data'
import { db } from './db'
import { isDate, today } from './domain'
import { useToast } from './toast'
import { LibraryView, LogView, PlanView } from './views'

const VIEWS = { log: 'Log', plan: 'Plan', library: 'Foods and meals' } as const
type View = keyof typeof VIEWS

/** Ansicht und Tag stehen in der Adresse (#plan/2026-12-31), damit Zurück und Neuladen funktionieren. */
function readRoute(): { view: View; date: string } {
  const [view = '', date = ''] = location.hash.slice(1).split('/')
  return { view: view in VIEWS ? (view as View) : 'log', date: isDate(date) ? date : today() }
}

export function App() {
  const [route, setRoute] = useState(readRoute)
  const [file, setFile] = useState<File | null>(null)
  const input = useRef<HTMLInputElement>(null)
  const library = useLibrary()
  const toast = useToast()

  useEffect(() => {
    const update = () => setRoute(readRoute())
    window.addEventListener('hashchange', update)
    return () => window.removeEventListener('hashchange', update)
  }, [])
  const go = (view: View, date = route.date) => { location.hash = `${view}/${date}` }

  const save = async () => {
    const url = URL.createObjectURL(new Blob([await exportBackup(db)], { type: 'application/json' }))
    Object.assign(document.createElement('a'), { href: url, download: `macro-tracker-${today()}.json` }).click()
    setTimeout(() => URL.revokeObjectURL(url), 10_000)
  }
  const restore = async (backup: File) => {
    try {
      await importBackup(db, await backup.text())
      toast('Backup imported')
    } catch (e) {
      if (!(e instanceof InvalidBackupError)) console.error(e)
      toast('This file is not a valid backup. Your data is unchanged.')
    }
  }

  return (
    <>
      <header className="top">
        <strong>Macro Tracker</strong>
        <nav aria-label="Views">
          {Object.entries(VIEWS).map(([view, label]) => (
            <a key={view} href={`#${view}/${route.date}`} aria-current={view === route.view ? 'page' : undefined}>{label}</a>
          ))}
        </nav>
        <span className="muted saved">Saved in this browser</span>
        <Menu label="Backup" actions={[{ label: 'Export backup', run: save }, { label: 'Import backup', run: () => input.current?.click() }]} />
        <input
          ref={input}
          type="file"
          accept=".json,application/json"
          hidden
          onChange={(e) => { setFile(e.target.files?.[0] ?? null); e.target.value = '' }}
        />
      </header>
      <main>
        {library && route.view === 'log' && <LogView date={route.date} library={library} onDate={(d) => go('log', d)} />}
        {library && route.view === 'plan' && <PlanView date={route.date} library={library} onDate={(d) => go('plan', d)} onOpenDay={(d) => go('log', d)} />}
        {library && route.view === 'library' && <LibraryView library={library} />}
      </main>
      {file && (
        <ConfirmDialog
          title="Import this backup?"
          text="It replaces everything saved in this browser, also what you logged here. Export a backup first if you want to keep it."
          action="Replace and import"
          onConfirm={() => restore(file)}
          onClose={() => setFile(null)}
        />
      )}
    </>
  )
}
