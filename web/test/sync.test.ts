import 'fake-indexeddb/auto'
import { afterEach, beforeEach, expect, test } from 'vitest'
import { exportBackup, importBackup } from '../src/backup'
import { MacroDb } from '../src/db'
import type { SharedLog } from '../src/domain'
import * as sync from '../src/sync'

const ME = 'me'
const DAY = '2026-12-31'
let n = 0
let web: MacroDb
let other: MacroDb
let online: Map<string, SharedLog>

const remote: sync.Remote = {
  ids: async () => [...online.keys()],
  get: async (ids) => ids.flatMap((id) => structuredClone(online.get(id)) ?? []),
  put: async (logs) => logs.forEach((l) => online.set(l.id, structuredClone(l))),
  remove: async (ids) => ids.forEach((id) => online.delete(id)),
}

beforeEach(() => {
  online = new Map()
  web = new MacroDb(`web-${n++}`)
  other = new MacroDb(`other-${n++}`)
})
afterEach(() => Promise.all([web.delete(), other.delete()]))

const logFood = async (db: MacroDb, name: string, grams = 100, section: string | null = null, date = DAY) => {
  const food = (await db.foods.toArray()).find((f) => f.name === name)!
  return db.log(date, { name: null, portions: [{ foodId: food.id, grams }] }, section)
}
const uploadAll = async (db: MacroDb) => sync.upload(db, ME, remote, await sync.findPending(db, ME))
const getAll = async (db: MacroDb) => sync.addToLog(db, ME, await remote.get(await sync.findNew(db, ME, remote)))
const kinds = async (db: MacroDb) => (await sync.findPending(db, ME)).map((p) => p.kind)
const day = async (db: MacroDb) => {
  const { logs, sections } = await db.range(DAY, DAY)
  const foods = new Map((await db.foods.toArray()).map((f) => [f.id, f.name]))
  return logs.map((l) => [sections.find((s) => s.id === l.sectionId)?.name ?? '-', foods.get(l.portions[0]!.foodId), l.portions[0]!.grams])
}

test('items are appended and nothing is replaced', async () => {
  await logFood(web, 'Honey', 10, await web.addSection(DAY, 'Breakfast'))
  await logFood(web, 'Banana, peeled')
  await uploadAll(web)
  await logFood(other, 'Rice cakes', 30, await other.addSection(DAY, 'breakfast'))
  const foods = await other.foods.count()

  await getAll(other)

  expect((await day(other)).sort()).toEqual([['-', 'Banana, peeled', 100], ['breakfast', 'Honey', 10], ['breakfast', 'Rice cakes', 30]])
  const breakfast = (await other.range(DAY, DAY)).logs.filter((l) => l.sectionId !== null)
  expect(breakfast.map((l) => l.portions[0]!.grams)).toEqual([30, 10])
  expect(await other.foods.count()).toBe(foods)
})

test('fetched items are known, also after deleting them', async () => {
  const id = await logFood(web, 'Honey')
  await uploadAll(web)
  await getAll(other)
  expect(await sync.findNew(other, ME, remote)).toEqual([])
  await other.deleteLog(id)
  expect(await sync.findNew(other, ME, remote)).toEqual([])
  // Nur wo es herkommt, lässt es sich online löschen.
  expect(await kinds(other)).toEqual([])
  expect(online.size).toBe(1)
})

test('changes to a fetched item stay here until they are uploaded', async () => {
  const id = await logFood(web, 'Honey', 10)
  await uploadAll(web)
  await getAll(other)
  expect(await kinds(other)).toEqual([])

  const log = (await other.logs.get(id))!
  await other.updateLog(id, { name: 'More honey', portions: [{ ...log.portions[0]!, grams: 50 }] })
  expect(await kinds(other)).toEqual(['changed'])
  expect(online.get(id)?.portions[0]?.grams).toBe(10)

  await uploadAll(other)
  expect(online.get(id)).toMatchObject({ name: 'More honey', source: 'WEB', portions: [{ grams: 50 }] })
  expect(await kinds(other)).toEqual([])
  // Die Kopie auf dem anderen Gerät bleibt, wie sie ist, und wird nicht noch einmal angeboten.
  expect((await web.logs.get(id))?.portions[0]?.grams).toBe(10)
  expect(await sync.findNew(web, ME, remote)).toEqual([])
})

