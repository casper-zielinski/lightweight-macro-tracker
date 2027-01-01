import { useLiveQuery } from 'dexie-react-hooks'
import { useEffect, useState, type CSSProperties } from 'react'
import { ConfirmDialog, Dialog } from '../components'
import { db } from '../db'
import { ARTS } from './art'
import { DinoHead, DinoScene } from './DinoScene'
import { STAGES, stageIndex, streakOf, type Streak } from './streak'

const RESET_KEY = 'macro-tracker-streak-reset'

const count = (days: number) => `${days} ${days === 1 ? 'day' : 'days'}`
const nameOf = (index: number) => STAGES[index]![0].replace('KingRex', 'King Rex')

/** Undefined, solange noch geladen wird, damit nicht kurz eine 0 aufblitzt. */
function useStreak(): [Streak | undefined, () => void] {
  const [resetAt, setResetAt] = useState(() => Number(localStorage.getItem(RESET_KEY)) || null)
  // Beim Zurückkommen neu rechnen: Inzwischen kann ein neuer Tag sein.
  const [, refresh] = useState(0)
  useEffect(() => {
    const update = () => refresh((n) => n + 1)
    document.addEventListener('visibilitychange', update)
    return () => document.removeEventListener('visibilitychange', update)
  }, [])
  const logs = useLiveQuery(() => db.logs.toArray())
  const reset = () => {
    const now = Date.now()
    localStorage.setItem(RESET_KEY, String(now))
    setResetAt(now)
  }
  return [logs && streakOf(logs, resetAt), reset]
}

/** Dino-Kopf mit der Streak für die Kopfzeile. Öffnet das Streak-Fenster. */
export function StreakAction() {
  const [streak, reset] = useStreak()
  const [open, setOpen] = useState<'streak' | 'reset' | null>(null)
  if (!streak) return null
  return (
    <>
      <button type="button" className="streak-button" aria-label={`Streak: ${count(streak.days)}`} onClick={() => setOpen('streak')}>
        <DinoHead stage={STAGES[stageIndex(streak.days)]![0]} />
        {streak.days}
      </button>
      {open === 'streak' && <StreakDialog streak={streak} onReset={() => setOpen('reset')} onClose={() => setOpen(null)} />}
      {open === 'reset' && (
        <ConfirmDialog
          title="Reset your streak?"
          text={`You lose ${count(streak.days)} and your dino goes back into its egg. You can’t undo this.`}
          action="Reset"
          onConfirm={reset}
          onClose={() => setOpen(null)}
        />
      )}
    </>
  )
}

function StreakDialog({ streak, onReset, onClose }: { streak: Streak; onReset: () => void; onClose: () => void }) {
  const index = stageIndex(streak.days)
  const stage = STAGES[index]![0]
  const next = STAGES[index + 1]
  return (
    <Dialog title="Streak" className="streak-dialog" onClose={onClose}>
      <DinoScene stage={stage} />
      <div className="streak-text" style={{ '--accent': ARTS[stage].accent } as CSSProperties}>
        <p className="streak-days">{count(streak.days)}</p>
        <p className="streak-stage">{nameOf(index)}</p>
        <div className="streak-steps" aria-hidden="true">{STAGES.map(([name], i) => <i key={name} className={i <= index ? 'on' : undefined} />)}</div>
        <p>{next ? `${nameOf(index + 1)} in ${count(next[1] - streak.days)}` : 'Fully grown. A full year without a gap.'}</p>
        <p className="muted">
          {streak.days > 0 && !streak.isTodayLogged
            ? 'Nothing logged today yet. Log one item to keep your streak.'
            : 'Log at least one item a day. Miss a day and you start at 0.'}
          <br />Counts the days saved in this browser.
        </p>
      </div>
      <button type="button" className="text danger" disabled={streak.days === 0} onClick={onReset}>Reset streak</button>
    </Dialog>
  )
}
