import { expect, test } from 'vitest'
import * as d from '../src/domain'

const oats: d.Food = { id: 'o', name: 'Oats', referenceGrams: 50, kcal: 186, proteinG: 7, carbsG: 29, fatG: 3.5, isHidden: false }
const foods = new Map([['o', oats]])

test('macros scale with the reference amount', () => {
  expect(d.itemMacros({ name: null, portions: [{ foodId: 'o', grams: 75 }] }, foods)).toEqual({ kcal: 279, proteinG: 10.5, carbsG: 43.5, fatG: 5.25 })
})

test('servings and grams step like in the app', () => {
  expect([0.1, 0.25, 0.5, 1, 2, 1.5].map(d.nextServings)).toEqual([0.25, 0.5, 1, 2, 3, 2.5])
  expect([0.1, 0.25, 1, 1.5, 2, 3].map(d.previousServings)).toEqual([0.1, 0.1, 0.5, 1, 1, 2])
  expect([100, 25, 10].map(d.previousGrams)).toEqual([75, 25, 10])
})

test('scaling down and up gives the old grams back', () => {
  const portions = [{ foodId: 'o', grams: 33 }]
  expect(d.scale(d.scale(portions, 0.1), 10)).toEqual(portions)
})

test('numbers accept a comma and reject anything unclear', () => {
  expect(['1,5', '2.25', '.5', '3.', '0'].map(d.parseNumber)).toEqual([1.5, 2.25, 0.5, 3, 0])
  expect(['', '-1', '1,2,3', 'abc', '1e3'].map(d.parseNumber)).toEqual([null, null, null, null, null])
})

test('weeks run from Monday to Sunday, also across a year', () => {
  const week = d.weekOf('2027-01-03')
  expect([week[0], week[6]]).toEqual(['2026-12-28', '2027-01-03'])
  expect(d.weekOf('2026-12-28')).toEqual(week)
})

test('today follows the local clock', () => {
  expect(d.today(new Date(2026, 11, 31, 23, 59))).toBe('2026-12-31')
  expect(d.today(new Date(2027, 0, 1, 0, 1))).toBe('2027-01-01')
})

test('epoch days match java.time.LocalDate', () => {
  expect(d.toEpochDay('2026-12-31')).toBe(20818)
  expect(d.fromEpochDay(20818)).toBe('2026-12-31')
})

test('invalid dates are rejected', () => {
  expect(['2026-02-30', '2026-2-3', 'x', '2026-02-28'].map(d.isDate)).toEqual([false, false, false, true])
})
