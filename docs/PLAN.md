# Lightweight Macro Tracker – Definition & Vorgehen

Status: Entwurf, noch nicht freigegeben. Grundlage: [REQUIREMENTS.md](./REQUIREMENTS.md)

## 1. Definition

Android-App, mit der ich (vordefinierte) Meals schnell logge und pro Tag kcal, Protein, Carbs und Fett sehe.
Offline nutzbar, Account nur optional für den Sync, keine Werbung, keine Ziele. Einzige Gamification ist die Streak (Wunsch von Casper, 31.12.2026).
Prioritäten: schnelles Eintragen (< 5 s, ca. 3 Taps) und genaue Werte (alles wird gewogen).

## 2. Scope V1

**Drin:** Foods anlegen, Meals bauen und benennen, Recents, Tagesübersicht mit Wochenleiste (auch Vorausplanen), Sections pro Tag, Streak, Meal bearbeiten (Menge, Food editieren, Swap, hinzufügen), Homescreen-Widget.

Beim ersten Start legt die App einmalig häufig gegessene Foods und My Meals an (`data/seed/`, Werte sind Richtwerte und änderbar).

**Scope V2:** optionaler Login und Sync über Supabase, siehe Abschnitt 10.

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
| Sync (V2) | Supabase (Postgres, Auth), optional |
| SDK | minSdk 26 (Testgerät: Galaxy A22 5G, Android 13) |

V1 braucht keine Permissions (auch kein Internet). V2 braucht nur `INTERNET`.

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
| M6 | Web App, Login und Sync (V2), Stand in Abschnitt 10 | Stufe 1 und 2 fertig |

## 8. Entscheidungen

- Keine Tagesziele, Anzeige nur als Zahlen.
- UI-Sprache: Englisch.
- Package: `at.casperzielinski.macrotracker`.
- Einträge sind löschbar (Swipe mit Undo).
- Supabase für optionalen Login und Sync (31.12.2026). Ersetzt "kein Account" und "kein Internet" für V2.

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

## 10. Supabase-Sync (V2)

Sync zwischen Handy und Web über Supabase. Die App bleibt ohne Account und ohne Netz voll nutzbar.

**Entschieden:**
- **Login:** optional, per E-Mail, ohne Passwort. Die Web App nimmt den Link aus der E-Mail und den Code. Siehe "E-Mail-Versand" unten.
- **Ohne Account:** Alles bleibt lokal, am Handy in Room, im Browser in IndexedDB.
- **Nur anhängen:** Jedes Item bekommt eine eindeutige ID (UUID) und eine Herkunft (`PHONE` oder `WEB`).
- **Keine Duplikate:** Die App merkt sich schon geholte IDs, auch wenn das Item danach gelöscht wird.
- **Kein Auto-Fetch:** Beim Öffnen fragt die App nur im Hintergrund, ob es Neues gibt, und nur wenn man eingeloggt ist. Das darf den Start nicht bremsen.
- **Kopien:** Wird ein Item später im Web geändert, bleibt die geholte Version am Handy, wie sie ist.
- **Änderungen bleiben lokal:** Ändert man ein geholtes Item, gilt das nur auf diesem Gerät, bis man es hochlädt. Erst der Upload ändert die Online-Version dieses Items.
- **Hochladen per Button:** Hinter dem Wolken-Icon stehen lokal geloggte und lokal geänderte Items zum Hochladen. Nichts geht automatisch hoch. Danach kann man sie in der Web App holen.
- **Neues anzeigen:** Hinweis mit Anzahl auf Home und am Wolken-Icon. Man wählt aus, welche Items man holt, voreingestellt sind alle.
- **Web App:** in diesem Repo im Ordner `web/`.

**Offen (entscheidet Casper):**
- Werden außer Logs auch die ganze Food-Liste und My Meals synchronisiert? Bisher kommen Foods nur mit, wenn sie in einem Log stecken.
- Welcher Mailversand für den Code, siehe "E-Mail-Versand".
- Kommen UUIDs, Herkunft und geholte IDs ins JSON-Backup (Version 3)? Ohne sie kann ein Import Duplikate erzeugen, und Web-Items zeigen danach das Handy-Symbol.

