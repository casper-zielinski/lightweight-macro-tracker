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
let versions: Map<string, string>
let fetched: string[]

const remote: sync.Remote = {
  list: async () => [...online.keys()].map((id) => ({ id, version: versions.get(id)! })),
  get: async (ids) => { fetched.push(...ids); return ids.flatMap((id) => structuredClone(online.get(id)) ?? []) },
  // Wie die Datenbank: Jedes Hochladen ergibt einen neuen Stand, und die Felder kommen in anderer Reihenfolge zurück.
  put: async (logs) => logs.forEach((l) => {
    online.set(l.id, Object.fromEntries(Object.entries(structuredClone(l)).reverse()) as unknown as SharedLog)
    versions.set(l.id, String(n++))
  }),
  remove: async (ids) => ids.forEach((id) => online.delete(id)),
}

beforeEach(() => {
  online = new Map()
  versions = new Map()
  fetched = []
  web = new MacroDb(`web-${n++}`)
  other = new MacroDb(`other-${n++}`)
})
afterEach(() => Promise.all([web.delete(), other.delete()]))

const logFood = async (db: MacroDb, name: string, grams = 100, section: string | null = null, date = DAY) => {
  const food = (await db.foods.toArray()).find((f) => f.name === name)!
  return db.log(date, { name: null, portions: [{ foodId: food.id, grams }] }, section)
}
const uploadAll = async (db: MacroDb) => sync.upload(db, ME, remote, await sync.findPending(db, ME))
const news = (db: MacroDb) => sync.findNews(db, ME, remote)
const newIds = async (db: MacroDb) => (await news(db)).newIds
const changedIds = async (db: MacroDb) => (await news(db)).changed.map((c) => c.id)
const getAll = async (db: MacroDb) => {
  const found = await news(db)
  return sync.addToLog(db, ME, [...(await remote.get(found.newIds)), ...found.changed], found.versions)
}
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
  expect(await newIds(other)).toEqual([])
  await other.deleteLog(id)
  expect(await newIds(other)).toEqual([])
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
  // Die Kopie auf dem anderen Gerät bleibt, wie sie ist, bis man die Änderung holt.
  expect((await web.logs.get(id))?.portions[0]?.grams).toBe(10)
  expect(await newIds(web)).toEqual([])
  expect(await changedIds(web)).toEqual([id])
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
  expect(await newIds(other)).toHaveLength(1)
})

test('hidden items are not offered again', async () => {
  const id = await logFood(web, 'Honey')
  await uploadAll(web)
  await sync.hide(other, ME, [id], (await news(other)).versions)
  expect(await newIds(other)).toEqual([])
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
  expect(await newIds(web)).toEqual([])
})

/** Honey mit 10 g auf beiden Geräten, danach hat [other] daraus 50 g gemacht und hochgeladen. */
const changedElsewhere = async () => {
  const first = await logFood(web, 'Rice cakes', 30)
  const id = await logFood(web, 'Honey', 10)
  await uploadAll(web)
  await getAll(other)
  const log = (await other.logs.get(id))!
  await other.updateLog(id, { name: null, portions: [{ ...log.portions[0]!, grams: 50 }] })
  await uploadAll(other)
  return { first, id }
}

test('a change from another device replaces the item in place', async () => {
  const { first, id } = await changedElsewhere()
  await logFood(web, 'Olive oil', 5)
  expect(await changedIds(web)).toEqual([id])

  const { logIds, replaced } = await getAll(web)

  expect([logIds.length, replaced.length]).toEqual([0, 1])
  expect(await day(web)).toEqual([['-', 'Rice cakes', 30], ['-', 'Honey', 50], ['-', 'Olive oil', 5]])
  expect(await changedIds(web)).toEqual([])
  // Es bleibt das eigene Item: Löschen geht weiter auch online.
  await web.deleteLog(id)
  expect((await sync.findPending(web, ME)).map((p) => p.kind).sort()).toEqual(['deleted', 'new'])
  expect(first).not.toBe(id)
})

test('getting a change can be undone', async () => {
  const { id } = await changedElsewhere()
  const added = await getAll(web)
  await sync.undoAdd(web, ME, added)
  expect((await web.logs.get(id))?.portions[0]?.grams).toBe(10)
  expect(await changedIds(web)).toEqual([id])
  expect(await kinds(web)).toEqual([])
})

test('a dismissed change comes back only after the next change', async () => {
  const { id } = await changedElsewhere()
  await sync.hide(web, ME, [id], (await news(web)).versions)
  expect(await changedIds(web)).toEqual([])
  expect(await kinds(web)).toEqual([])
  expect((await web.logs.get(id))?.portions[0]?.grams).toBe(10)

  const log = (await other.logs.get(id))!
  await other.updateLog(id, { name: 'Again', portions: log.portions })
  await uploadAll(other)
  expect(await changedIds(web)).toEqual([id])
})

test('a change on both devices is offered and nothing is overwritten', async () => {
  const { id } = await changedElsewhere()
  const log = (await web.logs.get(id))!
  await web.updateLog(id, { name: null, portions: [{ ...log.portions[0]!, grams: 77 }] })
  expect(await changedIds(web)).toEqual([id])
  expect((await web.logs.get(id))?.portions[0]?.grams).toBe(77)
  await sync.hide(web, ME, [id], (await news(web)).versions)
  // Die eigene Version lässt sich danach hochladen.
  expect(await kinds(web)).toEqual(['changed'])
})

test('an item deleted here does not come back when it changes', async () => {
  const { id } = await changedElsewhere()
  await web.deleteLog(id)
  expect(await news(web)).toMatchObject({ newIds: [], changed: [] })
})

test('a moved item moves here too', async () => {
  const id = await logFood(web, 'Honey', 10)
  await uploadAll(web)
  await getAll(other)
  await other.moveLog(id, '2027-01-01', await other.addSection('2027-01-01', 'Lunch'))
  await uploadAll(other)
  await getAll(web)
  const log = (await web.logs.get(id))!
  expect([log.date, (await web.sections.get(log.sectionId!))?.name]).toEqual(['2027-01-01', 'Lunch'])
})

test('a change with other food values leaves the food here alone', async () => {
  const id = await logFood(web, 'Honey', 10)
  await uploadAll(web)
  await getAll(other)
  const copy = (await other.logs.get(id))!
  const honey = (await other.foods.get(copy.portions[0]!.foodId))!
  const mine = (await web.foods.toArray()).find((f) => f.name === 'Honey')!
  online.set(id, { ...online.get(id)!, portions: [{ grams: 10, food: { ...mine, kcal: 999 } }] })
  versions.set(id, 'x')
  expect(honey.kcal).toBe(304)

  await getAll(web)

  expect((await web.foods.get(mine.id))?.kcal).toBe(304)
  const used = (await web.foods.get((await web.logs.get(id))!.portions[0]!.foodId))!
  expect([used.kcal, used.isHidden]).toEqual([999, true])
  expect(await kinds(web)).toEqual([])
  expect(await changedIds(web)).toEqual([])
})

test('contents are only loaded for items with another version', async () => {
  await logFood(web, 'Honey')
  await uploadAll(web)
  // Nach dem Hochladen vergleicht der nächste Check einmal, danach ist der Stand bekannt.
  await news(web)
  fetched = []
  expect(await news(web)).toMatchObject({ newIds: [], changed: [] })
  expect(fetched).toEqual([])
})
