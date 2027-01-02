import type { SupabaseClient } from '@supabase/supabase-js'
import type { SharedLog } from './domain'
import type { RemoteStreaks } from './streak/sync'
import type { OnlineItem, Remote } from './sync'

// Beides ist öffentlich. Was ein Nutzer sehen und ändern darf, regelt die Datenbank (supabase/migrations).
const URL = 'https://lvkpnncqoeliwwrdvcsg.supabase.co'
const PUBLISHABLE_KEY = 'sb_publishable_LG_l1ozEXqb-Nx5tstAgWA_o8G1Zd4U'
const STORAGE_KEY = 'macro-tracker-auth'

let client: Promise<SupabaseClient> | undefined

/** Wird erst geladen, wenn man den Sync braucht. Ohne Account gibt es keine einzige Anfrage. */
export const supabase = () =>
  (client ??= import('@supabase/supabase-js').then(({ createClient }) =>
    createClient(URL, PUBLISHABLE_KEY, { auth: { storageKey: STORAGE_KEY } }),
  ))

/** Es gibt eine gespeicherte Sitzung, oder man kommt gerade vom Link aus der E-Mail. */
export const hasSession = () => localStorage.getItem(STORAGE_KEY) !== null || /[#&](access_token|error_code)=/.test(location.hash)

const TABLE = 'log_items'
const PAGE = 1000
/** Mehr Ids passen nicht sicher in eine Adresse. */
const IDS_PER_REQUEST = 100

interface Row { id: string; date: string; logged_at: string; source: SharedLog['source']; section: string | null; name: string | null; portions: SharedLog['portions'] }

export function supabaseRemote(client: SupabaseClient, userId: string): Remote {
  return {
    async list() {
      const items: OnlineItem[] = []
      for (;;) {
        let query = client.from(TABLE).select('id, updated_at').order('id').limit(PAGE)
        const last = items.at(-1)
        if (last) query = query.gt('id', last.id)
        const { data } = await query.throwOnError()
        items.push(...data.map((r) => ({ id: r.id as string, version: r.updated_at as string })))
        if (data.length < PAGE) return items
      }
    },
    async get(ids) {
      const rows: Row[] = []
      for (const part of chunks(ids, IDS_PER_REQUEST)) {
        const { data } = await client.from(TABLE).select('id, date, logged_at, source, section, name, portions').in('id', part).throwOnError()
        rows.push(...(data as Row[]))
      }
      return rows.map(({ logged_at, ...row }) => ({ ...row, loggedAt: Date.parse(logged_at) }))
    },
    async put(logs) {
      const rows = logs.map(({ loggedAt, ...log }) => ({ ...log, user_id: userId, logged_at: new Date(loggedAt).toISOString() }))
      for (const part of chunks(rows, 200)) await client.from(TABLE).upsert(part, { onConflict: 'user_id,id' }).throwOnError()
    },
    async remove(ids) {
      for (const part of chunks(ids, IDS_PER_REQUEST)) await client.from(TABLE).delete().in('id', part).throwOnError()
    },
  }
}

export function supabaseStreaks(client: SupabaseClient, userId: string): RemoteStreaks {
  return {
    async all() {
      const { data } = await client.from('streaks').select('device_id, days, reset_at').throwOnError()
      return data.map((r) => ({ deviceId: r.device_id, days: r.days, resetAt: r.reset_at && Date.parse(r.reset_at) }))
    },
    async put({ deviceId, days, resetAt }) {
      const row = { user_id: userId, device_id: deviceId, days, reset_at: resetAt && new Date(resetAt).toISOString() }
      await client.from('streaks').upsert(row, { onConflict: 'user_id,device_id' }).throwOnError()
    },
  }
}

function chunks<T>(all: T[], size: number): T[][] {
  return Array.from({ length: Math.ceil(all.length / size) }, (_, i) => all.slice(i * size, (i + 1) * size))
}
