import type { MacroDb } from './db'
import { fromEpochDay, toEpochDay, type Food, type Item, type LogItem, type Meal, type Portion, type Section, type Source } from './domain'

/**
 * Seit Version 3 mit UUIDs und Herkunft: So bleibt ein Eintrag auf allen Geräten derselbe.
 * Dasselbe Dateiformat wie `backup/BackupRepository.kt` in der App, in beide Richtungen.
 * Die App lehnt unbekannte Felder ab. Neue Felder deshalb nur zusammen mit einer neuen Version einführen.
 */
const CURRENT_VERSION = 3

interface Backup {
  version: number
  foods: { id: number; name: string; referenceGrams: number; kcal: number; proteinG: number; carbsG: number; fatG: number; isHidden: boolean; uuid?: string }[]
  logs: { id: number; epochDay: number; loggedAtMillis: number; sectionId?: number | null; position?: number; source?: Source; uuid?: string }[]
  meals: { id: number; name: string | null; logId: number | null }[]
  portions: { id: number; foodId: number; grams: number; position: number; mealId: number | null; logId: number | null }[]
  sections?: { id: number; epochDay: number; name: string; position: number }[]
}

export class InvalidBackupError extends Error {}

function check(condition: unknown, message: string): asserts condition {
  if (!condition) throw new InvalidBackupError(message)
}

const UUID = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/

function parse(json: string): Required<Backup> {
  let data: Backup
  try {
    data = JSON.parse(json)
  } catch {
    throw new InvalidBackupError('Not a JSON file')
  }
  check(typeof data === 'object' && data !== null, 'Not a backup')
  check(Number.isInteger(data.version) && data.version >= 1 && data.version <= CURRENT_VERSION, 'Unsupported version')
  const { foods, logs, meals, portions, sections = [] } = data
  check([foods, logs, meals, portions, sections].every(Array.isArray), 'Missing data')

  const isNumber = (...values: unknown[]) => values.every((v) => typeof v === 'number' && Number.isFinite(v))
  check(
    foods.every((f) => typeof f.name === 'string' && isNumber(f.id, f.referenceGrams, f.kcal, f.proteinG, f.carbsG, f.fatG) && f.referenceGrams > 0),
    'Invalid food',
  )
  check(logs.every((l) => isNumber(l.id, l.epochDay, l.loggedAtMillis)), 'Invalid log')
  check(sections.every((s) => typeof s.name === 'string' && isNumber(s.id, s.epochDay, s.position)), 'Invalid section')
  check(portions.every((p) => isNumber(p.grams, p.position) && p.grams > 0), 'Invalid portion')

  const foodIds = new Set(foods.map((f) => f.id))
  for (const rows of [foods, logs]) {
    const uuids = rows.map((r) => r.uuid).filter((id) => id !== undefined)
    check(uuids.every((id) => typeof id === 'string' && UUID.test(id)) && new Set(uuids).size === uuids.length, 'Invalid uuid')
  }
  check(logs.every((l) => l.source === undefined || l.source === 'PHONE' || l.source === 'WEB'), 'Unknown source')
  const mealIds = new Set(meals.map((m) => m.id))
  const logIds = new Set(logs.map((l) => l.id))
  const sectionDays = new Map(sections.map((s) => [s.id, s.epochDay]))
  check(portions.every((p) => foodIds.has(p.foodId)), 'Portion of an unknown food')
  check(
    portions.every((p) => (p.mealId == null) !== (p.logId == null) && (p.mealId == null ? logIds.has(p.logId!) : mealIds.has(p.mealId))),
    'Portion needs one owner',
  )
  check(logs.every((l) => l.sectionId == null || sectionDays.get(l.sectionId) === l.epochDay), 'Log in a section of another day')
  check(meals.every((m) => m.logId == null || logIds.has(m.logId)), 'Meal of an unknown log')
  const filled = new Set(portions.map((p) => p.mealId))
  check(meals.every((m) => filled.has(m.id)), 'Meal without portions')
  const items = [...portions, ...meals].map((x) => x.logId).filter((id) => id != null)
  check(items.length === logs.length && new Set(items).size === logs.length, 'Log needs exactly one item')
  return { version: data.version, foods, logs, meals, portions, sections }
}

