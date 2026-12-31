import 'fake-indexeddb/auto'
import { afterEach, beforeEach, expect, test } from 'vitest'
import { MacroDb } from '../src/db'
import type { Food } from '../src/domain'

let db: MacroDb
let n = 0
const DAY = '2026-12-31'
const NEXT = '2027-01-01'

beforeEach(() => { db = new MacroDb(`test-${n++}`) })
afterEach(() => db.delete())

const single = async (grams = 100) => ({ name: null, portions: [{ foodId: (await db.foods.toCollection().first())!.id, grams }] })
const named = async (name: string) => ({ ...(await single()), name })
const names = async (date: string, sectionId: string | null) =>
  (await db.range(date, date)).logs.filter((l) => l.sectionId === sectionId).map((l) => l.name)

test('a new database has the starter foods and meals', async () => {
  expect(await db.foods.count()).toBe(34)
  expect(await db.meals.count()).toBe(6)
  const ids = new Set(await db.foods.toCollection().primaryKeys())
  expect((await db.meals.toArray()).flatMap((m) => m.portions).every((p) => ids.has(p.foodId))).toBe(true)
})

test('logged items are copies from the web', async () => {
  const meal = (await db.meals.toArray())[0]!
  const id = await db.log(DAY, meal)
  await db.updateLog(id, { ...meal, portions: [{ ...meal.portions[0]!, grams: 1 }] })
  expect(await db.meals.get(meal.id)).toEqual(meal)
  expect(await db.logs.get(id)).toMatchObject({ source: 'WEB', name: meal.name, portions: [{ grams: 1 }] })
})

test('editing keeps the origin of an item from the phone', async () => {
  const id = await db.log(DAY, await single())
  await db.logs.update(id, { source: 'PHONE' })
  await db.updateLog(id, await single(50))
  expect((await db.logs.get(id))?.source).toBe('PHONE')
})

test('a section of another day is ignored', async () => {
  const section = await db.addSection(NEXT, 'Lunch')
  const id = await db.log(DAY, await single(), section)
  expect((await db.logs.get(id))?.sectionId).toBeNull()
})

test('moving orders items and can change the day', async () => {
  const lunch = await db.addSection(NEXT, 'Lunch')
  const [a, , c] = [await db.log(DAY, await named('a')), await db.log(DAY, await named('b')), await db.log(DAY, await named('c'))]
  await db.moveLog(c, DAY, null, a)
  expect(await names(DAY, null)).toEqual(['c', 'a', 'b'])
  await db.moveLog(a, NEXT, lunch)
  await db.moveLog(c, NEXT, lunch, a)
  expect(await names(DAY, null)).toEqual(['b'])
  expect(await names(NEXT, lunch)).toEqual(['c', 'a'])
  await db.moveLog(c, NEXT, lunch, c)
  expect(await names(NEXT, lunch)).toEqual(['c', 'a'])
})

test('deleting can be undone at the old position, even without its section', async () => {
  const lunch = await db.addSection(DAY, 'Lunch')
  await db.log(DAY, await named('a'))
  const b = await db.log(DAY, await named('b'))
  await db.log(DAY, await named('c'))
  const deleted = (await db.deleteLog(b))!
  expect(await names(DAY, null)).toEqual(['a', 'c'])
  await db.restoreLog(deleted)
  expect(await names(DAY, null)).toEqual(['a', 'b', 'c'])

  const inLunch = (await db.deleteLog(await db.log(DAY, await named('d'), lunch)))!
  await db.deleteSection(lunch)
  await db.restoreLog(inLunch)
  expect((await db.logs.get(inLunch.id))?.sectionId).toBeNull()
})

test('deleting a section keeps its items at the end', async () => {
  const lunch = await db.addSection(DAY, 'Lunch')
  await db.log(DAY, await named('in lunch'), lunch)
  await db.log(DAY, await named('first'))
  await db.deleteSection(lunch)
  expect(await names(DAY, null)).toEqual(['first', 'in lunch'])
})

test('sections swap places', async () => {
  const [a] = [await db.addSection(DAY, 'a'), await db.addSection(DAY, 'b')]
  const order = async () => (await db.range(DAY, DAY)).sections.map((s) => s.name)
  await db.moveSection(a, 1)
  expect(await order()).toEqual(['b', 'a'])
  await db.moveSection(a, 1)
  expect(await order()).toEqual(['b', 'a'])
  await db.moveSection(a, -1)
  expect(await order()).toEqual(['a', 'b'])
})

test('copying a day appends and reuses sections with the same name', async () => {
  const from = await db.addSection(DAY, 'Lunch')
  await db.addSection(DAY, 'Empty')
  await db.log(DAY, await named('new'), from)
  await db.log(DAY, await named('loose'))
  const to = await db.addSection(NEXT, 'lunch')
  await db.log(NEXT, await named('old'), to)

  expect(await db.copyDay(DAY, NEXT)).toBe(2)
  expect(await names(NEXT, to)).toEqual(['old', 'new'])
  expect(await names(NEXT, null)).toEqual(['loose'])
  expect((await db.range(NEXT, NEXT)).sections.map((s) => s.name)).toEqual(['lunch'])
  expect(await names(DAY, from)).toEqual(['new'])
})

test('used foods are only hidden', async () => {
  const all = await db.foods.toArray()
  const [used, unused] = ['Olive oil', 'Beetroot juice'].map((name) => all.find((f) => f.name === name)!) as [Food, Food]
  await db.log(DAY, { name: null, portions: [{ foodId: used.id, grams: 10 }] })
  await db.deleteFood(used.id)
  await db.deleteFood(unused.id)
  expect((await db.foods.get(used.id))?.isHidden).toBe(true)
  expect(await db.foods.get(unused.id)).toBeUndefined()
})
