import type { MacroDb, SyncRow } from './db'
import type { Food, LogItem, Section, SharedLog } from './domain'

/** Ein Item, das online liegt, noch ohne Inhalt. [version] ändert sich mit jedem Hochladen. */
export interface OnlineItem { id: string; version: string }

/** Die Online-Seite. Im Test durch eine Liste ersetzt. */
export interface Remote {
  list(): Promise<OnlineItem[]>
  get(ids: string[]): Promise<SharedLog[]>
  /** Legt an oder überschreibt. */
  put(logs: SharedLog[]): Promise<void>
  remove(ids: string[]): Promise<void>
}

export interface Pending {
  content: SharedLog
  kind: 'new' | 'changed' | 'deleted'
}

/** Was online anders ist als hier. */
export interface News {
  /** Kennt dieses Gerät noch nicht. Die Inhalte kommen erst zum Aussuchen. */
  newIds: string[]
  /** Gibt es hier schon, wurde aber auf einem anderen Gerät geändert. */
  changed: SharedLog[]
  versions: ReadonlyMap<string, string>
}

/** Was ein Holen angelegt und ersetzt hat, für das Undo. */
export interface Added { logIds: string[]; sectionIds: string[]; foodIds: string[]; replaced: { log: LogItem; row: SyncRow | undefined }[] }

type SharedFood = SharedLog['portions'][number]['food']

const rowsOf = (db: MacroDb, userId: string) => db.sync.where({ userId }).toArray()

/**
 * Fragt, was online neu ist oder sich geändert hat. Inhalte lädt das nur für Items mit einem anderen Stand als zuletzt.
 * Hier gelöschte und ausgeblendete Items bleiben weg, auch wenn sie sich ändern.
 */
export async function findNews(db: MacroDb, userId: string, remote: Remote): Promise<News> {
  const online = await remote.list()
  const rows = new Map((await rowsOf(db, userId)).map((r) => [r.id, r]))
  const local = new Map((await db.logs.toArray()).map((l) => [l.id, l]))
  const versions = new Map(online.map((o) => [o.id, o.version]))

  const stale = online.filter(({ id, version }) => local.has(id) && rows.get(id)?.version !== version)
  const contents = stale.length ? await remote.get(stale.map((o) => o.id)) : []
  const share = await sharer(db)
  const changed: SharedLog[] = []
  const same: SyncRow[] = []
  for (const content of contents) {
    const row = rows.get(content.id)
    const known = row?.content ?? share(local.get(content.id)!)
    if (isSame(known, content)) same.push({ userId, id: content.id, content: known, isOwn: row?.isOwn ?? content.source === 'WEB', version: versions.get(content.id)! })
    else changed.push(content)
  }
  await db.sync.bulkPut(same)
  return { newIds: online.map((o) => o.id).filter((id) => !rows.has(id) && !local.has(id)), changed, versions }
}

/** Hängt neue Items an ihren Tag an und ersetzt die, die es hier schon gibt. Alles andere bleibt, wie es ist. */
export function addToLog(db: MacroDb, userId: string, items: SharedLog[], versions: News['versions']): Promise<Added> {
  return db.transaction('rw', db.foods, db.sections, db.logs, db.sync, async () => {
    const added: Added = { logIds: [], sectionIds: [], foodIds: [], replaced: [] }
    const foods = await db.foods.toArray()

    const create = async (food: Food) => {
      foods.push(food)
      added.foodIds.push(await db.foods.add(food))
      return food.id
    }
    const localFood = async (food: SharedFood): Promise<string> => {
      const match = foods.find((f) => f.id === food.id) ?? foods.find((f) => !f.isHidden && sameFood(f, food))
      return match?.id ?? create({ ...food, isHidden: false })
    }
    /** Eine Änderung soll hier genauso aussehen. Hat das Food hier andere Werte, bekommt der Eintrag eine eigene, unsichtbare Kopie. */
    const exactFood = async (food: SharedFood): Promise<string> => {
      const byId = foods.find((f) => f.id === food.id)
      if (!byId || sameFood(byId, food)) return localFood(food)
      return foods.find((f) => sameFood(f, food))?.id ?? create({ ...food, id: crypto.randomUUID(), isHidden: true })
    }
    const localSection = async (date: string, name: string | null) => {
      if (name === null) return null
      const existing = (await db.sections.where({ date }).sortBy('position')).find((s) => s.name.toLowerCase() === name.toLowerCase())
      if (existing) return existing.id
      const id = await db.addSection(date, name)
      added.sectionIds.push(id)
      return id
    }

    for (const item of [...items].sort((a, b) => a.loggedAt - b.loggedAt)) {
      const old = await db.logs.get(item.id)
      const sectionId = await localSection(item.date, item.section)
      const portions = []
      for (const { food, grams } of item.portions) portions.push({ foodId: await (old ? exactFood(food) : localFood(food)), grams })
      const { id, date, loggedAt, source, name } = item
      const position = old && old.date === date && old.sectionId === sectionId ? old.position : await db.nextPosition(date, sectionId)
      await db.logs.put({ id, date, loggedAt, source, name, portions, sectionId, position })
      if (old) added.replaced.push({ log: old, row: await db.sync.get([userId, id]) })
      else added.logIds.push(id)
    }
    const share = await sharer(db)
    const isOwn = new Map(added.replaced.map(({ log, row }) => [log.id, row?.isOwn ?? log.source === 'WEB']))
    const logs = (await db.logs.bulkGet([...added.logIds, ...isOwn.keys()])).filter((l) => l !== undefined)
    await db.sync.bulkPut(logs.map((l) => ({ userId, id: l.id, content: share(l), isOwn: isOwn.get(l.id) ?? false, version: versions.get(l.id) })))
    return added
  })
}