/** Ersetzt alle Daten. Passt die Datei nicht, bleibt alles unverändert. */
export async function importBackup(db: MacroDb, json: string) {
  const backup = parse(json)
  const uuids = (rows: { id: number; uuid?: string }[]) => new Map(rows.map((r) => [r.id, r.uuid ?? crypto.randomUUID()]))
  const foodIds = uuids(backup.foods)
  const sectionIds = uuids(backup.sections)

  const byPosition = [...backup.portions].sort((a, b) => a.position - b.position)
  const portionsOf = (key: 'mealId' | 'logId', id: number): Portion[] =>
    grouped[key].get(id)?.map((p) => ({ foodId: foodIds.get(p.foodId)!, grams: p.grams })) ?? []
  const grouped = {
    mealId: Map.groupBy(byPosition, (p) => p.mealId),
    logId: Map.groupBy(byPosition, (p) => p.logId),
  }
  const mealByLog = new Map(backup.meals.filter((m) => m.logId != null).map((m) => [m.logId, m]))

  const foods: Food[] = backup.foods.map((f) => ({
    id: foodIds.get(f.id)!, name: f.name, referenceGrams: f.referenceGrams,
    kcal: f.kcal, proteinG: f.proteinG, carbsG: f.carbsG, fatG: f.fatG, isHidden: Boolean(f.isHidden),
  }))
  const sections: Section[] = backup.sections.map((s) => ({
    id: sectionIds.get(s.id)!, date: fromEpochDay(s.epochDay), name: s.name, position: s.position,
  }))
  const meals: Meal[] = backup.meals
    .filter((m) => m.logId == null)
    .map((m) => ({ id: crypto.randomUUID(), name: m.name ?? 'Meal', portions: portionsOf('mealId', m.id) }))
  const logs: LogItem[] = backup.logs.map((l) => {
    const meal = mealByLog.get(l.id)
    const item: Item = meal
      ? { name: meal.name, portions: portionsOf('mealId', meal.id) }
      : { name: null, portions: portionsOf('logId', l.id) }
    return {
      ...item, id: l.uuid ?? crypto.randomUUID(), date: fromEpochDay(l.epochDay), loggedAt: l.loggedAtMillis,
      sectionId: l.sectionId == null ? null : sectionIds.get(l.sectionId)!, position: l.position ?? 0, source: l.source ?? 'PHONE',
    }
  })

  // Alte Sync-Stände gehören zu den alten Daten. Was online liegt und hier fehlt, wird danach wieder angeboten.
  await db.transaction('rw', [db.foods, db.meals, db.sections, db.logs, db.sync], async () => {
    await Promise.all([db.sync.clear(), db.foods.clear(), db.meals.clear(), db.sections.clear(), db.logs.clear()])
    await db.foods.bulkAdd(foods)
    await db.meals.bulkAdd(meals)
    await db.sections.bulkAdd(sections)
    await db.logs.bulkAdd(logs)
  })
}

/** Alle Daten als Datei, die auch die App importieren kann. */
export async function exportBackup(db: MacroDb): Promise<string> {
  const [foods, templates, sections, logs] = await db.transaction('r', db.foods, db.meals, db.sections, db.logs, () =>
    Promise.all([db.foods.toArray(), db.meals.toArray(), db.sections.toArray(), db.logs.orderBy('loggedAt').toArray()]),
  )
  const numbers = (rows: { id: string }[]) => new Map(rows.map((r, i) => [r.id, i + 1]))
  const foodIds = numbers(foods)
  const sectionIds = numbers(sections)
  const meals: Backup['meals'] = []
  const portions: Backup['portions'] = []

  const add = (item: Item, logId: number | null) => {
    const isMeal = logId === null || item.name !== null || item.portions.length !== 1
    const mealId = isMeal ? meals.push({ id: meals.length + 1, name: item.name, logId }) : null
    item.portions.forEach((p, position) => {
      portions.push({
        id: portions.length + 1, foodId: foodIds.get(p.foodId)!, grams: p.grams, position, mealId, logId: isMeal ? null : logId,
      })
    })
  }
  templates.forEach((t) => add(t, null))
  logs.forEach((l, i) => add(l, i + 1))

  const backup: Backup = {
    version: CURRENT_VERSION,
    foods: foods.map((f) => ({ ...f, id: foodIds.get(f.id)!, uuid: f.id })),
    logs: logs.map((l, i) => ({
      id: i + 1, epochDay: toEpochDay(l.date), loggedAtMillis: l.loggedAt,
      sectionId: l.sectionId === null ? null : sectionIds.get(l.sectionId)!, position: l.position, source: l.source, uuid: l.id,
    })),
    meals,
    portions,
    sections: sections.map((s) => ({ id: sectionIds.get(s.id)!, epochDay: toEpochDay(s.date), name: s.name, position: s.position })),
  }
  return JSON.stringify(backup, null, 2)
}
