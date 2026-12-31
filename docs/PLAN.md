# Lightweight Macro Tracker – Definition & Vorgehen

Status: Entwurf, noch nicht freigegeben. Grundlage: [REQUIREMENTS.md](./REQUIREMENTS.md)

## 1. Definition

Android-App, mit der ich (vordefinierte) Meals schnell logge und pro Tag kcal, Protein, Carbs und Fett sehe.
Offline, kein Account, keine Werbung, keine Ziele. Einzige Gamification ist die Streak (Wunsch von Casper, 31.12.2026).
Prioritäten: schnelles Eintragen (< 5 s, ca. 3 Taps) und genaue Werte (alles wird gewogen).

## 2. Scope V1

**Drin:** Foods anlegen, Meals bauen und benennen, Recents, Tagesübersicht mit Wochenleiste (auch Vorausplanen), Sections pro Tag, Streak, Meal bearbeiten (Menge, Food editieren, Swap, hinzufügen), Homescreen-Widget.

Beim ersten Start legt die App einmalig häufig gegessene Foods und My Meals an (`data/seed/`, Werte sind Richtwerte und änderbar).

**Später:** Online-Suche, Barcode, Ballaststoffe/Zucker/Salz, KI (Foto/Text), Erinnerungen, Health Connect, Export/Backup.

**Nie:** Statistiken, Tagesziele, Gewicht, Wasser, Social.

## 3. Tech

| Bereich | Wahl |
|---|---|
| UI | Kotlin, Jetpack Compose, Material 3, dunkles Theme |
| Architektur | MVVM, ein Modul, Packages nach Feature, Repository |
| Daten | Room (SQLite), Coroutines/Flow |
| DI | manuell |
| Widget | Jetpack Glance |
| Backup | JSON-Export/-Import über den System-Dateidialog |
| SDK | minSdk 26 (Testgerät: Galaxy A22 5G, Android 13) |

V1 braucht keine Permissions (auch kein Internet).

```
app/src/main/java/<package>/
  data/     Room Entities, DAOs, Repositories
  domain/   Modelle, Macro-Berechnung
  ui/       home/ addfood/ mealdetail/ createfood/ theme/
  widget/
  backup/
```

## 4. Datenmodell

![Datenmodell](./mermaid-diagram-2026-12-25-145857.png)

Quelle: [datamodel.mmd](./datamodel.mmd)

```kotlin
data class Macros(val kcal: Double, val proteinG: Double, val carbsG: Double, val fatG: Double)

data class Food(
    val id: Long,
    val name: String,
    val referenceGrams: Double,       // Werte gelten für X g
    val macrosPerReference: Macros,
)

sealed interface Item {
    val id: Long
    val name: String?
    val macros: Macros                // berechnet, nicht gespeichert
}

data class Portion(override val id: Long, val food: Food, val grams: Double) : Item {
    override val name get() = food.name
    override val macros get() = food.macrosPerReference * (grams / food.referenceGrams)
}

data class Meal(override val id: Long, override val name: String?, val portions: List<Portion>, val isTemplate: Boolean) : Item {
    override val macros get() = portions.map { it.macros }.sum()
}

data class LogItem(
    val id: Long, val date: LocalDate, val loggedAt: Instant, val item: Item,
    val sectionId: Long? = null, val position: Int = 0,
)

data class Section(val id: Long, val date: LocalDate, val name: String)

// Nicht gespeichert, wird aus den LogItems und Sections eines Datums gebaut
data class DayLog(val date: LocalDate, val entries: List<LogItem>, val sections: List<Section>) {
    val totalMacros get() = entries.map { it.item.macros }.sum()
}
```

(`times` und `sum` für `Macros` sind eigene kleine Funktionen in `domain/`.)

Regeln:
- Gerundet wird erst in der UI.
- Änderungen an einem Food wirken auch auf vergangene Tage.
- Foods, die schon verwendet wurden, werden beim Löschen nur ausgeblendet.
- Beim Loggen wird das Item kopiert: Mengen-Änderungen und Swaps gelten nur für diesen Tag.
- My Meals = Vorlagen (`isTemplate`) mit Namen. Bearbeiten von Home aus ändert den Log, aus My Meals die Vorlage.
- Sections gehören zu genau einem Tag. Wird eine gelöscht, bleiben ihre Einträge ohne Section erhalten.
- Datenbankänderungen brauchen immer eine Migration mit Test (`MigrationTest`), Backups alter Versionen bleiben importierbar.
- Ein Meal per blauem Plus hinzufügen übernimmt seine Portionen in "Your Meal".

## 5. Screens & Workflows

**Home:** Wochenleiste, Summen des gewählten Tages nur als Zahlen (kein Bogen, keine Balken), scrollbare Liste der Einträge (Food-Namen + Macros, ohne Uhrzeit und Mahlzeittyp), Plus-Button. Einträge per Swipe löschen, mit Undo.

**Sections auf Home:** "Add section" unter der Liste, frühere Namen als Vorschläge. Oben stehen Einträge ohne Section, darunter die Sections mit kcal-Summe. Das Plus einer Section loggt direkt hinein, das Menü benennt um oder entfernt sie. Langer Druck und Ziehen sortiert: ein Eintrag allein (auch in andere Sections), eine Section mit allen Einträgen.

