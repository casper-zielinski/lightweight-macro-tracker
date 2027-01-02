/** Gleiche Regeln wie `domain/` in der Android-App: Macros werden berechnet, gerundet wird nur in der UI. */

export interface Macros {
  kcal: number
  proteinG: number
  carbsG: number
  fatG: number
}

export interface Food extends Macros {
  id: string
  name: string
  /** Die Macros gelten für so viele Gramm. */
  referenceGrams: number
  /** Gelöscht, wird aber noch von Logs oder Meals verwendet. */
  isHidden: boolean
}

export interface Portion {
  foodId: string
  grams: number
}

/** Eine einzelne Portion ohne Namen ist ein Food, alles andere ein Meal. */
export interface Item {
  name: string | null
  portions: Portion[]
}

/** Vorlage in My Meals. */
export interface Meal extends Item {
  id: string
  name: string
}

export type Source = 'PHONE' | 'WEB'

export interface LogItem extends Item {
  id: string
  /** YYYY-MM-DD */
  date: string
  loggedAt: number
  /** Ohne Section steht der Eintrag über allen Sections. */
  sectionId: string | null
  position: number
  /** Wo der Eintrag entstanden ist. */
  source: Source
}

export interface Section {
  id: string
  date: string
  name: string
  position: number
}

/** Ein Eintrag, wie er online liegt: vollständige Kopie mit den Werten der Foods und dem Namen der Section. */
export interface SharedLog {
  id: string
  date: string
  loggedAt: number
  source: Source
  section: string | null
  name: string | null
  portions: { grams: number; food: Omit<Food, 'isHidden'> }[]
}

export type Foods = ReadonlyMap<string, Food>

export const ZERO: Macros = { kcal: 0, proteinG: 0, carbsG: 0, fatG: 0 }

export function sum(all: Macros[]): Macros {
  return all.reduce(
    (a, b) => ({
      kcal: a.kcal + b.kcal,
      proteinG: a.proteinG + b.proteinG,
      carbsG: a.carbsG + b.carbsG,
      fatG: a.fatG + b.fatG,
    }),
    ZERO,
  )
}

export function portionMacros({ foodId, grams }: Portion, foods: Foods): Macros {
  const food = foods.get(foodId)
  if (!food) return ZERO
  const factor = grams / food.referenceGrams
  return {
    kcal: food.kcal * factor,
    proteinG: food.proteinG * factor,
    carbsG: food.carbsG * factor,
    fatG: food.fatG * factor,
  }
}

export const itemMacros = (item: Item, foods: Foods) => sum(item.portions.map((p) => portionMacros(p, foods)))

export const foodNames = (item: Item, foods: Foods) =>
  item.portions.map((p) => foods.get(p.foodId)?.name ?? 'Unknown food').join(', ')

export const itemTitle = (item: Item, foods: Foods) => item.name ?? foodNames(item, foods)

/** Gramm bei einem einzelnen Food, sonst wie viele es sind. */
export const amount = ({ portions }: Pick<Item, 'portions'>) =>
  portions.length === 1 ? `${Math.round(portions[0]!.grams * 100) / 100} g` : `${portions.length} foods`

/** Gleiche Foods und gleicher Name gelten als dasselbe Item, auch bei anderen Mengen. */
export const contentKey = (item: Item) => `${item.name ?? ''}:${item.portions.map((p) => p.foodId).sort().join()}`

const collator = new Intl.Collator(undefined, { sensitivity: 'base' })
export const byName = (a: { name: string }, b: { name: string }) => collator.compare(a.name, b.name)

// Mengen: dieselben Schritte wie in der App.

const SMALL_STEPS = [0.1, 0.25, 0.5, 1]

export const nextServings = (servings: number) => SMALL_STEPS.find((s) => s > servings) ?? servings + 1

export function previousServings(servings: number): number {
  if (servings >= 2) return servings - 1
  if (servings > 1) return 1
  return SMALL_STEPS.findLast((s) => s < servings) ?? servings
}

export const GRAM_STEP = 25
export const nextGrams = (grams: number) => grams + GRAM_STEP
export const previousGrams = (grams: number) => (grams > GRAM_STEP ? grams - GRAM_STEP : grams)

/** Gerundet, damit 1 → 0,1 → 1 wieder genau die alten Gramm ergibt. */
export const scale = (portions: Portion[], factor: number): Portion[] =>
  portions.map((p) => ({ ...p, grams: Math.round(p.grams * factor * 1e6) / 1e6 }))

/** Nimmt Punkt und Komma. Leer, negativ oder kein Wert ergibt null. */
export function parseNumber(text: string): number | null {
  const cleaned = text.trim().replace(',', '.')
  return /^\d*\.?\d+$|^\d+\.$/.test(cleaned) ? Number(cleaned) : null
}

// Daten sind Strings (YYYY-MM-DD). Gerechnet wird in UTC, damit die Sommerzeit nichts verschiebt.

const DAY_MILLIS = 86_400_000

export const toEpochDay = (date: string) => Date.parse(date) / DAY_MILLIS
export const fromEpochDay = (day: number) => new Date(day * DAY_MILLIS).toISOString().slice(0, 10)
export const addDays = (date: string, days: number) => fromEpochDay(toEpochDay(date) + days)

/** Das heutige Datum in der Zeitzone des Browsers. */
export function today(now = new Date()): string {
  return fromEpochDay(Date.UTC(now.getFullYear(), now.getMonth(), now.getDate()) / DAY_MILLIS)
}

/** Montag bis Sonntag. */
export function weekOf(date: string): string[] {
  const monday = addDays(date, -((new Date(date).getUTCDay() + 6) % 7))
  return Array.from({ length: 7 }, (_, i) => addDays(monday, i))
}

export const isDate = (text: string) =>
  /^\d{4}-\d{2}-\d{2}$/.test(text) && !Number.isNaN(Date.parse(text)) && fromEpochDay(toEpochDay(text)) === text

export const formatDate = (date: string, options: Intl.DateTimeFormatOptions) =>
  new Intl.DateTimeFormat('en-US', { ...options, timeZone: 'UTC' }).format(new Date(date))
