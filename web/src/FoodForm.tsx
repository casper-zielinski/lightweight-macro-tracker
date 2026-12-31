import { useState, type FormEvent } from 'react'
import { parseNumber, type Food } from './domain'

const FIELDS = [
  ['referenceGrams', 'Reference amount (g)'],
  ['kcal', 'Calories'],
  ['proteinG', 'Protein (g)'],
  ['carbsG', 'Carbs (g)'],
  ['fatG', 'Fat (g)'],
] as const

type Key = (typeof FIELDS)[number][0]

export interface FormAction { label: string; run: (food: Food) => void }

/** Legt ein Food an oder ändert [food]. Die erste Aktion läuft auch bei Enter. */
export function FoodForm({ food, name = '', actions, onDirty }: { food?: Food; name?: string; actions: FormAction[]; onDirty?: () => void }) {
  const [values, setValues] = useState<Record<Key | 'name', string>>({
    name: food?.name ?? name,
    referenceGrams: String(food?.referenceGrams ?? 100),
    kcal: food ? String(food.kcal) : '',
    proteinG: food ? String(food.proteinG) : '',
    carbsG: food ? String(food.carbsG) : '',
    fatG: food ? String(food.fatG) : '',
  })
  const [error, setError] = useState('')

  const submit = (action: FormAction) => {
    const numbers = Object.fromEntries(FIELDS.map(([key]) => [key, parseNumber(values[key])])) as Record<Key, number | null>
    const invalid = FIELDS.find(([key]) => numbers[key] === null || (key === 'referenceGrams' && numbers[key] === 0))
    if (!values.name.trim()) return setError('Enter a name.')
    if (invalid) return setError(`Enter a number for ${invalid[1]}.`)
    action.run({
      id: food?.id ?? crypto.randomUUID(), isHidden: food?.isHidden ?? false, name: values.name.trim(), ...(numbers as Record<Key, number>),
    })
  }
  const field = (key: Key | 'name', label: string) => (
    <label key={key} className={key === 'name' ? 'wide' : undefined}>
      {label}
      <input
        value={values[key]}
        inputMode={key === 'name' ? 'text' : 'decimal'}
        onChange={(e) => { setValues({ ...values, [key]: e.target.value }); setError(''); onDirty?.() }}
      />
    </label>
  )
  return (
    <form className="food-form" onSubmit={(e: FormEvent) => { e.preventDefault(); submit(actions[0]!) }}>
      {field('name', 'Name')}
      {FIELDS.map(([key, label]) => field(key, label))}
      <p className="error" role="alert">{error}</p>
      <footer>
        {actions.slice(1).map((a) => <button key={a.label} type="button" className="outline" onClick={() => submit(a)}>{a.label}</button>)}
        <button type="submit" className="primary">{actions[0]!.label}</button>
      </footer>
    </form>
  )
}
