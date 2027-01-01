import { useState } from 'react'
import { Dialog, MacroLine } from './components'
import { mealEntries, search, useRecents, withMeals, type Library } from './data'
import { db } from './db'
import { formatDate, itemMacros, itemTitle, type Food, type Item, type Section } from './domain'
import { FoodForm } from './FoodForm'
import { PlusIcon } from './icons'
import { ItemEditor } from './ItemEditor'
import { useToast } from './toast'

const TABS = ['Recent', 'My Meals', 'Create'] as const

// Am Handy würde sonst sofort die Tastatur aufgehen.
const hasKeyboard = matchMedia('(pointer: fine)').matches

/** Loggt auf [date]. Plus loggt sofort, der Name öffnet das Item vorher zum Anpassen. Bleibt offen, um mehrere zu loggen. */
export function AddDialog({ date, sections, library, initialSection = null, onClose }: {
  date: string; sections: Section[]; library: Library; initialSection?: string | null; onClose: () => void
}) {
  const [sectionId, setSectionId] = useState(initialSection)
  const [tab, setTab] = useState<(typeof TABS)[number]>('Recent')
  const [query, setQuery] = useState('')
  const [draft, setDraft] = useState<Item | null>(null)
  const [formKey, setFormKey] = useState(0)
  const toast = useToast()
  const recents = useRecents(library)
  const section = sections.some((s) => s.id === sectionId) ? sectionId : null

  const entries = search(
    tab === 'My Meals' ? mealEntries(library.meals) : query.trim() ? withMeals(recents, library.meals) : recents,
    query, library.foods,
  )
  const log = async (item: Item, foods = library.foods) => {
    await db.log(date, item, section)
    toast(`${itemTitle(item, foods)} logged`)
  }
  const create = (asMeal: boolean) => async (food: Food) => {
    await db.saveFood(food)
    const portions = [{ foodId: food.id, grams: food.referenceGrams }]
    if (asMeal) await db.meals.add({ id: crypto.randomUUID(), name: food.name, portions })
    await log({ name: asMeal ? food.name : null, portions }, new Map([[food.id, food]]))
    setFormKey((k) => k + 1)
    setQuery('')
  }

  return (
    <Dialog
      className="add-dialog"
      title={`Add to ${formatDate(date, { month: 'short', day: 'numeric' })}`}
      action={<button type="button" className="text" onClick={() => setDraft({ name: null, portions: [] })}>New meal</button>}
      onClose={onClose}
    >
      {sections.length > 0 && (
        <label className="field">
          Section
          <select value={section ?? ''} onChange={(e) => setSectionId(e.target.value || null)}>
            <option value="">No section</option>
            {sections.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </select>
        </label>
      )}
      <div className="tabs">
        {TABS.map((t) => <button type="button" key={t} aria-pressed={t === tab} onClick={() => setTab(t)}>{t}</button>)}
      </div>
      {tab === 'Create' ? (
        <FoodForm key={formKey} name={query} actions={[{ label: 'Create Food', run: create(false) }, { label: 'Create Meal', run: create(true) }]} />
      ) : (
        <>
          <label className="field">
            Search foods and meals
            <input type="search" data-autofocus={hasKeyboard || undefined} value={query} onChange={(e) => setQuery(e.target.value)} />
          </label>
          <ul className="results" tabIndex={-1}>
            {entries.slice(0, 60).map(({ key, item }) => {
              const title = itemTitle(item, library.foods)
              return (
                <li key={key} className="row">
                  <button type="button" className="result grow" onClick={() => setDraft(item)}>
                    <span className="grow"><span className="name">{title}</span><MacroLine macros={itemMacros(item, library.foods)} prefix={amount(item)} /></span>
                  </button>
                  <button type="button" className="icon add" aria-label={`Log ${title}`} onClick={() => log(item)}><PlusIcon /></button>
                </li>
              )
            })}
          </ul>
          {entries.length === 0 && (
            <p className="muted">
              {query.trim() ? 'No matches.' : 'No saved meals yet.'}{' '}
              {query.trim() && <button type="button" className="text" onClick={() => setTab('Create')}>Create “{query.trim()}”</button>}
            </p>
          )}
        </>
      )}
      {draft && (
        <ItemEditor
          title={draft.portions.length ? 'Adjust and log' : 'New meal'}
          item={draft}
          library={library}
          onClose={() => setDraft(null)}
          actions={[
            { label: 'Log', run: async (item) => { await log(item); setDraft(null) } },
            { label: 'Save to My Meals', needsName: true, run: (item) => saveTemplate(item).then(() => { toast('Saved to My Meals'); setDraft(null) }) },
          ]}
        />
      )}
    </Dialog>
  )
}

export const saveTemplate = (item: Item, id: string = crypto.randomUUID()) => db.meals.put({ id, name: item.name!, portions: item.portions })

const amount = ({ portions }: Item) => (portions.length === 1 ? `${Math.round(portions[0]!.grams * 100) / 100} g` : `${portions.length} foods`)
