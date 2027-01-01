import { addDays, today } from '../domain'

/** Wachstumsstufen des Dinos und ab welcher Streak er sie erreicht. Wie `domain/Streak.kt` in der App. */
export const STAGES = [
  ['Hatchling', 0],
  ['Nestling', 3],
  ['Sprinter', 14],
  ['Hunter', 30],
  ['Brawler', 60],
  ['Alpha', 90],
  ['Thunder', 130],
  ['Titan', 180],
  ['Inferno', 240],
  ['Eclipse', 300],
  ['KingRex', 366],
] as const

export type DinoStage = (typeof STAGES)[number][0]

/** Position in [STAGES]. */
export const stageIndex = (days: number) => STAGES.findLastIndex(([, fromDay]) => days >= fromDay)

export interface Streak { days: number; isTodayLogged: boolean }

/**
 * Tage in Folge mit mindestens einem Eintrag. Solange heute noch nichts geloggt ist, zählt die Folge bis gestern.
 * Nachgetragene Tage zählen, vorausgeplante erst, wenn sie da sind. Nach einem Reset zählt nur, was danach
 * für diesen oder spätere Tage geloggt wurde.
 */
export function streakOf(logs: { date: string; loggedAt: number }[], resetAt: number | null, now = new Date()): Streak {
  const resetDay = resetAt === null ? '' : today(new Date(resetAt))
  const dates = new Set(logs.filter((l) => resetAt === null || (l.date >= resetDay && l.loggedAt > resetAt)).map((l) => l.date))
  const current = today(now)
  const isTodayLogged = dates.has(current)
  let days = 0
  for (let day = isTodayLogged ? current : addDays(current, -1); dates.has(day); day = addDays(day, -1)) days++
  return { days, isTodayLogged }
}
