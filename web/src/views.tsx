import { useState } from 'react'
import { AddDialog, saveTemplate } from './AddPanel'
import { ConfirmDialog, Dialog, MacroLine, MacroTotals, Menu, round } from './components'
import { useRange, type Library } from './data'
import { CopyDayDialog, DayList, SectionDialog } from './Day'
import { db } from './db'
import { addDays, foodNames, formatDate, itemMacros, sum, today, weekOf, type Food, type Meal } from './domain'
import { FoodForm } from './FoodForm'
import { BackIcon, NextIcon, PlusIcon, SourceIcon } from './icons'
import { ItemEditor } from './ItemEditor'
import { useToast } from './toast'

export interface ViewProps { date: string; library: Library; onDate: (date: string) => void }

function WeekHeader({ date, onDate }: Omit<ViewProps, 'library'>) {
  const week = weekOf(date)
  const short = (d: string) => formatDate(d, { month: 'short', day: 'numeric' })
  return (
    <div className="row week-head">
      <button type="button" className="icon" aria-label="Previous week" onClick={() => onDate(addDays(date, -7))}><BackIcon /></button>
      <span className="week-label">{short(week[0]!)} – {short(week[6]!)}, {week[6]!.slice(0, 4)}</span>
      <button type="button" className="icon" aria-label="Next week" onClick={() => onDate(addDays(date, 7))}><NextIcon /></button>
      {date !== today() && <button type="button" className="text" onClick={() => onDate(today())}>Today</button>}
    </div>
  )
}

export function LogView({ date, library, onDate }: ViewProps) {
  const week = weekOf(date)
  const data = useRange(week[0]!, week[6]!)
  const [dialog, setDialog] = useState<'section' | 'copy' | null>(null)
  /** Offen mit dieser Section, null ohne Section, undefined zu. */
  const [adding, setAdding] = useState<string | null>()
  if (!data) return null
  const logs = data.logs.filter((l) => l.date === date)
  const sections = data.sections.filter((s) => s.date === date)
  const kcalOn = (day: string) => sum(data.logs.filter((l) => l.date === day).map((l) => itemMacros(l, library.foods))).kcal

  return (
    <div className="log-view">
      <WeekHeader date={date} onDate={onDate} />
      <div className="week">
        {week.map((day) => (
          <button type="button" key={day} aria-current={day === date ? 'date' : undefined} className={day === today() ? 'is-today' : undefined} onClick={() => onDate(day)}>
            <span>{formatDate(day, { weekday: 'short' })} <b>{formatDate(day, { day: 'numeric' })}</b></span>
            <small>{data.logs.some((l) => l.date === day) ? `${round(kcalOn(day))} cal` : 'Empty'}</small>
          </button>
        ))}
      </div>
      <div className="row day-head">
        <h1 className="grow">{formatDate(date, { weekday: 'long', month: 'short', day: 'numeric' })}</h1>
        <MacroTotals macros={sum(logs.map((l) => itemMacros(l, library.foods)))} />
      </div>
      {logs.length === 0 && sections.length === 0 && <p className="empty">Nothing logged yet. Add your first food or meal.</p>}
      <DayList date={date} logs={logs} sections={sections} library={library} onAdd={setAdding} />
      <div className="row">
        <button type="button" className="outline" onClick={() => setDialog('section')}>Add section</button>
        {logs.length > 0 && <button type="button" className="outline" onClick={() => setDialog('copy')}>Copy day</button>}
      </div>
      {logs.length > 0 && (
        <div className="legend">
          <span><SourceIcon source="WEB" size={16} /> Logged in the web app</span>
          <span><SourceIcon source="PHONE" size={16} /> Logged on your phone</span>
        </div>
      )}
      <button type="button" className="fab" onClick={() => setAdding(null)}><PlusIcon /> Add food</button>
      {adding !== undefined && (
        <AddDialog date={date} sections={sections} library={library} initialSection={adding} onClose={() => setAdding(undefined)} />
      )}
      {dialog === 'section' && (
        <SectionDialog title="Add section" action="Add" onSave={(name) => db.addSection(date, name)} onClose={() => setDialog(null)} />
      )}
      {dialog === 'copy' && <CopyDayDialog date={date} onClose={() => setDialog(null)} />}
    </div>
  )
}

export function PlanView({ date, library, onDate, onOpenDay }: ViewProps & { onOpenDay: (date: string) => void }) {
  const week = weekOf(date)
  const data = useRange(week[0]!, week[6]!)
  const [adding, setAdding] = useState<string | null>(null)
  const [copying, setCopying] = useState<string | null>(null)
  const [naming, setNaming] = useState<string | null>(null)
  if (!data) return null
  const on = <T extends { date: string }>(rows: T[], day: string) => rows.filter((r) => r.date === day)

  return (
    <>
      <WeekHeader date={date} onDate={onDate} />
      <div className="plan">
        {week.map((day) => {
          const logs = on(data.logs, day)
          const macros = sum(logs.map((l) => itemMacros(l, library.foods)))
          const name = formatDate(day, { weekday: 'short', day: 'numeric' })
          return (
            <section key={day} className={day === today() ? 'plan-day is-today' : 'plan-day'} aria-label={formatDate(day, { weekday: 'long', month: 'short', day: 'numeric' })}>
              <div className="row">
                <h2 className="grow">{formatDate(day, { weekday: 'short' })} {formatDate(day, { day: 'numeric' })}</h2>
                <Menu
                  label={`${name} options`}
                  actions={[
                    { label: 'Open in log', run: () => onOpenDay(day) },
                    { label: 'Add section', run: () => setNaming(day) },
                    { label: 'Copy day', disabled: logs.length === 0, run: () => setCopying(day) },
                  ]}
                />
              </div>
              <div className="plan-sum">
                <b>{round(macros.kcal)}</b> cal
                <small>P {round(macros.proteinG)} · C {round(macros.carbsG)} · F {round(macros.fatG)}</small>
              </div>
              <DayList compact date={day} logs={logs} sections={on(data.sections, day)} library={library} />
              <button type="button" className="outline" aria-label={`Add to ${name}`} onClick={() => setAdding(day)}><PlusIcon /> Add</button>
            </section>
          )
        })}
      </div>
      <p className="muted">Drag items to another day or section.</p>
      {adding && (
        <AddDialog date={adding} sections={on(data.sections, adding)} library={library} onClose={() => setAdding(null)} />
      )}
      {copying && <CopyDayDialog date={copying} onClose={() => setCopying(null)} />}
      {naming && <SectionDialog title="Add section" action="Add" onSave={(name) => db.addSection(naming, name)} onClose={() => setNaming(null)} />}
    </>
  )
}