**Reihenfolge:**
1. Web App nur lokal: loggen, planen, Backup der App importieren und exportieren. **Fertig.**
2. Supabase: Tabelle, RLS, Login und Sync in der Web App. **Fertig.**
3. Login, Holen und Hochladen am Handy.

### Online-Daten und Sync (Stufe 2)

Eine Tabelle `log_items` (`supabase/migrations/`), Schlüssel `(user_id, id)`, RLS auf die eigenen Zeilen, ohne Login kein Zugriff.
Jede Zeile ist eine vollständige Kopie: Tag, Uhrzeit, `source` (`PHONE` oder `WEB`), Name der Section, Name des Meals und `portions` als JSON:

```json
[{ "grams": 60, "food": { "id": "<uuid>", "name": "Oats", "referenceGrams": 100, "kcal": 372, "proteinG": 13.5, "carbsG": 58.7, "fatG": 7 } }]
```

Regeln für jeden Client (Vorlage: `web/src/sync.ts` mit `web/test/sync.test.ts`):
- Das Log-Item hat lokal und online dieselbe UUID. `source` ändert sich nie.
- **Neu** ist, was online liegt und hier unbekannt ist. Dafür werden nur die Ids geladen, die Inhalte erst beim Öffnen der Liste.
- **Holen** hängt an den Tag an. Eine Section mit gleichem Namen wird weiterverwendet, sonst angelegt. Ein Food mit gleicher Id oder mit gleichem Namen und gleichen Werten wird weiterverwendet, sonst als neues angelegt. Vorhandene Foods ändern sich nie.
- Das Gerät merkt sich je Account und Item den Stand beim letzten Holen oder Hochladen. Weicht der lokale Stand davon ab, steht das Item als geändert in der Upload-Liste.
- **Löschen** wirkt nur lokal. Online löschen kann nur das Gerät, das das Item hochgeladen hat, ebenfalls per Upload.
- Ändern zwei Geräte dasselbe Item, gilt online der letzte Upload.
- Nicht gewünschte Items lassen sich ausblenden, online bleiben sie.
- Die Web App bietet Handy-Einträge aus einem importierten Backup nicht zum Hochladen an, sie kämen am Handy doppelt an.

**E-Mail-Versand:** Der eingebaute Versand von Supabase schickt nur an Mitglieder des Projekts, nur 2 E-Mails pro Stunde, und bei Gratis-Projekten seit Juni 2026 ist die Vorlage fest (Link statt Code). Für die Web App reicht das zum Testen.
Für das Handy und für andere Nutzer braucht es einen eigenen SMTP-Zugang. Danach `{{ .Token }}` in die Vorlagen "Magic link or OTP" und "Confirm sign up" einbauen.

### Web App (Stufe 1)

- **Log:** Wochenleiste, Tag mit Summen und Sections, daneben Add mit den Tabs Recent, My Meals und Create. Plus loggt sofort, Antippen öffnet das Item vorher zum Anpassen.
- **Plan:** die ganze Woche nebeneinander. Items per Drag & Drop auf andere Tage und Sections ziehen, ganze Tage kopieren (hängt an, ersetzt nichts).
- **Foods and meals:** Foods und Vorlagen anlegen, ändern, löschen.
- **Symbole:** Globus = in der Web App geloggt, Handy = kommt aus der App.
- **Backup:** dasselbe Dateiformat wie die App, Version 2. Die App lehnt unbekannte Felder ab, neue Felder brauchen deshalb eine neue Version auf beiden Seiten.
- **Dependencies:** supabase-js (Login und Datenbank, wird erst beim Anmelden geladen), React (UI), Dexie (IndexedDB mit Transaktionen und Live-Abfragen), Vite und Vitest zum Bauen und Testen.