/** Danach gelten die Items wieder als neu oder geändert. */
export function undoAdd(db: MacroDb, userId: string, { logIds, sectionIds, foodIds, replaced }: Added) {
  return db.transaction('rw', [db.foods, db.meals, db.sections, db.logs, db.sync], async () => {
    await db.logs.bulkDelete(logIds)
    await db.sync.bulkDelete([...logIds, ...replaced.map((r) => r.log.id)].map((id) => [userId, id]))
    await db.logs.bulkPut(replaced.map((r) => r.log))
    await db.sync.bulkPut(replaced.flatMap((r) => r.row ?? []))
    const logs = await db.logs.toArray()
    await db.sections.bulkDelete(sectionIds.filter((id) => !logs.some((l) => l.sectionId === id)))
    const used = new Set([...logs, ...(await db.meals.toArray())].flatMap((i) => i.portions.map((p) => p.foodId)))
    await db.foods.bulkDelete(foodIds.filter((id) => !used.has(id)))
  })
}

/** Neue Items werden hier nicht mehr angeboten. Bei geänderten bleibt die eigene Version, bis sie sich online wieder ändern. */
export function hide(db: MacroDb, userId: string, ids: string[], versions: News['versions']) {
  return db.transaction('rw', db.foods, db.sections, db.logs, db.sync, async () => {
    const share = await sharer(db)
    for (const id of ids) {
      const log = await db.logs.get(id)
      const row = await db.sync.get([userId, id])
      await db.sync.put({
        ...(row ?? { userId, id, content: log ? share(log) : null, isOwn: log?.source === 'WEB' }),
        version: versions.get(id),
      })
    }
  })
}

/**
 * Was sich seit dem letzten Holen oder Hochladen lokal getan hat.
 * Handy-Einträge aus einem Backup zählen nicht: Das Handy hat sie schon, sie kämen dort doppelt an.
 */
export function findPending(db: MacroDb, userId: string): Promise<Pending[]> {
  return db.transaction('r', db.foods, db.sections, db.logs, db.sync, async () => {
    const share = await sharer(db)
    const logs = await db.logs.toArray()
    const rows = await rowsOf(db, userId)
    const byId = new Map(rows.map((r) => [r.id, r]))
    const local = new Set(logs.map((l) => l.id))

    const pending: Pending[] = []
    for (const log of logs) {
      const row = byId.get(log.id)
      const content = share(log)
      if (!row && log.source === 'WEB') pending.push({ content, kind: 'new' })
      else if (row && JSON.stringify(row.content) !== JSON.stringify(content)) pending.push({ content, kind: 'changed' })
    }
    for (const row of rows) {
      if (row.isOwn && row.content && !local.has(row.id)) pending.push({ content: row.content, kind: 'deleted' })
    }
    return pending
  })
}

/** Bringt genau diese Änderungen online. Schlägt etwas fehl, bleiben sie offen. */
export async function upload(db: MacroDb, userId: string, remote: Remote, changes: Pending[]) {
  const saved = changes.filter((c) => c.kind !== 'deleted').map((c) => c.content)
  const deleted = changes.filter((c) => c.kind === 'deleted').map((c) => c.content.id)
  if (saved.length) {
    await remote.put(saved)
    const rows = await db.sync.bulkGet(saved.map((c) => [userId, c.id] as [string, string]))
    await db.sync.bulkPut(saved.map((content, i): SyncRow => ({ userId, id: content.id, content, isOwn: rows[i]?.isOwn ?? true })))
  }
  if (deleted.length) {
    await remote.remove(deleted)
    await db.sync.bulkDelete(deleted.map((id) => [userId, id]))
  }
}

/** Online kommen Felder in anderer Reihenfolge zurück, deshalb kein direkter Vergleich als Text. */
const isSame = (a: SharedLog, b: SharedLog) => key(a) === key(b)
const key = ({ id, date, loggedAt, source, section, name, portions }: SharedLog) =>
  JSON.stringify([id, date, loggedAt, source, section, name, portions.map(({ grams, food }) => [grams, food.id, food.name, ...VALUES.map((v) => food[v])])])

const VALUES = ['referenceGrams', 'kcal', 'proteinG', 'carbsG', 'fatG'] as const

/** Gleicher Name und gleiche Werte: dasselbe Food, auch wenn jedes Gerät es selbst angelegt hat. */
const sameFood = (a: Food, b: Omit<Food, 'isHidden'>) =>
  a.name.trim().toLowerCase() === b.name.trim().toLowerCase() && VALUES.every((key) => a[key] === b[key])

/** Baut die Online-Kopie eines Eintrags. Die Längen entsprechen den Grenzen in der Datenbank. */
async function sharer(db: MacroDb): Promise<(log: LogItem) => SharedLog> {
  const foods = new Map((await db.foods.toArray()).map((f) => [f.id, f]))
  const sections = new Map((await db.sections.toArray()).map((s: Section) => [s.id, s.name]))
  return ({ id, date, loggedAt, source, sectionId, name, portions }) => ({
    id, date, loggedAt, source,
    section: (sectionId && sections.get(sectionId)?.slice(0, 200)) || null,
    name: name?.slice(0, 500) || null,
    portions: portions.flatMap(({ foodId, grams }) => {
      const food = foods.get(foodId)
      if (!food) return []
      const { referenceGrams, kcal, proteinG, carbsG, fatG } = food
      return [{ grams, food: { id: food.id, name: food.name, referenceGrams, kcal, proteinG, carbsG, fatG } }]
    }),
  })
}
