# Handoff: Claude Code → Antigravity

Stand: #1 bis #3 sind auf `main`. Ab hier kann die UI starten.

## Build

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug   # alles, parallel in einem Lauf
./gradlew installDebug                                # aufs Gerät oder in den Emulator
```

- JDK 21, compileSdk 37, minSdk 26. `local.properties` mit `sdk.dir` anlegen, wird nicht committet.
- Ein Gradle-Lauf statt mehrerer gleichzeitig. Der Rechner hat 16 GB RAM: Emulator und Build möglichst nicht parallel.
- Alle geplanten Dependencies sind eingebunden (Navigation 3, Glance, Serialization, Compose UI Test). Fehlt etwas, bitte im Issue melden.
- Compose BOM bleibt auf 2026.09.00. Neuere brauchen compileSdk 37.1.

## Interfaces (`domain/`)

| Datei | Inhalt |
|---|---|
| `Macros.kt`, `Models.kt` | `Macros`, `Food`, `Item` (`Portion`, `Meal`), `LogItem`, `DayLog`, `Item.portions` |
| `Repositories.kt` | `FoodRepository`, `MealRepository`, `LogRepository` |

- `NEW_ID` (0) heißt "noch nicht gespeichert". `saveFood` und `saveTemplate` legen an oder überschreiben und geben die Id zurück.
- `Food` wirft bei `referenceGrams <= 0`. Eingaben vorher prüfen.
- Home: `logs.observeDay(date)` liefert Einträge und `totalMacros`.
- Undo: `LogItem` merken, `logs.deleteLog(id)`, bei Undo `logs.restoreLog(logItem)`.
- Nichts runden außer in der Anzeige.

## Zugriff auf Repositories

Manuelle DI, siehe `AppContainer.kt`:

```kotlin
val container = context.appContainer   // foods, meals, logs
```

ViewModels bekommen Repositories im Konstruktor, Composables nur State und Callbacks.

```kotlin
class HomeViewModel(private val logs: LogRepository) : ViewModel() {
    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer { HomeViewModel(container.logs) }
        }
    }
}
```

## Fake-Repository (`data/fake/`)

- Previews: `SampleData.foods`, `SampleData.templates`, `SampleData.logs()` direkt als State verwenden.
- UI-Entwicklung und Tests: `SampleData.repository()` ist gefüllt, `FakeRepository()` ist leer. Beide implementieren alle drei Interfaces.
- Der Fake besteht dieselben Tests wie Room (`RepositoryContractTest`).

## ViewModels

| Screen | ViewModel | Wer |
|---|---|---|
| Home, Create Food | noch offen, gehört zu #8 und #5 | Antigravity |
| Add Food, My Meals, Auswahl für Swap | `ui/addfood/AddFoodViewModel.kt` (#6) | Claude Code |
| Meal-Detail | `ui/mealdetail/MealDetailViewModel.kt` (#10) | Claude Code |

Geplante API, damit die Screens vorbereitet werden können:

```kotlin
// #6
AddFoodViewModel.factory(container, date)
state: StateFlow<AddFoodUiState>      // query, entries, myMeals, yourMeal(name, portions, macros)
logged: Flow<Unit>                    // nach grünem Plus oder Quick Save
setQuery(text); log(item); addToMeal(item)
setGrams(portionId, grams); removeFromMeal(portionId); setMealName(name); quickSave()

// #10
MealDetailViewModel.factory(container, MealDetailTarget.Log(id))   // oder .Template(id)
state: StateFlow<MealDetailUiState>   // name, portions, macros, hasChanges, canSave
closed: Flow<Unit>                    // gespeichert oder Eintrag existiert nicht mehr
rename(name); setGrams(portionId, grams); setServings(portionId, servings)
swap(portionId, item); add(item); remove(portionId); save()
```

- `AddFoodEntry.item` hat schon die Default-Menge. Andere Menge: `portion.copy(grams = x)` an `log` oder `addToMeal` geben.
- Swap und "Food hinzufügen" nutzen die Liste aus `AddFoodViewModel` und geben das gewählte `Item` an das `MealDetailViewModel` zurück.
- Navigation 3: `rememberViewModelStoreNavEntryDecorator()` und `rememberSaveableStateHolderNavEntryDecorator()` setzen, sonst geht der Entwurf beim Öffnen der Auswahl verloren.
