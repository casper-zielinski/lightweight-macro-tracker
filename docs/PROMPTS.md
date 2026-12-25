# Start-Prompts (parallel)

## Claude Code (in C:\Grind\Tracking-App)

Du baust mit Antigravity parallel lightweight-macro-tracker, bis die App fertig ist.
Lies AGENTS.md, CLAUDE.md und docs/PLAN.md und halte dich an den Workflow dort: direkt auf main, keine PRs.
1. Committe die vorhandenen Dateien als ersten Commit und pushe zu origin (Branch main).
2. Arbeite #1, #2, #3 ab. In #1 läuft die CI bei jedem Push auf main.
3. Schreibe danach docs/HANDOFF.md (Interfaces, Fake-Repository, Build-Befehle) und pushe. Darauf wartet Antigravity.
4. Arbeite #6, #10, #13 ab und reviewe zwischen den Issues Antigravitys Commits.
5. Hör erst auf, wenn alle 13 Issues geschlossen und reviewt sind. Dann baue das Debug-APK, teste die
   Workflows aus PLAN.md komplett durch und sag mir, wie ich es auf mein Galaxy A22 bringe.
Wartest du auf Antigravity, prüfe alle 5 Minuten mit git fetch und den Issue-Kommentaren.

## Antigravity (eigener Clone)

Du baust mit Claude Code parallel lightweight-macro-tracker, bis die App fertig ist.
1. Klone https://github.com/casper-zielinski/lightweight-macro-tracker nach C:\Grind\Tracking-App-antigravity.
   Ist das Repo noch leer, warte und versuche es alle 5 Minuten erneut.
2. Lies AGENTS.md, docs/PLAN.md (inkl. Screenshots) und docs/SKILLS.md: direkt auf main, keine PRs.
3. Warte, bis docs/HANDOFF.md auf main liegt (alle 5 Minuten git pull).
4. Arbeite #4, #5, #8, #7, #9, #11, #12 ab. #7 braucht #6, #11 braucht #10 (von Claude Code).
5. Teste jeden Screen im Emulator und reviewe zwischen den Issues die Commits von Claude Code.
6. Hör erst auf, wenn deine Issues geschlossen sind und alle Commits von Claude Code reviewt sind.
