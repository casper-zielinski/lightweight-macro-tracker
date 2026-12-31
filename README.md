# Lightweight Macro Tracker

Eine schlanke Android-App, mit der ich Foods und Meals schnell logge und pro Tag kcal, Protein, Carbs und Fett sehe.
Offline nutzbar, Account nur optional für den Sync mit der Web App, keine Werbung, kein Tracking.

## Download

**[macro-tracker.apk herunterladen](https://github.com/casper-zielinski/lightweight-macro-tracker/raw/main/macro-tracker.apk)** (Android 8.0 oder neuer)

1. Den Link am Handy öffnen und die Datei herunterladen.
2. Die APK antippen und die Installation aus dieser Quelle erlauben, wenn Android danach fragt.

Gut zu wissen:

- Es ist ein Debug-Build zum Ausprobieren, nicht aus dem Play Store.
- Beim ersten Start sind ein paar Beispiel-Foods und Meals angelegt.
- Jede neue APK ist anders signiert. Ein Update geht deshalb nur nach dem Deinstallieren, dabei gehen die geloggten Daten verloren.

## Web App (Vorschau)

Loggen und die Woche planen im Browser. Alles bleibt lokal im Browser gespeichert. Ein Account ist nur für den Sync über die Wolke nötig. Braucht [Node.js](https://nodejs.org) 22 oder neuer:

```sh
cd web
npm install
npm run dev   # http://localhost:3000
```

Vercel baut die Web App bei jedem Push auf `main` (`vercel.json`).

Eigene Daten aus der Android-App: dort im Menü Export, in der Web App im Menü Import.

## Was V1 kann

- Eigene Foods anlegen (Werte pro frei wählbarer Grammzahl)
- Meals zusammenstellen, benennen und wiederverwenden
- Aus den zuletzt geloggten Einträgen mit wenigen Taps loggen
- Tagesübersicht mit Wochenleiste, auch zum Vorausplanen
- Mengen ändern und Foods tauschen, ohne andere Tage zu verändern
- Homescreen-Widget und JSON-Backup

Bewusst nicht dabei: Tagesziele, Statistiken, Gewicht, Wasser, Social.

## Ablauf

```mermaid
flowchart TD
    Home[Home: Tag wählen, Summen und Einträge] -->|Plus| Add[Add Food: Recents, My Meals, Suche]
    Add -->|grünes Plus| Log[Geloggt]
    Add -->|blaues Plus| Meal[Your Meal]
    Meal -->|Quick Save| Log
    Add -->|Create| Create[Food anlegen]
    Create --> Add
    Home -->|Eintrag antippen| Detail[Meal-Detail: Menge, Edit, Swap]
    Detail -->|Save| Home
    Log --> Home
```

## Design-Vorlage

Die Screenshots stammen aus der App **SnapCalorie** und dienen nur als Vorlage für das Layout. Sie zeigen nicht diese App.

| Home: Tagessummen | Home: Einträge | Add Food | Meal-Detail |
|---|---|---|---|
| <img src="docs/WhatsApp%20Image%202026-12-25%20at%2013.11.31%20%281%29.jpeg" width="200" alt="Home oben"> | <img src="docs/WhatsApp%20Image%202026-12-25%20at%2013.20.30.jpeg" width="200" alt="Home unten"> | <img src="docs/WhatsApp%20Image%202026-12-25%20at%2013.11.32%20%281%29.jpeg" width="200" alt="Add Food"> | <img src="docs/WhatsApp%20Image%202026-12-25%20at%2013.11.32.jpeg" width="200" alt="Meal-Detail"> |

Geplante Abweichungen: keine Bögen und Balken, keine Mahlzeittypen und Uhrzeiten, ein blaues und ein grünes Plus.
Details in [docs/PLAN.md](docs/PLAN.md).

## Datenmodell

<img src="docs/mermaid-diagram-2026-12-25-145857.png" width="360" alt="Klassendiagramm des Datenmodells">

Quelle: [docs/datamodel.mmd](docs/datamodel.mmd)

## Tech

Kotlin, Jetpack Compose, Material 3, MVVM, Room, Coroutines/Flow, Glance. minSdk 26. Einzige Permission ist Internet, nur für Login und Sync.

## Meilensteine

| # | Inhalt |
|---|---|
| M0 | Android-Projekt und CI |
| M1 | Datenmodell, Room, Berechnung |
| M2 | Food anlegen und loggen |
| M3 | Home mit Wochenleiste (erste nutzbare Version) |
| M4 | My Meals und Meal-Detail |
| M5 | Widget und Backup |

## Entwicklung

Gebaut wird die App von zwei AI-Agents (Claude Code und Antigravity), geplant mit Claude.

- [Plan](docs/PLAN.md) und [Requirements](docs/REQUIREMENTS.md)
- [Regeln für Agents](AGENTS.md)
