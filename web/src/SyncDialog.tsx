import { useEffect, useState, type FormEvent } from 'react'
import { useAccount, useStartAccount } from './account'
import { Dialog, MacroLine } from './components'
import { db } from './db'
import { amount, formatDate, portionMacros, sum, type SharedLog } from './domain'
import { SourceIcon } from './icons'
import { supabase } from './supabase'
import { addToLog, hide, undoAdd, upload, type Pending } from './sync'
import { useToast } from './toast'

export function SyncDialog({ date, onClose }: { date: string; onClose: () => void }) {
  const { user } = useAccount()
  return (
    <Dialog title={user ? 'Sync' : 'Sign in to sync'} onClose={onClose}>
      {user ? <SyncContent date={date} onClose={onClose} /> : <SignIn />}
    </Dialog>
  )
}

const LOGIN_ERRORS: Record<string, string> = {
  over_email_send_rate_limit: 'Too many emails right now. Try again in an hour.',
  email_address_not_authorized: 'Emails can’t be sent to this address yet.',
  email_address_invalid: 'Enter a valid email address.',
  validation_failed: 'Enter a valid email address.',
  otp_expired: 'This code is wrong or has expired.',
}

function SignIn() {
  const start = useStartAccount()
  const [email, setEmail] = useState('')
  const [code, setCode] = useState('')
  const [sent, setSent] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    setError('')
    try {
      start()
      const { auth } = await supabase()
      const result = sent
        ? await auth.verifyOtp({ email, token: code.replace(/\s/g, ''), type: 'email' })
        : await auth.signInWithOtp({ email, options: { emailRedirectTo: location.origin + location.pathname } })
      if (result.error) setError(LOGIN_ERRORS[result.error.code ?? ''] ?? (result.error.status ? result.error.message : 'No connection. Try again later.'))
      else setSent(true)
    } catch {
      setError('No connection. Try again later.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit}>
      <p className="muted">
        {sent
          ? `We sent an email to ${email}. Open the link in it in this browser, or enter the code if it has one.`
          : 'Get items from your phone and upload what you log here. Everything else works without an account.'}
      </p>
      {sent ? (
        <label className="field">Code<input key="code" autoFocus inputMode="numeric" autoComplete="one-time-code" value={code} onChange={(e) => { setCode(e.target.value); setError('') }} /></label>
      ) : (
        <label className="field">Email<input key="email" data-autofocus type="email" autoComplete="email" required value={email} onChange={(e) => { setEmail(e.target.value); setError('') }} /></label>
      )}
      <p className="error" role="alert">{error}</p>
      <footer>
        {sent && <button type="button" className="outline" onClick={() => { setSent(false); setCode(''); setError('') }}>Use another email</button>}
        <button type="submit" className="primary" disabled={busy || (sent && !code.trim())}>{sent ? 'Sign in' : 'Send email'}</button>
      </footer>
    </form>
  )
}

/** Zeigt den gewählten Tag, auf Wunsch alle Tage. */
function SyncContent({ date, onClose }: { date: string; onClose: () => void }) {
  const { user, news, pending: allPending, conflicts, check, remote } = useAccount()
  const [allDays, setAllDays] = useState(false)
  const [allItems, setItems] = useState<SharedLog[] | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [skipNew, setSkipNew] = useState<ReadonlySet<string>>(new Set())
  const [skipUpload, setSkipUpload] = useState<ReadonlySet<string>>(new Set())
  const toast = useToast()
  const userId = user!.id

  const run = async (action: () => Promise<void>) => {
    setBusy(true)
    setError('')
    try {
      await action()
    } catch (e) {
      console.error(e)
      setError('That didn’t work. Check your connection and try again. Nothing was lost.')
    } finally {
      setBusy(false)
    }
  }
  const refresh = () => run(check)
  useEffect(() => { void refresh() }, [check])

  // Die Inhalte kommen erst hier, zum Aussuchen. Ins Log kommt nur, was man bestätigt.
  useEffect(() => {
    if (!news) return
    let cancelled = false
    void run(async () => {
      const loaded = news.newIds.length ? await (await remote()).get(news.newIds) : []
      if (!cancelled) setItems([...news.changed, ...loaded])
    })
    return () => { cancelled = true }
  }, [news, remote])
  const changedIds = new Set(news?.changed.map((c) => c.id))

  const inScope = (day: string) => allDays || day === date
  const items = allItems?.filter((i) => inScope(i.date)) ?? null
  const pending = allPending.filter((p) => inScope(p.content.date))
  const elsewhere = (allItems?.length ?? 0) + allPending.length - (items?.length ?? 0) - pending.length
  const day = formatDate(date, { month: 'short', day: 'numeric' })
  const chosen = (items ?? []).filter((i) => !skipNew.has(i.id))
  const changes = pending.filter((p) => !skipUpload.has(p.content.id))
  const count = (n: number) => `${n} ${n === 1 ? 'item' : 'items'}`

  const add = () => run(async () => {
    const added = await addToLog(db, userId, chosen, news!.versions)
    await check().catch(() => {})
    onClose()
    const { logIds, replaced } = added
    toast([logIds.length && `${count(logIds.length)} added`, replaced.length && `${count(replaced.length)} updated`].filter(Boolean).join(', '), () => void undoAdd(db, userId, added).then(check).catch(() => {}))
  })
  const hideRest = () => run(async () => {
    await hide(db, userId, [...skipNew].filter((id) => items?.some((i) => i.id === id)), news!.versions)
    setSkipNew(new Set())
    await check()
  })
  const send = () => run(async () => {
    await upload(db, userId, await remote(), changes)
    toast(`${count(changes.length)} uploaded`)
  })

  return (
    <>
      <div className="tabs">
        <button type="button" aria-pressed={!allDays} onClick={() => setAllDays(false)}>{day}</button>
        <button type="button" aria-pressed={allDays} onClick={() => setAllDays(true)}>All days{!allDays && elsewhere > 0 && ` (${elsewhere} more)`}</button>
      </div>
      <section className="sync" aria-label="New and changed online">
        <div className="row"><h3 className="grow">New and changed online</h3><button type="button" className="text" disabled={busy} onClick={refresh}>Check again</button></div>
        {items === null ? (
          <p className="muted">{error ? 'Not checked yet.' : 'Checking…'}</p>
        ) : items.length === 0 ? (
          <p className="muted">{allDays ? 'Nothing new.' : 'Nothing new for this day.'}</p>
        ) : (
          <>
            <p className="muted">
              {items.some((i) => changedIds.has(i.id))
                ? 'Selected new items are added to your log. Selected changed items replace the version you have here.'
                : 'Selected items are added below what you already logged. Nothing gets replaced.'}
            </p>
            <CheckList
              rows={items.map((content) => ({
                content,
                note: conflicts.has(content.id) ? 'Changed online and here' : changedIds.has(content.id) ? 'Changed online' : undefined,
              }))} skipped={skipNew}
              onSkip={setSkipNew}
            />
            <footer>
              {items.length > chosen.length && <button type="button" className="outline" disabled={busy} onClick={hideRest}>{items.some((i) => skipNew.has(i.id) && changedIds.has(i.id)) ? 'Dismiss unselected' : 'Hide unselected'}</button>}
              <button type="button" className="primary" disabled={busy || chosen.length === 0} onClick={add}>{chosen.some((i) => changedIds.has(i.id)) ? 'Update my log' : 'Add to my log'}</button>
            </footer>
          </>
        )}
      </section>
      <section className="sync" aria-label="Only in this browser">
        <h3>Only in this browser</h3>
        {pending.length === 0 ? (
          <p className="muted">{items?.some((i) => conflicts.has(i.id))
            ? 'Items changed in both places are listed above. Choose there which version to keep.'
            : allDays ? 'Everything is uploaded.' : 'Everything from this day is uploaded.'}</p>
        ) : (
          <>
            <p className="muted">Upload new and changed items to get them on your phone.</p>
            <CheckList rows={pending.map(({ content, kind }) => ({ content, note: KIND[kind] }))} skipped={skipUpload} onSkip={setSkipUpload} />
            <footer><button type="button" className="primary" disabled={busy || changes.length === 0} onClick={send}>Upload</button></footer>
          </>
        )}
      </section>
      <p className="error" role="alert">{error}</p>
      <div className="row account">
        <span className="grow muted">{user!.email}</span>
        <button type="button" className="text" onClick={() => void supabase().then((c) => c.auth.signOut({ scope: 'local' }))}>Sign out</button>
      </div>
    </>
  )
}

const KIND: Record<Pending['kind'], string> = { new: '', changed: 'Changed', deleted: 'Deleted here, will be deleted online' }

/** Alles ist vorausgewählt. Gemerkt wird, was abgewählt ist. */
function CheckList({ rows, skipped, onSkip }: {
  rows: { content: SharedLog; note?: string }[]; skipped: ReadonlySet<string>; onSkip: (ids: ReadonlySet<string>) => void
}) {
  const days = [...Map.groupBy(rows, (r) => r.content.date)].sort(([a], [b]) => (a < b ? -1 : 1))
  const toggle = (ids: string[], on: boolean) => {
    const next = new Set(skipped)
    for (const id of ids) if (on) next.delete(id); else next.add(id)
    onSkip(next)
  }
  return (
    <div className="check-list">
      {days.map(([date, group]) => {
        const ids = group.map((r) => r.content.id)
        const on = ids.filter((id) => !skipped.has(id)).length
        return (
          <div key={date}>
            <label className="check day-check">
              <input
                type="checkbox"
                checked={on === ids.length}
                ref={(box) => { if (box) box.indeterminate = on > 0 && on < ids.length }}
                onChange={(e) => toggle(ids, e.target.checked)}
              />
              <span className="grow">{formatDate(date, { weekday: 'short', month: 'short', day: 'numeric' })}</span>
            </label>
            {group.map(({ content, note }) => (
              <label className="check" key={content.id}>
                <input type="checkbox" checked={!skipped.has(content.id)} onChange={(e) => toggle([content.id], e.target.checked)} />
                <span className="grow">
                  <span className="name">{content.name ?? content.portions.map((p) => p.food.name).join(', ')}</span>
                  <MacroLine macros={sharedMacros(content)} prefix={[note, content.section, sharedAmount(content)].filter(Boolean).join(' · ')} />
                </span>
                <SourceIcon source={content.source} size={18} />
              </label>
            ))}
          </div>
        )
      })}
    </div>
  )
}

const sharedAmount = ({ portions }: SharedLog) => amount({ portions: portions.map(({ food, grams }) => ({ foodId: food.id, grams })) })

const sharedMacros = ({ portions }: SharedLog) =>
  sum(portions.map(({ food, grams }) => portionMacros({ foodId: food.id, grams }, new Map([[food.id, { ...food, isHidden: false }]]))))
