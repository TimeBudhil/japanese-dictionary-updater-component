# Updater (japanese-dictionary-updater-component)

Downloads the open Japanese dictionary sources (JMdict, JMnedict, KanjiDic2, KanjiVG, RADKFILE,
Tatoeba, OpenJLPT) on a schedule and keeps Postgres and Elasticsearch up to date. It is the only writer
of the dictionary data. Sources and licences: [`SOURCES.md`](SOURCES.md). The read-only API that serves it lives in `../japanese-dictionary-services`.

## The docs

The docs for this repo and the dictionary service are one set in `../docs/`
(merged 2026-12-15). The two apps and `docs/` are folders of one repo, `japanese-dictionary`.

| File | Holds |
|---|---|
| [`JUMPPOINT.md`](../docs/JUMPPOINT.md) | **Start here.** Read rules, doc index, the next phase and what blocks it |
| [`REQUIREMENTS.md`](../docs/REQUIREMENTS.md) | What the **whole app** must do, with status tags; decisions (`D<n>`) and open questions (`O<n>`). This repo's rows are R27–R29 (and R12–R15), its decisions D127–D138. Grep the id |
| [`PLAN.md`](../docs/PLAN.md) | Ordered phases of R-ids; this repo's is phase 15 |
| [`GLOSSARY.md`](../docs/GLOSSARY.md) | The project's terms (feed, spoke, retired entry, …) |
| [`HISTORY.md`](../docs/HISTORY.md) | Append-only archive, including this repo's old CONTEXT and configuration docs and the old-to-new id map (grep `merge-docs merged`). Grep by id |
| [`CLAUDE.md`](CLAUDE.md) | Rules, including "Keeping the docs current": which doc each kind of change updates |

Ids: `R<n>` in scope, `S<n>` stretch, `N<n>` non-functional, `X<n>` out of scope, `D<n>`
decision, `O<n>` open question, all in REQUIREMENTS.md. This repo's old `U<n>` and `X<n>` ids
were renumbered in the merge; HISTORY has the map.

## Coming back after a while

1. Read [`JUMPPOINT.md`](../docs/JUMPPOINT.md). It says where things stand and
   what to do first.
2. `git status` and `git pull` in the repo, `japanese-dictionary` (the services app is `../japanese-dictionary-services`). Cross-repo work is
   tracked as requirement rows in the shared REQUIREMENTS.md.
3. Find the requirement you are working on in
   [`REQUIREMENTS.md`](../docs/REQUIREMENTS.md)
   (updater rows: R12–R15, R27–R29): its spoke, status and acceptance criterion.
4. Start the stack (next section). For how things work, read the R27–R29 rows and D127–D138.

## Run it

Needs: JDK 26, Docker.

```bash
docker compose up --build                          # databases + updater; every feed runs on startup
docker compose up postgres elasticsearch db-init   # databases only
./mvnw spring-boot:run -Dspring-boot.run.profiles=local   # updater from the host, against them
```

A profile is required (`local`, `docker` or `prod`); without one, startup fails on purpose.
Profiles and properties: `src/main/resources/application*.properties`; env vars and logins:
`docker-compose.yml` and the table below. The old full reference is archived in
[`HISTORY.md`](../docs/HISTORY.md) (grep ``Archived:** `docs/configuration.md` ``).

| What | Where | Login |
|---|---|---|
| Postgres | `localhost:5432/updater` | owner `updater`/`updater`; read-only `dictionary_reader`/`dictionary_reader` |
| Elasticsearch | `http://localhost:9200` | none |
| Admin API | `localhost:8081` (compose) or `localhost:8080` (`local`) | `Authorization: Bearer dev-token` |

**Admin API**
- `GET /admin/updates` lists the spoke ids: `furigana`, `jlpt`, `jmdict`, `jmnedict`, `kanji`, `tatoeba`.
- `POST /admin/updates` runs every spoke in the background (202), `jmdict` first: `furigana` and `jlpt` match
  against its entries, so they would find nothing before it. If you ran either alone on an empty database,
  their stored hash makes a plain rerun a no-op: run `jmdict`, delete their `source_version` rows
  (`DELETE FROM source_version WHERE feed_id IN ('furigana','jlpt')`), then run them again.
- `POST /admin/updates/{id}` runs one spoke (404 if the id is unknown).

```bash
curl -X POST -H "Authorization: Bearer dev-token" localhost:8081/admin/updates
```

A first full import takes about 16 minutes. Unchanged feeds are skipped by content hash, so
later runs are quick unless upstream changed.

The dictionary service has its own dev stack (ports 5433/9201) and loads it with this updater.
See its README, "Full load".

## Tests

```bash
./mvnw test     # unit tests (parsers, guards); no Docker
./mvnw verify   # plus the *IT integration tests; needs Docker (Testcontainers)
```

## Schema changes

Add a new `src/main/resources/db/migration/V<n>__<description>.sql`. Never edit an applied one:
Flyway checksums every file, comments included. Then, in the dictionary service, run
`sh docker/generate-schema.sh` so its seed schema follows.

## OpenJLPT pin

The `jlpt` spoke fills `vocab_entry.jlpt` (1 = N1 to 5 = N5) from OpenJLPT, joined on `jmdict_id`.
It is pinned to a **commit, not a release**: commit
[`0d1d3410bec90bd4098a7c72de820543cb4f707c`](https://github.com/evanclan/OpenJLPT/commit/0d1d3410bec90bd4098a7c72de820543cb4f707c)
(2026-10-02) of `evanclan/OpenJLPT`. The latest release, `v0.2.0`, has no `jmdict_id`; only `main` does.
To move the pin, change `JlptFetcher.PINNED_BASE_URL` (or set `updater.jlpt.base-url`).
