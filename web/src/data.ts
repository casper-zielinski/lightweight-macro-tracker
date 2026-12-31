import { useLiveQuery } from 'dexie-react-hooks'
import { db } from './db'
import { byName, contentKey, foodNames, type Food, type Item, type LogItem, type Meal, type Section } from './domain'

export interface Library {
  /** Alle Foods, auch ausgeblendete: Vergangene Tage brauchen sie noch. */
  foods: Map<string, Food>
  visibleFoods: Food[]
  meals: Meal[]
}

export function useLibrary(): Library | undefined {
  return useLiveQuery(async () => {
    const [foods, meals] = await Promise.all([db.foods.toArray(), db.meals.toArray()])
    return {
      foods: new Map(foods.map((f) => [f.id, f])),
      visibleFoods: foods.filter((f) => !f.isHidden).sort(byName),
      meals: meals.sort(byName),
    }
  })
}

export const useRange = (from: string, to: string): { logs: LogItem[]; sections: Section[] } | undefined =>
  useLiveQuery(() => db.range(from, to), [from, to])

/** Alle Sections eines Tages. Leer, solange noch geladen wird. */
export const useSections = (date: string): Section[] => useLiveQuery(() => db.sections.where({ date }).sortBy('position'), [date]) ?? []

export interface Entry { key: string; item: Item }

const RECENTS_WINDOW = 300

/** Zuletzt geloggte Items, danach nie geloggte Foods. Mit Suche zusätzlich passende Vorlagen. */
export function useRecents(library: Library): Entry[] {
  return useLiveQuery(async () => {
    const logs = await db.logs.orderBy('loggedAt').reverse().limit(RECENTS_WINDOW).toArray()
    const entries = new Map<string, Entry>()
    for (const { name, portions } of logs) {
      const item = { name, portions }
      const isSingle = name === null && portions.length === 1
      if (isSingle && library.foods.get(portions[0]!.foodId)?.isHidden) continue
      const key = contentKey(item)
      if (!entries.has(key)) entries.set(key, { key, item })
    }
    for (const food of library.visibleFoods) {
      const item = { name: null, portions: [{ foodId: food.id, grams: food.referenceGrams }] }
      const key = contentKey(item)
      if (!entries.has(key)) entries.set(key, { key, item })
    }
    return [...entries.values()]
  }, [library]) ?? []
}

/** Sucht in Meal- und Food-Namen. */
export function search(entries: Entry[], query: string, foods: Library['foods']): Entry[] {
  const text = query.trim().toLowerCase()
  if (!text) return entries
  return entries.filter(({ item }) => `${item.name ?? ''} ${foodNames(item, foods)}`.toLowerCase().includes(text))
}

export function withMeals(entries: Entry[], meals: Meal[]): Entry[] {
  const known = new Set(entries.map((e) => e.key))
  return [...entries, ...mealEntries(meals).filter((e) => !known.has(e.key))]
}

export const mealEntries = (meals: Meal[]): Entry[] =>
  meals.map((m) => ({ key: contentKey(m), item: { name: m.name, portions: m.portions } }))
