# CLAUDE.md — japanese-dictionary-updater-component

The updater: the only writer of the dictionary data. The read-only API that serves it is in
`../japanese-dictionary-services`, which has its own `CLAUDE.md` with the same rules.

## Reading

Read as little as the task needs.
- **Start of a session:** `../japanese-dictionary/docs/JUMPPOINT.md`, then only the phase doc and
  ids it links. App-wide docs for both repos live in `../japanese-dictionary/docs/`, which must sit
  next to this repo (D92).
- **What to build:** `../japanese-dictionary/docs/REQUIREMENTS.md`, **only the section or R-IDs**
  for the task (grep the id; updater rows name the spoke or `hub`; this repo's own rows are
  R27–R29, its decisions D127–D138). Never read the whole file.
- **Terms:** `../japanese-dictionary/docs/GLOSSARY.md`, whole.
- **How something works** (hub and spokes, runs, data caveats): the R27–R29 rows and D127–D138;
  the old CONTEXT notes are archived in HISTORY (grep ``Archived:** `docs/CONTEXT.md` ``).
- **Profiles, properties, env vars, logins:** `src/main/resources/application*.properties` and
  `docker-compose.yml`; the old reference is archived in HISTORY (grep
  ``Archived:** `docs/configuration.md` ``).
- **Running, the admin API, tests:** `README.md`.
- **Why something is so, an old `U<n>`/`X<n>` id, or the user asks about the past:**
  `../japanese-dictionary/docs/HISTORY.md`, by grep only (old ids: grep `merge-docs merged`).
  It is the archive; leave it closed otherwise.

## The docs

One purpose per file, each with a budget. Before adding past a budget, cut first.

| File | Holds | Budget |
|---|---|---|
| `CLAUDE.md` | These rules and pointers | 80 lines |
| `README.md` | Index of the docs, how to restart and run | 100 lines |
| `../japanese-dictionary/docs/JUMPPOINT.md` | Read-first file: read rules, doc index, next phase. Written only by update-jumppoint | its template |
| `../japanese-dictionary/docs/REQUIREMENTS.md` | App-wide requirements with status tags, decisions (`D<n>`), open questions (`O<n>`) | none |
| `../japanese-dictionary/docs/PLAN.md` | Ordered phases of R-ids (this repo's: phase 15) | 150 lines |
| `../japanese-dictionary/docs/GLOSSARY.md` | One row per project term | ~60 rows |
| `../japanese-dictionary/docs/HISTORY.md` | Append-only: decisions' why, retired text, archived phases | none |

## Keeping the docs current

Update the docs in the same change as the code. After any change, apply every row that fits:

| When this happens | Update |
|---|---|
| A requirement gets built | Its status tag in `../japanese-dictionary/docs/REQUIREMENTS.md`: `🔵` built without Docker, `✅` checked on real data |
| A requirement is added or changed | REQUIREMENTS.md, next free id (grep HISTORY too); ids never change |
| A decision is made | One line in REQUIREMENTS.md § Decisions, next free `D<n>`; its why and alternatives go to HISTORY.md |
| A decision is superseded | Retire its line in place; old text and reason go to HISTORY.md |
| You learn how something works, or a data caveat | GLOSSARY.md for terms; the phase doc for caveats the phase needs |
| A profile, property or env var changes | The properties files, and README.md "Run it" if a step changes |
| Run steps, ports or the admin API change | README.md |
| A new doc or folder | A row in README.md "The docs", and a return step if a returning reader needs it |
| A new task (not an `X<n>` spec) | A row in REQUIREMENTS.md, never a task list in PLAN.md |
| A schema migration is added | Say in the task report that the services repo runs `sh docker/generate-schema.sh` |
| A spec is written | the phase doc `../japanese-dictionary/docs/phases/NN-slug/phase.md`, with its tasks in `tasks/` beside it |
| A session ends | Offer to refresh `../japanese-dictionary/docs/JUMPPOINT.md` (update-jumppoint) |

Bump `_Last updated_` in each doc you change.

## Writing

- **README stays a lightweight index:** a link to every doc with its path, then how to run.
  Section order is fixed: "The docs", "Coming back after a while", "Run it", then "Tests" and
  "Schema changes".
- **Point to the code** for anything it already says (schema, config, versions, class layout).
- **Write sentences that read on their own.** Ids go at the end as a reference, like "(D131)".
- **Cross-repo work** is a requirement row in the shared REQUIREMENTS.md naming the spoke or
  `hub`; the dictionary service's row says "blocked by" it.
- **Code comments** explain only what the code can't: a non-obvious reason or a gotcha.
- **Work is named by phase and R-ids** (`../japanese-dictionary/docs/PLAN.md`).

## Working

- **Schema changes are new migrations** (`V<n>__*.sql`). Applied migrations stay byte-for-byte as
  they are: Flyway checksums them, comments included.
- **Open decisions:** give your advice, then let the user choose with a question.
- **Claude may commit, but only on feature branches.** Commit attribution is off, so commits show
  the user as author. Never commit to `main`; the user merges into `main` after review.
- **End every task** with:
  - `Requirements:` the R-IDs whose status changed, or "none".
  - `Docs:` the files updated, or why none needed it.
  - `Choices I made:` the small implementation choices, in the chat only. They go into the docs
    only when the user says "log that".
- **When the user corrects how docs are written,** add the correction to this file.
