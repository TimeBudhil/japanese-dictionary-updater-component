# Updater — Plan

What's next, the `X<n>` specs the dictionary service codes against, and the decisions in force.
Every other task is a row in the app-wide
[`REQUIREMENTS.md`](../../japanese-dictionary-services/docs/REQUIREMENTS.md) (updater
rows R12–R15, S8–S12, S25–S28), whose status tags track progress (U17). How things work: [`CONTEXT.md`](./CONTEXT.md).
Done work and old decisions: [`HISTORY.md`](./HISTORY.md) (not read by default).

_Last updated: 2026-12-14_

## Next session

- **Where we are:** all four spokes work and are tested. The schema is Flyway V1–V5. Not deployed.
- **Next:** nothing is waiting on the updater. X5 and X12 are verified: `./mvnw verify` is green, and the
  service's phase 01 checked them on a fresh full load and on seed data (its HISTORY.md). The
  next updater work comes from an open `X<n>` below; the service's
  [`docs/JUMPPOINT.md`](../../japanese-dictionary-services/docs/JUMPPOINT.md) names the phase that needs it.

## Tasks for the dictionary service

Committed specs the dictionary service depends on. Ids are shared by both repos; the services
repo's REQUIREMENTS.md marks each blocked row "blocked by X<n>" (R14 lists them).

- [ ] **X2** — kuromoji + ICU multi-fields on `vocab` and `example-sentence` (keyword exact,
  tokenized, edge-ngram prefix), plus a keyword subfield on `glosses` so English gets an exact
  match. Needs an ES image with the plugins.
- [ ] **X3** — Parse and store JMdict `<field>` (subject) and `<dial>` (dialect) tags on `Sense`,
  like misc, with order columns. Re-import.
- [ ] **X10** — Store POS/misc as JMdict codes (`n`, `v1`, `sl`) instead of the expanded
  text. Built `🔵` on branch `x10-tag-codes` (2026-12-14): `JmdictParser` keeps entity names;
  `JmdictParserTest` passes, `JmdictModuleIT` asserts codes but has not run (no Docker). Still
  to do: run the ITs, re-import `jmdict`, then move this to HISTORY.md. No schema change.
- [ ] **X6** — A word-level JLPT source, once the service decides which list (its O3).

## Decisions in force

Full reasoning for each id: `HISTORY.md`.

| # | Decision |
|---|---|
| U2 | The compose stack lives in this repo. ES server 9.4.8, the same as the dictionary service |
| U3 | Gloss, POS and misc lists keep JMdict order through order columns (V4) |
| U9 | The read-only login is `dictionary_reader`, in every environment |
| U10 | Docs system: `CLAUDE.md` rules, one purpose per file, size budgets, `HISTORY.md` archive. A cross-repo decision lives in the repo it changes. Small choices are reported in chat only |
| U11 | Entries removed upstream are **retired**, not deleted: the row stays with `retired_at`, the ES document is deleted. Readers decide how to show retired rows; the dictionary service returns them by id and never in search (its D76) |
| U12 | Only openly licensed sources with a public download. Jreibun is not ingested |
| U13 | Flyway owns the schema; Hibernate only validates. Never edit an applied migration, add a new one |
| U14 | No default profile: `local`, `docker` or `prod` must be chosen, so a missing setting fails fast |
| U15 | Production search is Elastic Cloud (ES 9.x); AWS OpenSearch doesn't work with the 9.x client |
| U16 | Observability gets its own Elasticsearch, never the search cluster |
| U17 | Tasks other than `X<n>` specs live as rows in the services repo's `docs/REQUIREMENTS.md`; PLAN.md keeps Next session, `X<n>` specs and decisions (mirrors its D95) |
| U18 | The dictionary service's sessions may change this repo when one of its requirement rows needs it: tracked by its `X<n>`, committed here first, U13 still holds (mirrors its D96) |
