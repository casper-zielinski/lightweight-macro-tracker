import type { Food, Meal } from './domain'

/** Dieselben Startdaten wie in der App (`data/seed/StarterData.kt`). Werte je 100 g: kcal, Protein, Carbs, Fett. */
const FOODS: [string, number, number, number, number][] = [
  ['Oats (raw weighed)', 372, 13.5, 58.7, 7],
  ['White rice (raw weighed)', 360, 6.8, 79, 0.7],
  ['Chicken breast (raw weighed)', 120, 22.5, 0, 2.6],
  ['Salmon (raw weighed)', 208, 20.4, 0, 13.4],
  ['Egg (raw weighed)', 143, 12.6, 0.7, 9.5],
  ['Sweet potato (raw weighed)', 86, 1.6, 17.1, 0.1],
  ['Mixed vegetables (raw weighed)', 50, 2.5, 6.5, 0.5],
  ['Tomato', 18, 0.9, 2.7, 0.2],
  ['Milk 1.6%', 47, 3.4, 4.9, 1.6],
  ['Milk 2%', 51, 3.4, 4.8, 2],
  ['Skyr, plain', 63, 11, 4, 0.2],
  ['Whey protein powder', 380, 76, 8, 5],
  ['Cacao powder', 355, 20, 12, 21],
  ['Honey', 304, 0.3, 82, 0],
  ['Berry mix, frozen', 50, 1, 8.5, 0.4],
  ['Rump steak (raw weighed)', 135, 21.5, 0, 5],
  ['Ribeye steak (raw weighed)', 240, 19, 0, 18],
  ['Pork fillet (raw weighed)', 120, 21, 0, 3.5],
  ['Potatoes (raw weighed)', 77, 2, 15.7, 0.1],
  ['Onion (raw weighed)', 40, 1.1, 7.6, 0.1],
  ['Spinach (raw weighed)', 23, 2.9, 1.4, 0.4],
  ['Mushrooms (raw weighed)', 22, 3.1, 1, 0.3],
  ['Red bell pepper', 31, 1, 4.2, 0.3],
  ['Banana, peeled', 89, 1.1, 20.2, 0.3],
  ['Raspberries, frozen', 52, 1.2, 5.4, 0.7],
  ['Milk 0.9%', 41, 3.4, 4.9, 0.9],
  ['Low-fat quark (Magertopfen)', 67, 12, 4, 0.2],
  ['Chia seeds', 486, 17, 8, 31],
  ['Flax seeds', 534, 18, 2, 42],
  ['Peanut butter', 610, 26, 12, 50],
  ['Dark chocolate 70%', 570, 9, 34, 42],
  ['Rice cakes', 387, 8, 81, 2.8],
  ['Olive oil', 884, 0, 0, 100],
  ['Beetroot juice', 42, 1, 9, 0],
]

const MEALS: [string, [string, number][]][] = [
  ['Oats bowl', [['Oats (raw weighed)', 50], ['Milk 1.6%', 250], ['Whey protein powder', 20], ['Cacao powder', 10], ['Honey', 10], ['Berry mix, frozen', 100]]],
  ['Oats with 2% milk', [['Oats (raw weighed)', 60], ['Milk 2%', 250], ['Honey', 10], ['Berry mix, frozen', 125]]],
  ['Skyr berry bowl', [['Skyr, plain', 200], ['Berry mix, frozen', 100], ['Cacao powder', 15]]],
  ['Chicken, rice and veggies', [['Chicken breast (raw weighed)', 225], ['White rice (raw weighed)', 75], ['Mixed vegetables (raw weighed)', 200]]],
  ['Chicken, eggs and rice', [['Chicken breast (raw weighed)', 225], ['Egg (raw weighed)', 165], ['White rice (raw weighed)', 75], ['Mixed vegetables (raw weighed)', 200]]],
  ['Salmon and sweet potato', [['Salmon (raw weighed)', 300], ['Sweet potato (raw weighed)', 150], ['Tomato', 150]]],
]

export function starterData(): { foods: Food[]; meals: Meal[] } {
  const foods = FOODS.map(([name, kcal, proteinG, carbsG, fatG]) => ({
    id: crypto.randomUUID(), name, referenceGrams: 100, kcal, proteinG, carbsG, fatG, isHidden: false,
  }))
  const idOf = new Map(foods.map((f) => [f.name, f.id]))
  const meals = MEALS.map(([name, parts]) => ({
    id: crypto.randomUUID(),
    name,
    portions: parts.map(([food, grams]) => ({ foodId: idOf.get(food)!, grams })),
  }))
  return { foods, meals }
}