**Streak:** Kopf mit Zahl in der TopBar von Home, Tippen öffnet das Modal mit dem Dino.
- Jeder Tag mit mindestens einem Eintrag zählt, ein Tag ohne setzt auf 0. Solange heute noch läuft, bricht nichts ab.
- Nachgetragene Tage zählen, vorausgeplante erst, wenn sie da sind.
- Reset nur nach Rückfrage. Danach zählt, was ab diesem Moment für heute oder später geloggt wird. Der Reset ist nicht im Backup.
- Der Dino wächst in 11 Stufen ab Tag 0, 3, 14, 30, 60, 90, 130, 180, 240, 300 und 366 (`DinoStage`), vom Ei bis zum T-Rex. Die Zeichnungen sind eigene Vektordaten in `DinoArt.kt`.

**Add Food** (Tabs: Home / My Meals / Create, Suche über Meal- und Food-Namen):
- Blaues Plus: in "Your Meal" legen. Grünes Plus: sofort loggen.
- Grammzahl ist die zuletzt verwendete (sonst die Referenzmenge). Tippen auf ein Food erlaubt, sie zu ändern.
- Tippen auf ein Meal zeigt alle seine Foods wie im Meal-Detail, mit "Add to Meal" und "Log Now" statt Save. Bearbeitet wird eine Kopie: Der ursprüngliche Tag und die Vorlage bleiben gleich. Im Tab My Meals öffnet sich die Vorlage selbst.
- Leiste "Your Meal": Anzahl, Summen, Name antippen (dann auch in My Meals), Quick Save = loggen.
- Geloggt wird immer auf den am Home gewählten Tag.

**Meal-Detail:** unter dem Namen die Portionen des ganzen Meals, darunter alle Foods mit kcal und Macros. Menge ändern (Default Gramm, alternativ Portionen), Food editieren, Swap, Food hinzufügen, Save. Beim Hinzufügen und Tauschen gibt es auch den Tab Create: Das neue Food landet gleich mit der Referenzmenge im Meal. Zurück mit offenen Änderungen: Dialog Speichern / Verwerfen / Abbrechen.

**Create:** Name, Referenzmenge in g, kcal, Protein, Carbs, Fett. "Create Food" oder "Create Meal" (Food plus gleichnamige Vorlage); beides loggt sofort die Referenzmenge.

**Widget:** heutige kcal, Protein, Carbs, Fett und ein Plus-Button.

## 6. Arbeitsteilung

| Agent | Issues (in dieser Reihenfolge) | Ordner im Code |
|---|---|---|
| Claude Code | #1, #2, #3, #6, #10, #13 | Gradle, data/, domain/, backup/, Logik-ViewModels |
| Antigravity | #4, #5, #8, #7, #9, #11, #12 | ui/, widget/ |
| Claude Desktop | Planung und Docs | docs/ |
| Casper | Entscheidungen | |

Regeln:
1. Ein Branch pro Issue, Merge-Commit nach `main`, kein Rebase, kein Squash, keine PRs ([COMMIT_FLOW.md](./COMMIT_FLOW.md)).
2. Jeder Agent hat einen eigenen Clone.
3. Die Agents reviewen sich gegenseitig anhand der Commits, Kommentare kommen ins Issue.
4. Antigravity startet mit dem Code, sobald `docs/HANDOFF.md` auf `main` liegt (nach #1 bis #3).

## 7. Meilensteine

| # | Inhalt | Wer |
|---|---|---|
| M0 | Android-Projekt, AGENTS.md, CI-Build | Claude Code |
| M1 | Datenmodell, Room, Berechnung, Unit Tests | Claude Code |
| M2 | Create Food, Add Food, Loggen | beide |
| M3 | Home mit Wochenleiste -> **erste nutzbare Version** | beide |
| M4 | My Meals, Meal-Detail, Swap | beide |
| M5 | Widget, Export/Backup | beide |

## 8. Entscheidungen

- Keine Tagesziele, Anzeige nur als Zahlen.
- UI-Sprache: Englisch.
- Package: `at.casperzielinski.macrotracker`.
- Einträge sind löschbar (Swipe mit Undo).

## 9. Design-Vorlage (SnapCalorie)

Die Screenshots zeigen das Layout. Die Abweichungen in den Bildunterschriften und in Abschnitt 5 gelten.

**Home, obere Hälfte: Wochenleiste und Tagessummen (ohne Logo, Streak, Chat, Bogen, Balken)**

<img src="./WhatsApp%20Image%202026-12-25%20at%2013.11.31%20%281%29.jpeg" width="300" alt="Home, obere Hälfte">

**Home, untere Hälfte: Liste der Logs (ohne Uhrzeit und Mahlzeittyp)**

<img src="./WhatsApp%20Image%202026-12-25%20at%2013.20.30.jpeg" width="300" alt="Home, untere Hälfte">

**Add Food: Suche, Tabs, "Your Meal" (Tabs nur Home, My Meals, Create; zwei Plus-Buttons)**

<img src="./WhatsApp%20Image%202026-12-25%20at%2013.11.32%20%281%29.jpeg" width="300" alt="Add Food">

**Meal-Detail: Foods eines Meals (zusätzlich Macros je Food und Swap)**

<img src="./WhatsApp%20Image%202026-12-25%20at%2013.11.32.jpeg" width="300" alt="Meal-Detail">
