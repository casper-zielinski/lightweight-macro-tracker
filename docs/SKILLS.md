# Agent Skills

Installiert aus [android/skills](https://github.com/android/skills) (offiziell, Stand Commit c3391a1, Lizenz liegt bei),
identisch in `.claude/skills/` (Claude Code) und `.agents/skills/` (Antigravity).

| Skill | Wofür | Ab |
|---|---|---|
| android-cli | Projekt anlegen, Emulator, UI prüfen (CLI selbst ist nicht installiert) | M0 |
| testing-setup | Unit- und UI-Tests | M1 |
| navigation-3 | Navigation | M2 |
| edge-to-edge | Layout bis unter die Systemleisten | M2 |
| glance-canonical-layouts | Widget-Layouts | M5 |
| glance-appwidget-updates-and-memory | Widget-Updates | M5 |

Dazu aus [supabase/agent-skills](https://github.com/supabase/agent-skills) (offiziell, Stand Commit c9be0e9, siehe `skills-lock.json`),
ebenfalls in beiden Ordnern:

| Skill | Wofür |
|---|---|
| supabase | Alles rund um Supabase: Datenbank, Auth, Edge Functions, CLI, MCP, Debugging |
| supabase-postgres-best-practices | Postgres: Schema, Migrationen, RLS, Indizes, langsame Queries |

Projektregeln aus `AGENTS.md` haben Vorrang vor den Skills (z. B. kein Hilt).
