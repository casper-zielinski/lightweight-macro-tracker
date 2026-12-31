import 'fake-indexeddb/auto'
import { afterEach, beforeEach, expect, test } from 'vitest'
import { exportBackup, importBackup, InvalidBackupError } from '../src/backup'
import { MacroDb } from '../src/db'

let db: MacroDb
let n = 0
beforeEach(() => { db = new MacroDb(`backup-${n++}`) })
afterEach(() => db.delete())

const food = (id: number, name: string) => ({ id, name, referenceGrams: 100, kcal: 100, proteinG: 1, carbsG: 2, fatG: 3, isHidden: false })
/** So exportiert die App: Felder mit Standardwert fehlen. */
const fromApp = () => ({
  version: 2,
  foods: [food(4, 'Oats'), food(9, 'Milk')],
  logs: [
    { id: 1, epochDay: 20818, loggedAtMillis: 1000 },
    { id: 2, epochDay: 20818, loggedAtMillis: 2000, sectionId: 7, position: 1 },
  ],
  meals: [{ id: 1, name: 'Bowl', logId: null }, { id: 2, name: null, logId: 2 }],
  portions: [
    { id: 1, foodId: 4, grams: 50, position: 0, mealId: 1, logId: null },
    { id: 2, foodId: 9, grams: 200, position: 1, mealId: 2, logId: null },
    { id: 3, foodId: 4, grams: 60, position: 0, mealId: 2, logId: null },
    { id: 4, foodId: 9, grams: 250, position: 0, mealId: null, logId: 1 },
  ],
  sections: [{ id: 7, epochDay: 20818, name: 'Breakfast', position: 0 }],
})

/** Die Daten ohne Ids, damit sich zwei Stände vergleichen lassen. */
async function snapshot() {
  const foods = new Map((await db.foods.toArray()).map((f) => [f.id, f.name]))
  const { logs, sections } = await db.range('2000-01-01', '2100-01-01')
  const section = new Map(sections.map((s) => [s.id, s.name]))
  const item = (i: { name: string | null; portions: { foodId: string; grams: number }[] }) =>
    [i.name, ...i.portions.map((p) => `${foods.get(p.foodId)} ${p.grams}`)]
  return {
    foods: [...foods.values()].sort(),
    meals: (await db.meals.toArray()).map(item).sort(),
    logs: logs.map((l) => [l.date, l.loggedAt, section.get(l.sectionId ?? '') ?? null, l.position, l.source, ...item(l)]),
  }
}

test('imports a backup of the app and replaces everything', async () => {
  await importBackup(db, JSON.stringify(fromApp()))
  expect(await snapshot()).toEqual({
    foods: ['Milk', 'Oats'],
    meals: [['Bowl', 'Oats 50']],
    logs: [
      ['2026-12-31', 1000, null, 0, 'PHONE', null, 'Milk 250'],
      ['2026-12-31', 2000, 'Breakfast', 1, 'PHONE', null, 'Oats 60', 'Milk 200'],
    ],
  })
})

test('version 1 without sections still works', async () => {
  const old = { ...fromApp(), version: 1, sections: undefined }
  old.logs[1] = { id: 2, epochDay: 20818, loggedAtMillis: 2000 }
  await importBackup(db, JSON.stringify(old))
  expect(await db.logs.count()).toBe(2)
})

test('export and import give the same data', async () => {
  await importBackup(db, JSON.stringify(fromApp()))
  const before = await snapshot()
  await importBackup(db, await exportBackup(db))
  expect(await snapshot()).toEqual(before)
})

test('uuids and the origin survive', async () => {
  await importBackup(db, JSON.stringify(fromApp()))
  const web = await db.log('2026-12-31', (await db.meals.toArray())[0]!)
  const ids = async () => [await db.foods.toCollection().primaryKeys(), await db.logs.toCollection().primaryKeys()]
  const before = await ids()
  await importBackup(db, await exportBackup(db))
  expect(await ids()).toEqual(before)
  expect((await db.logs.get(web))?.source).toBe('WEB')
})

test('exports only fields the app knows', async () => {
  await importBackup(db, JSON.stringify(fromApp()))
  const file = JSON.parse(await exportBackup(db))
  const keys = (rows: object[]) => [...new Set(rows.flatMap((r) => Object.keys(r)))].sort()
  expect(Object.keys(file).sort()).toEqual(['foods', 'logs', 'meals', 'portions', 'sections', 'version'])
  expect(keys(file.foods)).toEqual(['carbsG', 'fatG', 'id', 'isHidden', 'kcal', 'name', 'proteinG', 'referenceGrams', 'uuid'])
  expect(keys(file.logs)).toEqual(['epochDay', 'id', 'loggedAtMillis', 'position', 'sectionId', 'source', 'uuid'])
  expect(keys(file.meals)).toEqual(['id', 'logId', 'name'])
  expect(keys(file.portions)).toEqual(['foodId', 'grams', 'id', 'logId', 'mealId', 'position'])
  expect(keys(file.sections)).toEqual(['epochDay', 'id', 'name', 'position'])
})

test.each([
  ['no JSON', () => 'hello'],
  ['another JSON', () => '[]'],
  ['a newer version', () => JSON.stringify({ ...fromApp(), version: 4 })],
  ['a broken uuid', () => JSON.stringify({ ...fromApp(), foods: [{ ...food(4, 'Oats'), uuid: 'x' }, food(9, 'Milk')] })],
  ['an unknown food', () => JSON.stringify({ ...fromApp(), foods: [food(4, 'Oats')] })],
  ['a log without item', () => JSON.stringify({ ...fromApp(), portions: fromApp().portions.slice(0, 3) })],
  ['a meal without portions', () => JSON.stringify({ ...fromApp(), meals: [...fromApp().meals, { id: 3, name: 'x', logId: null }] })],
])('rejects %s and keeps the data', async (_, file) => {
  const before = await snapshot()
  await expect(importBackup(db, file())).rejects.toThrow(InvalidBackupError)
  expect(await snapshot()).toEqual(before)
})
