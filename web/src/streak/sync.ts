/** Je Tag der Zeitpunkt des letzten Eintrags. */
export type Days = Record<string, number>

/** Die Streak eines Geräts, so wie sie online liegt. */
export interface DeviceStreak { deviceId: string; days: Days; resetAt: number | null }

/** Die Online-Seite, eine Zeile je Gerät des Accounts. Im Test durch eine Liste ersetzt. */
export interface RemoteStreaks {
  all(): Promise<DeviceStreak[]>
  put(streak: DeviceStreak): Promise<void>
}

export function daysOf(logs: { date: string; loggedAt: number }[]): Days {
  const days: Days = {}
  for (const { date, loggedAt } of logs) days[date] = Math.max(loggedAt, days[date] ?? 0)
  return days
}

/**
 * Hält die Streak auf allen Geräten gleich. Anders als Log-Items läuft das von selbst, sobald man angemeldet ist.
 * Hoch gehen nur die Tage und der Reset.
 *
 * Jedes Gerät schreibt nur seine eigene Zeile, gezählt werden alle zusammen. Der späteste Reset gilt überall.
 * Dieselben Regeln stehen in `sync/StreakSync.kt`.
 *
 * Gibt zurück, was die anderen Geräte beitragen, und den gültigen Reset.
 */
export async function syncStreak(remote: RemoteStreaks, local: DeviceStreak): Promise<{ days: Days; resetAt: number | null }> {
  const online = await remote.all()
  const resetAt = Math.max(local.resetAt ?? 0, ...online.map((s) => s.resetAt ?? 0)) || null
  const own = online.find((s) => s.deviceId === local.deviceId)
  if (!own || own.resetAt !== resetAt || !sameDays(own.days, local.days)) await remote.put({ ...local, resetAt })
  const others = online.filter((s) => s !== own).flatMap((s) => Object.entries(s.days))
  return { days: daysOf(others.map(([date, loggedAt]) => ({ date, loggedAt }))), resetAt }
}

/** Die Datenbank sortiert die Schlüssel um, deshalb kein Vergleich als Text. */
function sameDays(a: Days, b: Days) {
  const dates = Object.keys(a)
  return dates.length === Object.keys(b).length && dates.every((date) => a[date] === b[date])
}