export function LibraryView({ library }: { library: Library }) {
  const [query, setQuery] = useState('')
  const [food, setFood] = useState<Food | 'new' | null>(null)
  const [meal, setMeal] = useState<Meal | 'new' | null>(null)
  const [dirty, setDirty] = useState(false)
  /** Auf schmalen Bildschirmen ist nur eine der beiden Listen zu sehen. */
  const [list, setList] = useState<'meals' | 'foods'>('meals')
  const [deleting, setDeleting] = useState<{ name: string; text: string; run: () => void } | null>(null)
  const toast = useToast()
  const matches = (text: string) => text.toLowerCase().includes(query.trim().toLowerCase())
  const foods = library.visibleFoods.filter((f) => matches(f.name))
  const meals = library.meals.filter((m) => matches(`${m.name} ${foodNames(m, library.foods)}`))
  const closeFood = () => { setFood(null); setDirty(false) }

  return (
    <>
      <div className="row library-head">
        <h1 className="grow">Foods and meals</h1>
        <input type="search" aria-label="Search foods and meals" placeholder="Search" value={query} onChange={(e) => setQuery(e.target.value)} />
      </div>
      <div className="tabs library-tabs">
        <button type="button" aria-pressed={list === 'meals'} onClick={() => setList('meals')}>My Meals ({meals.length})</button>
        <button type="button" aria-pressed={list === 'foods'} onClick={() => setList('foods')}>Foods ({foods.length})</button>
      </div>
      <div className={`library show-${list}`}>
        <section className="box meals" aria-label="My Meals">
          <div className="row"><h2 className="grow">My Meals</h2><button type="button" className="outline" onClick={() => setMeal('new')}>New meal</button></div>
          <div className="box-list">
            {meals.map((m) => (
              <button type="button" className="log" key={m.id} onClick={() => setMeal(m)}>
                <span className="grow"><span className="name">{m.name}</span><MacroLine macros={itemMacros(m, library.foods)} /></span>
              </button>
            ))}
            {meals.length === 0 && <p className="empty">{query ? 'No matching meals' : 'No saved meals yet'}</p>}
          </div>
        </section>
        <section className="box foods" aria-label="Foods">
          <div className="row"><h2 className="grow">Foods</h2><button type="button" className="outline" onClick={() => setFood('new')}>New food</button></div>
          <div className="box-list">
            {foods.map((f) => (
              <button type="button" className="log" key={f.id} onClick={() => setFood(f)}>
                <span className="grow"><span className="name">{f.name}</span><MacroLine macros={f} prefix={`${f.referenceGrams} g`} /></span>
              </button>
            ))}
            {foods.length === 0 && <p className="empty">No matching foods</p>}
          </div>
        </section>
      </div>
      {food && (
        <Dialog title={food === 'new' ? 'New food' : 'Edit food'} dirty={dirty} onClose={closeFood}>
          {food !== 'new' && <p className="muted">Changes also apply to past days with this food.</p>}
          <FoodForm
            food={food === 'new' ? undefined : food}
            onDirty={() => setDirty(true)}
            actions={[{ label: 'Save', run: async (f) => { await db.saveFood(f); closeFood() } }]}
          />
          {food !== 'new' && (
            <button
              type="button"
              className="text danger"
              onClick={() => { closeFood(); setDeleting({ name: food.name, text: 'It disappears from your foods. Days and meals that use it stay unchanged.', run: () => db.deleteFood(food.id) }) }}
            >
              Delete food
            </button>
          )}
        </Dialog>
      )}
      {meal && (
        <ItemEditor
          title={meal === 'new' ? 'New meal' : 'Edit meal'}
          item={meal === 'new' ? { name: null, portions: [] } : { name: meal.name, portions: meal.portions }}
          library={library}
          onClose={() => setMeal(null)}
          extra={meal !== 'new' && (
            <button
              type="button"
              className="text danger"
              onClick={() => { setMeal(null); setDeleting({ name: meal.name, text: 'It is removed from My Meals. Days where you logged it stay unchanged.', run: () => db.meals.delete(meal.id) }) }}
            >
              Delete meal
            </button>
          )}
          actions={[{ label: 'Save', needsName: true, run: async (item) => { await saveTemplate(item, meal === 'new' ? undefined : meal.id); toast('Saved to My Meals'); setMeal(null) } }]}
        />
      )}
      {deleting && <ConfirmDialog title={`Delete ${deleting.name}?`} text={deleting.text} action="Delete" onConfirm={deleting.run} onClose={() => setDeleting(null)} />}
    </>
  )
}
