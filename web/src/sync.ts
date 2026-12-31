import type { MacroDb, SyncRow } from './db'
import type { Food, LogItem, Section, SharedLog } from './domain'

/** Die Online-Seite. Im Test durch eine Liste ersetzt. */
export interface Remote {
  ids(): Promise<string[]>
  get(ids: string[]): Promise<SharedLog[]>
  /** Legt an oder überschreibt. */
  put(logs: SharedLog[]): Promise<void>
  remove(ids: string[]): Promise<void>
}

export interface Pending {
  content: SharedLog
  kind: 'new' | 'changed' | 'deleted'
}

/** Was ein Holen angelegt hat, für das Undo. */
export interface Added { logIds: string[]; sectionIds: string[]; foodIds: string[] }

const rowsOf = (db: MacroDb, userId: string) => db.sync.where({ userId }).toArray()

/** Online-Items, die dieses Gerät noch nicht kennt. */
export async function findNew(db: MacroDb, userId: string, remote: Remote): Promise<string[]> {
  const online = await remote.ids()
  const known = new Set<string>((await rowsOf(db, userId)).map((r) => r.id))
  for (const id of await db.logs.toCollection().primaryKeys()) known.add(id)
  return online.filter((id) => !known.has(id))
}

/** Hängt Kopien an den jeweiligen Tag an. Vorhandene Einträge und Foods bleiben, wie sie sind. */
export function addToLog(db: MacroDb, userId: string, items: SharedLog[]): Promise<Added> {
  return db.transaction('rw', db.foods, db.sections, db.logs, db.sync, async () => {
    const added: Added = { logIds: [], sectionIds: [], foodIds: [] }
    const foods = await db.foods.toArray()

    const localFood = async (food: SharedLog['portions'][number]['food']): Promise<string> => {
      const match = foods.find((f) => f.id === food.id) ?? foods.find((f) => !f.isHidden && sameFood(f, food))
      if (match) return match.id
      const created = { ...food, isHidden: false }
      foods.push(created)
      added.foodIds.push(await db.foods.add(created))
      return created.id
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
      if (await db.logs.get(item.id)) continue
      const sectionId = await localSection(item.date, item.section)
      const portions = []
      for (const { food, grams } of item.portions) portions.push({ foodId: await localFood(food), grams })
      const { id, date, loggedAt, source, name } = item
      await db.logs.add({ id, date, loggedAt, source, name, portions, sectionId, position: await db.nextPosition(date, sectionId) })
      added.logIds.push(id)
    }
    const share = await sharer(db)
    const logs = (await db.logs.bulkGet(added.logIds)).filter((l) => l !== undefined)
    await db.sync.bulkPut(logs.map((l) => ({ userId, id: l.id, content: share(l), isOwn: false })))
    return added
  })
}

/** Danach gelten die Items wieder als neu. */
export function undoAdd(db: MacroDb, userId: string, { logIds, sectionIds, foodIds }: Added) {
  return db.transaction('rw', [db.foods, db.meals, db.sections, db.logs, db.sync], async () => {
    await db.logs.bulkDelete(logIds)
    await db.sync.bulkDelete(logIds.map((id) => [userId, id]))
    const logs = await db.logs.toArray()
    await db.sections.bulkDelete(sectionIds.filter((id) => !logs.some((l) => l.sectionId === id)))
    const used = new Set([...logs, ...(await db.meals.toArray())].flatMap((i) => i.portions.map((p) => p.foodId)))
    await db.foods.bulkDelete(foodIds.filter((id) => !used.has(id)))
  })
}

/** Diese Items werden hier nicht mehr angeboten. Online bleiben sie. */
export async function hide(db: MacroDb, userId: string, ids: string[]) {
  await db.sync.bulkPut(ids.map((id) => ({ userId, id, content: null, isOwn: false })))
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
