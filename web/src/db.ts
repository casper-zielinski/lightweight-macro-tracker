import Dexie, { type EntityTable, type Table } from 'dexie'
import type { Food, Item, LogItem, Meal, Section, SharedLog } from './domain'
import { starterData } from './seed'

/** Was dieses Gerät über ein Online-Item weiß. Bleibt auch, wenn das Item hier gelöscht wird, damit es nicht wiederkommt. */
export interface SyncRow {
  userId: string
  id: string
  /** Stand beim letzten Holen oder Hochladen. Null: ausgeblendet, nie geholt. */
  content: SharedLog | null
  /** Online-Stand, mit dem [content] zuletzt verglichen wurde. Fehlt nach dem Hochladen, dann vergleicht der nächste Check. */
  version?: string
  /** Von hier hochgeladen. Nur solche Items lassen sich von hier online löschen. */
  isOwn: boolean
}

/** Alles liegt in der IndexedDB dieses Browsers. Ids sind UUIDs, damit sie später auch online eindeutig sind. */
export class MacroDb extends Dexie {
  foods!: EntityTable<Food, 'id'>
  meals!: EntityTable<Meal, 'id'>
  sections!: EntityTable<Section, 'id'>
  logs!: EntityTable<LogItem, 'id'>
  sync!: Table<SyncRow, [string, string]>

  constructor(name = 'macro-tracker') {
    super(name)
    this.version(1).stores({ foods: 'id', meals: 'id', sections: 'id, date', logs: 'id, date, loggedAt' })
    this.version(2).stores({ sync: '[userId+id], userId' })
    this.on('populate', async () => {
      const { foods, meals } = starterData()
      await this.foods.bulkAdd(foods)
      await this.meals.bulkAdd(meals)
    })
  }

  /** Einträge und Sections eines Zeitraums, beides in Reihenfolge. */
  async range(from: string, to: string) {
    const [logs, sections] = await Promise.all([
      this.logs.where('date').between(from, to, true, true).sortBy('position'),
      this.sections.where('date').between(from, to, true, true).sortBy('position'),
    ])
    return { logs, sections }
  }

  /** Loggt eine Kopie. Gibt es die Section an dem Tag nicht, dann ohne Section. */
  log(date: string, item: Item, sectionId: string | null = null): Promise<string> {
    return this.transaction('rw', this.logs, this.sections, async () => {
      const section = await this.sectionOn(date, sectionId)
      const position = await this.nextPosition(date, section)
      return this.logs.add({
        ...content(item), id: crypto.randomUUID(), date, loggedAt: Date.now(), sectionId: section, position, source: 'WEB',
      })
    })
  }

  async updateLog(id: string, item: Item) {
    await this.logs.update(id, { ...content(item) })
  }

  /** Verschiebt vor [beforeId], sonst ans Ende der Section. Auch auf einen anderen Tag. */
  moveLog(id: string, date: string, sectionId: string | null, beforeId: string | null = null) {
    return this.transaction('rw', this.logs, this.sections, async () => {
      const moved = await this.logs.get(id)
      if (!moved || id === beforeId) return
      const section = await this.sectionOn(date, sectionId)
      const group = (await this.group(date, section)).filter((l) => l.id !== id)
      const index = group.findIndex((l) => l.id === beforeId)
      group.splice(index < 0 ? group.length : index, 0, moved)
      await this.logs.bulkPut(group.map((l, position) => ({ ...l, date, sectionId: section, position })))
    })
  }

  /** Gibt den Eintrag für das Undo zurück. */
  deleteLog(id: string): Promise<LogItem | undefined> {
    return this.transaction('rw', this.logs, async () => {
      const log = await this.logs.get(id)
      await this.logs.delete(id)
      return log
    })
  }

  restoreLog(log: LogItem) {
    return this.transaction('rw', this.logs, this.sections, async () => {
      await this.logs.put({ ...log, sectionId: await this.sectionOn(log.date, log.sectionId) })
    })
  }

  addSection(date: string, name: string): Promise<string> {
    return this.transaction('rw', this.sections, async () => {
      const last = (await this.sections.where({ date }).sortBy('position')).at(-1)
      return this.sections.add({ id: crypto.randomUUID(), date, name, position: (last?.position ?? -1) + 1 })
    })
  }

  async renameSection(id: string, name: string) {
    await this.sections.update(id, { name })
  }

  /** Die Einträge bleiben und stehen danach am Ende der Einträge ohne Section. */
  deleteSection(id: string) {
    return this.transaction('rw', this.logs, this.sections, async () => {
      const section = await this.sections.get(id)
      if (!section) return
      const offset = await this.nextPosition(section.date, null)
      const logs = await this.group(section.date, id)
      await this.logs.bulkPut(logs.map((l, i) => ({ ...l, sectionId: null, position: offset + i })))
      await this.sections.delete(id)
    })
  }

  /** Tauscht den Platz mit der Section darüber (-1) oder darunter (1). */
  moveSection(id: string, step: -1 | 1) {
    return this.transaction('rw', this.sections, async () => {
      const section = await this.sections.get(id)
      if (!section) return
      const all = await this.sections.where({ date: section.date }).sortBy('position')
      const index = all.findIndex((s) => s.id === id)
      const other = all[index + step]
      if (!other) return
      all[index + step] = section
      all[index] = other
      await this.sections.bulkPut(all.map((s, position) => ({ ...s, position })))
    })
  }

  /** Hängt Kopien aller Einträge an den Zieltag an. Sections mit gleichem Namen werden weiterverwendet. */
  copyDay(from: string, to: string): Promise<number> {
    return this.transaction('rw', this.logs, this.sections, async () => {
      const { logs, sections } = await this.range(from, from)
      const targets = new Map<string | null, string | null>([[null, null]])
      for (const section of sections) {
        if (!logs.some((l) => l.sectionId === section.id)) continue
        const existing = (await this.sections.where({ date: to }).toArray()).find(
          (s) => s.name.toLowerCase() === section.name.toLowerCase(),
        )
        targets.set(section.id, existing?.id ?? (await this.addSection(to, section.name)))
      }
      for (const log of logs) await this.log(to, log, targets.get(log.sectionId) ?? null)
      return logs.length
    })
  }

  async saveFood(food: Food): Promise<string> {
    return this.foods.put(food)
  }

  /** Wird das Food noch verwendet, wird es nur ausgeblendet. */
  deleteFood(id: string) {
    return this.transaction('rw', this.foods, this.logs, this.meals, async () => {
      const uses = (item: Item) => item.portions.some((p) => p.foodId === id)
      const used = (await this.meals.filter(uses).count()) + (await this.logs.filter(uses).count()) > 0
      if (used) await this.foods.update(id, { isHidden: true })
      else await this.foods.delete(id)
    })
  }

  private async group(date: string, sectionId: string | null) {
    const logs = await this.logs.where({ date }).sortBy('position')
    return logs.filter((l) => l.sectionId === sectionId)
  }

  async nextPosition(date: string, sectionId: string | null) {
    return ((await this.group(date, sectionId)).at(-1)?.position ?? -1) + 1
  }

  private async sectionOn(date: string, id: string | null) {
    return id !== null && (await this.sections.get(id))?.date === date ? id : null
  }
}

/** Nur der Inhalt, als Kopie: Geloggtes ändert weder Vorlagen noch andere Tage. */
const content = ({ name, portions }: Item): Item => ({
  name: name?.trim() || null,
  portions: portions.map(({ foodId, grams }) => ({ foodId, grams })),
})

export const db = new MacroDb()