test('moving an item to another day or section is a change', async () => {
  const id = await logFood(web, 'Honey')
  await uploadAll(web)
  await web.moveLog(id, '2027-01-01', null)
  expect(await kinds(web)).toEqual(['changed'])
  await uploadAll(web)
  expect(online.get(id)?.date).toBe('2027-01-01')
})

test('own items can be deleted online', async () => {
  const id = await logFood(web, 'Honey')
  await uploadAll(web)
  await web.deleteLog(id)
  expect(await kinds(web)).toEqual(['deleted'])
  await uploadAll(web)
  expect(online.size).toBe(0)
  expect(await kinds(web)).toEqual([])
})

test('only selected changes are uploaded', async () => {
  await logFood(web, 'Honey')
  await logFood(web, 'Olive oil')
  await sync.upload(web, ME, remote, (await sync.findPending(web, ME)).slice(0, 1))
  expect(online.size).toBe(1)
  expect(await kinds(web)).toEqual(['new'])
})

test('a failed upload stays pending', async () => {
  await logFood(web, 'Honey')
  const offline = { ...remote, put: () => Promise.reject(new Error('offline')) }
  await expect(sync.upload(web, ME, offline, await sync.findPending(web, ME))).rejects.toThrow('offline')
  expect(await kinds(web)).toEqual(['new'])
})

test('foods with other values become a new food', async () => {
  const honey = (await web.foods.toArray()).find((f) => f.name === 'Honey')!
  await web.saveFood({ ...honey, kcal: 1 })
  await logFood(web, 'Honey')
  await uploadAll(web)
  await getAll(other)
  const foods = (await other.foods.toArray()).filter((f) => f.name === 'Honey')
  expect(foods.map((f) => f.kcal).sort()).toEqual([1, 304])
  expect(await kinds(other)).toEqual([])
})

test('getting items can be undone', async () => {
  await web.saveFood({ id: crypto.randomUUID(), name: 'Only here', referenceGrams: 100, kcal: 1, proteinG: 0, carbsG: 0, fatG: 0, isHidden: false })
  await logFood(web, 'Only here', 5, await web.addSection(DAY, 'Snacks'))
  await uploadAll(web)
  const foods = await other.foods.count()
  const added = await getAll(other)
  expect(await day(other)).toEqual([['Snacks', 'Only here', 5]])

  await sync.undoAdd(other, ME, added)

  expect([await other.logs.count(), await other.sections.count(), await other.foods.count()]).toEqual([0, 0, foods])
  expect(await sync.findNew(other, ME, remote)).toHaveLength(1)
})

test('hidden items are not offered again', async () => {
  const id = await logFood(web, 'Honey')
  await uploadAll(web)
  await sync.hide(other, ME, [id])
  expect(await sync.findNew(other, ME, remote)).toEqual([])
  expect(await kinds(other)).toEqual([])
})

test('each account has its own state', async () => {
  await logFood(web, 'Honey')
  await uploadAll(web)
  expect((await sync.findPending(web, 'someone else')).map((p) => p.kind)).toEqual(['new'])
})

test('an imported phone backup is not offered for upload', async () => {
  const id = await logFood(web, 'Honey')
  await web.logs.update(id, { source: 'PHONE' })
  await importBackup(web, await exportBackup(web))
  expect(await kinds(web)).toEqual([])
})

test('items from a backup are the same items online', async () => {
  await logFood(web, 'Honey')
  await uploadAll(web)
  await importBackup(web, await exportBackup(web))
  expect(await sync.findNew(web, ME, remote)).toEqual([])
})
