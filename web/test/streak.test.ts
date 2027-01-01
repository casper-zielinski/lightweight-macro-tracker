import { expect, test } from 'vitest'
import streakKt from '../../app/src/main/java/at/casperzielinski/macrotracker/domain/Streak.kt?raw'
import dinoArtKt from '../../app/src/main/java/at/casperzielinski/macrotracker/ui/streak/DinoArt.kt?raw'
import * as art from '../src/streak/art'
import { STAGES, stageIndex, streakOf } from '../src/streak/streak'

/** Dieselben Fälle wie in `StreakTest.kt`. */
const now = new Date(2026, 11, 31, 20)
const logged = (daysAgo: number, hour = 8) => ({
  date: `${new Date(Date.UTC(2026, 11, 31 - daysAgo)).toISOString().slice(0, 10)}`,
  loggedAt: new Date(2026, 11, 31 - daysAgo, hour).getTime(),
})
const streak = (logs: ReturnType<typeof logged>[], resetAt: number | null = null) => streakOf(logs, resetAt, now)

test('counts days in a row up to today', () => {
  expect(streak([0, 1, 2, 4].map((d) => logged(d)))).toEqual({ days: 3, isTodayLogged: true })
  expect(streak([logged(0, 8), logged(0, 12)]).days).toBe(1)
})

test('stays alive until today is over', () => {
  expect(streak([logged(1), logged(2)])).toEqual({ days: 2, isTodayLogged: false })
})

test('one missed day resets to zero', () => {
  expect(streak([logged(2), logged(3), logged(4)]).days).toBe(0)
  expect(streak([logged(0), logged(2), logged(3)]).days).toBe(1)
  expect(streak([])).toEqual({ days: 0, isTodayLogged: false })
})

test('planned days do not count yet', () => {
  expect(streak([logged(-1), logged(-2)]).days).toBe(0)
  expect(streak([logged(-1), logged(0)]).days).toBe(1)
})

test('after a reset only new logs count', () => {
  const noon = new Date(2026, 11, 31, 12).getTime()
  expect(streak([logged(1), logged(2), logged(0, 9)], noon).days).toBe(0)
  expect(streak([logged(1), logged(2), logged(0, 18)], noon).days).toBe(1)
  // Gestern nach dem Reset nachgetragen: Das holt die alte Streak nicht zurück.
  expect(streak([{ ...logged(1), loggedAt: noon + 60_000 }], noon).days).toBe(0)
})

test('stages follow the streak', () => {
  const name = (days: number) => STAGES[stageIndex(days)]![0]
  expect([0, 2, 3, 14, 365, 366, 1000].map(name)).toEqual(['Hatchling', 'Hatchling', 'Nestling', 'Sprinter', 'Eclipse', 'KingRex', 'KingRex'])
  expect(streak(Array.from({ length: 366 }, (_, i) => logged(i))).days).toBe(366)
})

test('the dino grows on the same days as in the app', () => {
  const stages = [...streakKt.matchAll(/^ {4}(\w+)\((\d+)\),$/gm)].map((m) => [m[1], Number(m[2])])
  expect(STAGES).toEqual(stages)
})

test('the drawing is the one from the app', () => {
  const strings = JSON.stringify(art)
  const paths = [...dinoArtKt.matchAll(/"(M[\d-][^"]*)"/g)].map((m) => m[1]!)
  expect(paths.length).toBeGreaterThan(100)
  expect(paths.filter((p) => !strings.includes(p))).toEqual([])
  const colors = [...dinoArtKt.matchAll(/0x([0-9A-F]{2})([0-9A-F]{6})/g)].map((m) => `#${m[2]}${m[1] === 'FF' ? '' : m[1]}`)
  expect(strings.match(/#[0-9A-F]{6,8}/g)!.sort()).toEqual(colors.sort())
})
