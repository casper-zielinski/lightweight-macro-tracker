import { useLiveQuery } from 'dexie-react-hooks'
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { db } from './db'
import { hasSession, supabase, supabaseRemote } from './supabase'
import { findNews, findPending, type News, type Pending, type Remote } from './sync'
import { useToast } from './toast'

interface User { id: string; email: string }

interface Account {
  user: User | null
  /** Was online neu oder geändert ist. Null: noch nicht geprüft oder offline. */
  news: News | null
  /** Was hier noch nicht online ist. Ohne Items, bei denen erst eine Änderung von einem anderen Gerät zu prüfen ist. */
  pending: Pending[]
  /** Auch hier geändert: Die Online-Änderung würde das überschreiben. */
  conflicts: ReadonlySet<string>
  /** Fragt nur, ob es Neues gibt. Holt nichts. */
  check: () => Promise<void>
  remote: () => Promise<Remote>
}

const AccountContext = createContext<Account>({
  user: null, news: null, pending: [], conflicts: new Set(), check: async () => {}, remote: () => Promise.reject(new Error('Signed out')),
})
export const useAccount = () => useContext(AccountContext)

export function AccountProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [news, setNews] = useState<News | null>(null)
  const [started, setStarted] = useState(hasSession)
  const toast = useToast()
  const userId = user?.id

  // Ohne frühere Anmeldung passiert hier nichts, die App lädt Supabase gar nicht erst.
  useEffect(() => {
    if (!started) return
    if (/[#&]error_code=/.test(location.hash)) toast('This link is invalid or has expired. Request a new one.')
    let stop = () => {}
    let cancelled = false
    void supabase().then((client) => {
      if (cancelled) return
      const { data } = client.auth.onAuthStateChange((_, session) => {
        const next = session && { id: session.user.id, email: session.user.email ?? '' }
        setUser((old) => (old?.id === next?.id ? old : next))
      })
      stop = () => data.subscription.unsubscribe()
    })
    return () => { cancelled = true; stop() }
  }, [started, toast])

  const remote = useCallback(async () => {
    if (!userId) throw new Error('Signed out')
    return supabaseRemote(await supabase(), userId)
  }, [userId])

  const check = useCallback(async () => {
    if (userId) setNews(await findNews(db, userId, await remote()))
  }, [userId, remote])

  // Nach dem Öffnen einmal im Hintergrund. Offline bleibt es still.
  useEffect(() => {
    setNews(null)
    check().catch(() => {})
  }, [check])

  const start = useCallback(() => setStarted(true), [])
  const pending = useLiveQuery(async () => (userId ? findPending(db, userId) : []), [userId])
  const value = useMemo(() => {
    const changed = new Set(news?.changed.map((c) => c.id))
    const all = pending ?? []
    return {
      user, news, check, remote,
      pending: all.filter((p) => !changed.has(p.content.id)),
      conflicts: new Set(all.map((p) => p.content.id).filter((id) => changed.has(id))),
    }
  }, [user, news, pending, check, remote])
  return (
    <AccountContext value={value}>
      <StartContext value={start}>{children}</StartContext>
    </AccountContext>
  )
}

/** Ab hier darf die App mit Supabase sprechen: Jemand meldet sich gerade an. */
const StartContext = createContext(() => {})
export const useStartAccount = () => useContext(StartContext)
