## Before committing

Run these from the repo root and fix what they report:

1. `./gradlew spotlessApply` formats Kotlin and `*.gradle.kts` files. It fails on violations it cannot fix.
2. `./gradlew spotlessCheck detekt lint assembleDebug` must pass.

Formatting rules (ktlint and compose-rules) are configured in `.editorconfig`, detekt in `config/detekt/detekt.yml`. Fix detekt findings or adjust the rule there with a reason; do not add a baseline file.

## Agent skills

### Issue tracker

Issues and specs live in this repo's GitHub Issues (`pascalbaetz/hotspot-automation`), via the `gh` CLI. See `docs/agents/issue-tracker.md`.

### Triage labels

The five default triage labels: `needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `GLOSSARY.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.
