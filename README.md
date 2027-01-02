# Lightweight Macro Tracker

Foods und Meals schnell loggen und pro Tag kcal, Protein, Carbs und Fett sehen. Als Android-App und als Web App.
Offline nutzbar, Account nur optional für den Sync, keine Werbung, kein Tracking.

**[Web App öffnen](https://macrotracker-ebon.vercel.app)** · **[Android-App herunterladen](https://github.com/casper-zielinski/lightweight-macro-tracker/raw/main/macro-tracker.apk)** · **[Mock-up ansehen](https://claude.ai/artifact/JaJS9fVwqoL6Ez4PkHHAhd#page-dcb81aee8d83)**

<img src="docs/screenshots/web-log.png" alt="Web App: ein Tag mit Summen, Sections und Einträgen">

| Woche planen | Streak |
|---|---|
| <img src="docs/screenshots/web-plan.png" alt="Web App: die ganze Woche nebeneinander"> | <img src="docs/screenshots/web-streak.png" alt="Web App: Streak-Fenster mit Dino"> |

Die Web App auf einem schmalen Bildschirm:

| Tag | Add food | Streak |
|---|---|---|
| <img src="docs/screenshots/mobile-log.png" width="240" alt="Tag mit Einträgen"> | <img src="docs/screenshots/mobile-add-food.png" width="240" alt="Food hinzufügen"> | <img src="docs/screenshots/mobile-streak.png" width="240" alt="Streak-Fenster"> |

Alle Screenshots zeigen Beispieldaten.

## Was die App kann

- Eigene Foods anlegen (Werte pro frei wählbarer Grammzahl)
- Meals zusammenstellen, benennen und wiederverwenden
- Aus den zuletzt geloggten Einträgen mit wenigen Taps loggen
- Tagesübersicht mit Wochenleiste und eigenen Sections, auch zum Vorausplanen
- Mengen ändern und Foods tauschen, ohne andere Tage zu verändern
- Streak mit einem Dino, der in 11 Stufen vom Ei zum T-Rex wächst
- JSON-Backup, das zwischen App und Web App funktioniert
- Nur Android: Homescreen-Widget
- Nur Web: die ganze Woche nebeneinander, Items per Drag & Drop verschieben

Bewusst nicht dabei: Tagesziele, Statistiken, Gewicht, Wasser, Social.

## Account und Sync

Ohne Account bleibt alles auf dem Gerät. Mit Account (Login per E-Mail, ohne Passwort):

- **Log-Items** gehen nur von Hand hoch und runter, über die Wolke oben rechts. Neue Items werden angehängt. Hast du ein Item auf einem anderen Gerät geändert, kannst du die neue Version übernehmen oder deine behalten.
- **Die Streak** gleicht sich von selbst ab. Online liegen dafür nur die geloggten Tage und der Zeitpunkt des letzten Resets.

Details in [docs/PLAN.md, Abschnitt 10](docs/PLAN.md#10-supabase-sync-v2).

## Android-App installieren

Braucht Android 8.0 oder neuer.

1. [macro-tracker.apk](https://github.com/casper-zielinski/lightweight-macro-tracker/raw/main/macro-tracker.apk) am Handy herunterladen.
2. Die APK antippen und die Installation aus dieser Quelle erlauben, wenn Android danach fragt.

Gut zu wissen:

- Es ist ein Debug-Build zum Ausprobieren, nicht aus dem Play Store.
- Beim ersten Start sind ein paar Beispiel-Foods und Meals angelegt.
- Jede neue APK ist anders signiert. Ein Update geht deshalb nur nach dem Deinstallieren, und dabei gehen die geloggten Daten verloren. Vorher im Menü ein Backup exportieren und danach wieder importieren.

## Web App lokal starten

Braucht [Node.js](https://nodejs.org) 22 oder neuer:

```sh
cd web
npm install
npm run dev   # http://localhost:3000
```

Vercel baut die Web App bei jedem Push auf `main`.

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

## Design

Entwurf der Web App und des Syncs: [Mock-up](https://claude.ai/artifact/JaJS9fVwqoL6Ez4PkHHAhd#page-dcb81aee8d83).
Das Layout der Android-App orientiert sich an SnapCalorie, die Vorlagen und Abweichungen stehen in [docs/PLAN.md](docs/PLAN.md).

## Datenmodell

<img src="docs/mermaid-diagram-2026-12-25-145857.png" width="360" alt="Klassendiagramm des Datenmodells">

Quelle: [docs/datamodel.mmd](docs/datamodel.mmd)

## Tech

- **Android:** Kotlin, Jetpack Compose, Material 3, MVVM, Room, Coroutines/Flow, Glance. minSdk 26. Einzige Permission ist Internet, nur für Login und Sync.
- **Web:** React, TypeScript, Vite, Dexie (IndexedDB).
- **Sync:** Supabase (Postgres mit Row Level Security, Login per E-Mail). Migrationen in [supabase/migrations](supabase/migrations).

## Entwicklung

Gebaut wird die App von zwei AI-Agents (Claude Code und Antigravity), geplant mit Claude.

- [Plan](docs/PLAN.md) und [Requirements](docs/REQUIREMENTS.md)
- [Regeln für Agents](AGENTS.md)
