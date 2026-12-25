# Commit- und Push-Flow

Einmal pro Clone:

```sh
git config core.hooksPath .githooks
```

## Message-Format

`<type>: <nachricht>`

| Type | Wofür |
|---|---|
| `feat` | neues Feature |
| `fix` | Bugfix |
| `docs` | Dokumentation |
| `test` | Tests |
| `refactor` | Umbau ohne neues Verhalten |
| `style` | Formatierung |
| `perf` | Performance |
| `build` | Gradle, Dependencies |
| `ci` | CI |
| `chore` | alles andere |

Beispiel: `feat: add food creation screen`

## Ablauf pro Task (= ein Issue)

```sh
git switch main
git pull --no-rebase
git switch -c feat/3-room-database

# arbeiten und committen
git commit -m "feat: add room entities and daos"
git commit -m "test: cover repository copy on log"

git switch main
git pull --no-rebase
git merge --no-ff feat/3-room-database -m "feat: merge room database" -m "Closes #3"
git push origin main
git branch -d feat/3-room-database
```

## Regeln

- Jeder Task wird committet, per Merge-Commit in `main` gemergt und sofort gepusht.
- Kein Rebase, kein Squash, kein Fast-Forward, kein Force-Push.
- Vor dem Merge sind Build und Tests grün.
- Keine PRs.
- Wird der Push abgelehnt: `git pull --no-rebase`, erneut testen, pushen.
- Der Hook wird nicht mit `--no-verify` umgangen.
