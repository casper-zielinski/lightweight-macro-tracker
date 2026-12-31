# AGENTS.md

Lightweight, offline-first Android-App zum Loggen von Foods und Meals (kcal, Protein, Carbs, Fett).
Vor jeder Aufgabe lesen: `docs/PLAN.md` (verbindlich) und das zugehörige GitHub-Issue.
`docs/REQUIREMENTS.md` erklärt das Warum. Bei Widersprüchen gilt `docs/PLAN.md`.

## Stack
Kotlin, Jetpack Compose, Material 3 (dunkel), MVVM, Room, Coroutines/Flow, Glance, manuelle DI.
Ein Modul `app`, Package `at.casperzielinski.macrotracker`, minSdk 26.

Web App im Ordner `web/`: React, TypeScript, Vite, Dexie (IndexedDB). Gleiche Regeln, Texte Englisch direkt im Code.

## Harte Regeln
- Offline-first: Room ist die Datenquelle der App. Ohne Account und ohne Netz funktioniert alles außer dem Sync.
- Internet nur für Login und Supabase-Sync (`docs/PLAN.md`, Abschnitt 10). Einzige erlaubte Permission: `INTERNET`. Kein Tracking.
- Keine Features außerhalb von "Scope V1" und "Scope V2". Neue Idee = neues Issue, nicht einfach bauen.
- Keine neue Dependency ohne Begründung im PR.
- UI-Texte auf Englisch, in `strings.xml`.
- Macros werden berechnet, nicht gespeichert. Gerundet wird nur in der UI.
- Geloggte Items sind Kopien: Sie ändern weder Vorlagen noch andere Tage.
- Composables bekommen State und Callbacks, keine Repositories.

## Supabase
- Skill `supabase` lesen, bevor etwas an Datenbank, Login oder Sync gebaut wird.
- RLS auf jeder Tabelle: Nutzer sehen und ändern nur eigene Zeilen.
- In App und Repo (public) nur der Publishable Key, nie ein Secret Key oder `service_role`.
- Schemaänderungen nur als Migration in `supabase/migrations/`, nicht direkt in der Datenbank.
- Was in Abschnitt 10 unter "Offen" steht, entscheidet Casper. Vorher nicht bauen.

## Befehle
- Build: `./gradlew assembleDebug`
- Tests: `./gradlew testDebugUnitTest`
- Lint: `./gradlew lintDebug`
- Web App (in `web/`): `npm install`, `npm run dev`, `npm test`, `npm run build`

## Workflow
Git-Ablauf und Commit-Format stehen verbindlich in `docs/COMMIT_FLOW.md`:
ein Branch pro Issue, `git merge --no-ff` nach `main`, push. Kein Rebase, kein Squash, keine PRs.

1. Nimm dein nächstes Issue laut `docs/PLAN.md`, Abschnitt 6.
2. Committe, merge und pushe jeden Task. Die Merge-Message enthält `Closes #<nr>`.
3. Nach dem Push: Kommentar im Issue mit Commit-Hashes und was zu prüfen ist.
4. Vor dem nächsten Issue: neue Commits des anderen Agents reviewen und im Issue
   `Review: OK` oder die Findings kommentieren. Der Autor behebt seine Findings zuerst.
5. Nur im eigenen Bereich ändern. Braucht es etwas im fremden Bereich, kommentiere das im Issue.

## Definition of Done
Baut, Tests und Lint grün, am Gerät oder Emulator ausprobiert, Akzeptanzkriterien erfüllt, gepusht.

## Fragen und Installationen
Ist etwas unklar und teuer rückgängig zu machen, frag Casper. Sonst entscheide und notiere es im Issue.
Vor dem Installieren von Tools auf dem Rechner (z. B. Android CLI) Casper fragen.
