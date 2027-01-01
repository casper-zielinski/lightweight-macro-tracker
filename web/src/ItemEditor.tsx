import { useState, type ReactNode } from 'react'
import { Dialog, MacroLine, MacroTotals, Stepper } from './components'
import { search, useRecents, withMeals, type Library } from './data'
import { db } from './db'
import {
  itemMacros, itemTitle, nextGrams, nextServings, portionMacros, previousGrams, previousServings, scale, type Item, type Portion,
} from './domain'
import { FoodForm } from './FoodForm'
import { CloseIcon, PlusIcon } from './icons'

export interface EditorAction {
  label: string
  run: (item: Item) => void
  /** Für Vorlagen: Ohne Namen geht es nicht. */
  needsName?: boolean
}

/** Bearbeitet eine Kopie von [item]. Erst eine Aktion speichert. */
export function ItemEditor({ title, item, library, actions, extra, dirty = false, onClose }: {
  title: string
  item: Item
  library: Library
  /** Die erste ist die wichtigste. */
  actions: EditorAction[]
  extra?: ReactNode
  /** Ob in [extra] etwas geändert wurde. */
  dirty?: boolean
  onClose: () => void
}) {
  const [name, setName] = useState(item.name ?? '')
  const [rows, setRows] = useState(() => item.portions.map((p, key) => ({ ...p, key })))
  const [servings, setServings] = useState(1)
  const [adding, setAdding] = useState(item.portions.length === 0)
  const [error, setError] = useState('')

  const edited: Item = { name: name.trim() || null, portions: rows.map(({ foodId, grams }) => ({ foodId, grams })) }
  const changed = JSON.stringify(edited) !== JSON.stringify({ name: item.name, portions: item.portions })

  const setPortions = (update: (portions: typeof rows) => typeof rows) => { setError(''); setRows(update) }
  const add = (portions: Portion[]) => {
    setPortions((old) => {
      const next = Math.max(-1, ...old.map((r) => r.key)) + 1
      return [...old, ...portions.map((p, i) => ({ ...p, key: next + i }))]
    })
    setAdding(false)
  }
  const run = (action: EditorAction) => {
    if (rows.length === 0) return setError('Add at least one food.')
    if (action.needsName && !edited.name) return setError('Enter a name to save this meal.')
    action.run(edited)
  }

  return (
    <Dialog title={title} onClose={onClose} dirty={changed || dirty}>
      <label className="field">
        {actions[0]!.needsName ? 'Meal name' : 'Meal name (optional)'}
        <input value={name} onChange={(e) => { setName(e.target.value); setError('') }} />
      </label>
      {rows.length > 0 && (
        <div className="row servings">
          <span className="grow">Servings</span>
          <Stepper
            label="servings"
            value={servings}
            previous={previousServings}
            next={nextServings}
            onChange={(value) => {
              const scaled = scale(rows, value / servings)
              setPortions((old) => old.map((r, i) => ({ ...r, grams: scaled[i]!.grams })))
              setServings(value)
            }}
          />
        </div>
      )}
      <MacroTotals macros={itemMacros(edited, library.foods)} />
      <ul className="portions">
        {rows.map((row) => {
          const food = library.foods.get(row.foodId)?.name ?? 'Unknown food'
          return (
            <li key={row.key} className="row">
              <div className="grow">
                <div className="name">{food}</div>
                <MacroLine macros={portionMacros(row, library.foods)} />
              </div>
              <Stepper
                label={`grams of ${food}`}
                unit="g"
                value={row.grams}
                previous={previousGrams}
                next={nextGrams}
                onChange={(grams) => setPortions((old) => old.map((r) => (r.key === row.key ? { ...r, grams } : r)))}
              />
              <button type="button" className="icon" aria-label={`Remove ${food}`} onClick={() => setPortions((old) => old.filter((r) => r.key !== row.key))}>
                <CloseIcon />
              </button>
            </li>
          )
        })}
      </ul>
      {adding ? (
        <FoodPicker library={library} onPick={add} onCancel={rows.length > 0 ? () => setAdding(false) : undefined} />
      ) : (
        <button type="button" className="outline" onClick={() => setAdding(true)}>Add food</button>
      )}
      {extra}
      <p className="error" role="alert">{error}</p>
      <footer>
        {actions.slice(1).map((a) => <button type="button" key={a.label} className="outline" onClick={() => run(a)}>{a.label}</button>)}
        <button type="button" className="primary" onClick={() => run(actions[0]!)}>{actions[0]!.label}</button>
      </footer>
    </Dialog>
  )
}

function FoodPicker({ library, onPick, onCancel }: { library: Library; onPick: (portions: Portion[]) => void; onCancel?: () => void }) {
  const [query, setQuery] = useState('')
  const [creating, setCreating] = useState(false)
  const recents = useRecents(library)
  const results = search(withMeals(recents, library.meals), query, library.foods).slice(0, 30)

  if (creating) {
    return (
      <section className="picker" aria-label="Create food">
        <FoodForm
          name={query}
          actions={[{ label: 'Create and add', run: async (food) => { await db.saveFood(food); onPick([{ foodId: food.id, grams: food.referenceGrams }]) } }]}
        />
        <button type="button" className="text" onClick={() => setCreating(false)}>Back to search</button>
      </section>
    )
  }
  return (
    <section className="picker" aria-label="Add food">
      <label className="field">
        Search foods and meals
        <input type="search" autoFocus data-autofocus value={query} onChange={(e) => setQuery(e.target.value)} />
      </label>
      <ul className="results">
        {results.map(({ key, item }) => (
          <li key={key}>
            <button type="button" className="result" onClick={() => onPick(item.portions)}>
              <span className="grow"><span className="name">{itemTitle(item, library.foods)}</span><MacroLine macros={itemMacros(item, library.foods)} /></span>
              <PlusIcon />
            </button>
          </li>
        ))}
      </ul>
      <div className="row">
        <button type="button" className="text" onClick={() => setCreating(true)}>{query.trim() ? `Create “${query.trim()}”` : 'Create a new food'}</button>
        {onCancel && <button type="button" className="text" onClick={onCancel}>Cancel</button>}
      </div>
    </section>
  )
}
