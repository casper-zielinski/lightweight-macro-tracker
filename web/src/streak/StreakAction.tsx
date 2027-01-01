import { useState, type CSSProperties } from 'react'
import { ConfirmDialog, Dialog } from '../components'
import { ARTS } from './art'
import { DinoHead, DinoScene } from './DinoScene'
import { STAGES, stageIndex, type Streak } from './streak'
import { useStreak } from './useStreak'

const count = (days: number) => `${days} ${days === 1 ? 'day' : 'days'}`
const nameOf = (index: number) => STAGES[index]![0].replace('KingRex', 'King Rex')

/** Dino-Kopf mit der Streak für die Kopfzeile. Öffnet das Streak-Fenster. */
export function StreakAction() {
  const { streak, isSignedIn, reset } = useStreak()
  const [open, setOpen] = useState<'streak' | 'reset' | null>(null)
  if (!streak) return null
  return (
    <>
      <button type="button" className="streak-button" aria-label={`Streak: ${count(streak.days)}`} onClick={() => setOpen('streak')}>
        <DinoHead stage={STAGES[stageIndex(streak.days)]![0]} />
        {streak.days}
      </button>
      {open === 'streak' && <StreakDialog streak={streak} isSignedIn={isSignedIn} onReset={() => setOpen('reset')} onClose={() => setOpen(null)} />}
      {open === 'reset' && (
        <ConfirmDialog
          title="Reset your streak?"
          text={`You lose ${count(streak.days)} and your dino goes back into its egg. You can’t undo this.${isSignedIn ? ' This applies to all devices on your account.' : ''}`}
          action="Reset"
          onConfirm={reset}
          onClose={() => setOpen(null)}
        />
      )}
    </>
  )
}

function StreakDialog({ streak, isSignedIn, onReset, onClose }: { streak: Streak; isSignedIn: boolean; onReset: () => void; onClose: () => void }) {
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
          <br />{isSignedIn ? 'Counts all devices on your account.' : 'Counts this browser only. Sign in to include your phone.'}
        </p>
      </div>
      <button type="button" className="text danger" disabled={streak.days === 0} onClick={onReset}>Reset streak</button>
    </Dialog>
  )
}
