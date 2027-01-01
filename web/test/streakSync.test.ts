import { beforeEach, expect, test } from 'vitest'
import { daysOf, syncStreak, type DeviceStreak, type RemoteStreaks } from '../src/streak/sync'

/** Dieselben Regeln wie in `StreakSyncTest.kt`. */
let online: Map<string, DeviceStreak>
let puts: number
const remote: RemoteStreaks = {
  all: async () => structuredClone([...online.values()]),
  put: async (s) => { puts++; online.set(s.deviceId, structuredClone(s)) },
}
beforeEach(() => { online = new Map(); puts = 0 })

const sync = (deviceId: string, days: Record<string, number>, resetAt: number | null = null) => syncStreak(remote, { deviceId, days, resetAt })

test('the last log of a day counts', () => {
  expect(daysOf([{ date: '2026-12-31', loggedAt: 5 }, { date: '2026-12-31', loggedAt: 3 }])).toEqual({ '2026-12-31': 5 })
})

test('devices share their days', async () => {
  await sync('phone', { '2026-12-31': 2, '2026-12-30': 1 })
  await sync('tablet', { '2026-12-31': 9 })
  expect((await sync('web', { '2026-12-29': 1 })).days).toEqual({ '2026-12-31': 9, '2026-12-30': 1 })
  expect(online.size).toBe(3)
})

test('a deleted day no longer counts', async () => {
  await sync('phone', { '2026-12-31': 2 })
  await sync('phone', {})
  expect((await sync('web', {})).days).toEqual({})
})

test('the latest reset applies everywhere', async () => {
  await sync('phone', {}, 50)
  expect((await sync('web', {}, 20)).resetAt).toBe(50)
  expect(online.get('web')?.resetAt).toBe(50)
  expect((await sync('web', {}, 70)).resetAt).toBe(70)
  expect((await sync('phone', {}, 50)).resetAt).toBe(70)
})

test('unchanged days are not sent again', async () => {
  await sync('web', { '2026-12-30': 1, '2026-12-31': 2 })
  await sync('web', { '2026-12-31': 2, '2026-12-30': 1 })
  expect(puts).toBe(1)
})
