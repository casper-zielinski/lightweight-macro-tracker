import { useLiveQuery } from 'dexie-react-hooks'
import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { useAccount } from '../account'
import { db } from '../db'
import { hasSession, supabase, supabaseStreaks } from '../supabase'
import { streakOf, type Streak } from './streak'
import { daysOf, syncStreak, type Days } from './sync'

const RESET_KEY = 'macro-tracker-streak-reset'
const DEVICE_KEY = 'macro-tracker-device'
/** Die Tage der anderen Geräte, damit die Zahl auch offline und gleich beim Öffnen stimmt. */
const OTHER_DAYS_KEY = 'macro-tracker-streak-others'
/** Mehrere Änderungen kurz hintereinander gehen zusammen hoch. */
const QUIET_MS = 500

function deviceId() {
  const id = localStorage.getItem(DEVICE_KEY) ?? crypto.randomUUID()
  localStorage.setItem(DEVICE_KEY, id)
  return id
}

/** Ohne Anmeldung zählt nur dieser Browser. Undefined, solange noch geladen wird, damit nicht kurz eine 0 aufblitzt. */
export function useStreak(): { streak: Streak | undefined; isSignedIn: boolean; reset: () => void } {
  const userId = useAccount().user?.id
  const [resetAt, setResetAt] = useState(() => Number(localStorage.getItem(RESET_KEY)) || null)
  const [others, setOthers] = useState<Days>(() => (hasSession() ? JSON.parse(localStorage.getItem(OTHER_DAYS_KEY) ?? '{}') : {}))
  // Beim Zurückkommen neu rechnen und abgleichen: Inzwischen kann ein neuer Tag sein oder das Handy etwas geloggt haben.
  const [visit, setVisit] = useState(0)
  useEffect(() => {
    const update = () => setVisit((n) => n + 1)
    const events = ['focus', 'online'] as const
    events.forEach((e) => window.addEventListener(e, update))
    document.addEventListener('visibilitychange', update)
    return () => {
      events.forEach((e) => window.removeEventListener(e, update))
      document.removeEventListener('visibilitychange', update)
    }
  }, [])

  const logs = useLiveQuery(() => db.logs.toArray())
  const days = useMemo(() => logs && daysOf(logs), [logs])

  const saveReset = useCallback((at: number) => {
    localStorage.setItem(RESET_KEY, String(at))
    setResetAt(at)
  }, [])

  // Immer nur ein Abgleich auf einmal, sonst könnte ein älterer Stand den neueren überschreiben.
  const queue = useRef(Promise.resolve())
  useEffect(() => {
    if (!userId || !days) return
    let isCurrent = true
    const timer = setTimeout(() => {
      queue.current = queue.current.then(async () => {
        if (!isCurrent) return
        const result = await syncStreak(supabaseStreaks(await supabase(), userId), { deviceId: deviceId(), days, resetAt })
        if (!isCurrent) return
        localStorage.setItem(OTHER_DAYS_KEY, JSON.stringify(result.days))
        setOthers(result.days)
        if (result.resetAt !== null && result.resetAt !== resetAt) saveReset(result.resetAt)
      }).catch(() => {}) // Offline: beim nächsten Öffnen oder Loggen wieder.
    }, QUIET_MS)
    return () => { isCurrent = false; clearTimeout(timer) }
  }, [userId, days, resetAt, visit, saveReset])

  // Nach dem Abmelden zählt wieder nur dieser Browser.
  const lastUser = useRef(userId)
  useEffect(() => {
    if (lastUser.current && lastUser.current !== userId) {
      localStorage.removeItem(OTHER_DAYS_KEY)
      setOthers({})
    }
    lastUser.current = userId
  }, [userId])

  const all = days && [days, others].flatMap((d) => Object.entries(d).map(([date, loggedAt]) => ({ date, loggedAt })))
  return { streak: all && streakOf(all, resetAt), isSignedIn: userId !== undefined, reset: () => saveReset(Date.now()) }
}
