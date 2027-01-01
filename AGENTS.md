# AGENTS.md

Instructions for AI coding agents (Claude Code, Copilot, Codex, Cursor, …) and humans working in
this repository. `CLAUDE.md` and `.github/copilot-instructions.md` only point here: edit this file.
Personal, uncommitted instructions belong in `CLAUDE.local.md` (git-ignored).
For product and domain background, see [`README.md`](README.md).

## Project in one paragraph

KADAI is an open-source Java task-management library (Apache 2.0, Maven group `io.kadai`). It can be
embedded or run standalone, and adds **workbaskets**, **classifications**, **routing** and
**prioritization** on top of tasks. This repository holds the Java library, a Spring Boot REST API,
history providers, DMN-based routing and an Angular UI (`web/`). KADAI runs on
**H2, PostgreSQL and DB2**: every persistence change has to work on all three.

## Repository map

| Path                  | What lives there                                                                                                         |
| --------------------- | ------------------------------------------------------------------------------------------------------------------------ |
| `lib/kadai-core`      | The engine: public API (`io.kadai.<domain>.api`), implementation (`…internal`), SPIs (`io.kadai.spi.*`), MyBatis mappers |
| `lib/kadai-core-test` | Acceptance tests of the core (test API based) and `ArchitectureTest`                                                     |
| `lib/kadai-test-api`  | JUnit 5 extension (`@KadaiIntegrationTest`) and test-data builders                                                       |
| `lib/kadai-spring*`   | Spring integration and its example                                                                                       |
| `common/`             | Shared code: SQL schemas and migrations, logging, security, test utilities                                               |
| `rest/`               | Spring Boot REST API (`kadai-rest-spring`), example apps, GMT container (`kadai-gmt`)                                    |
| `history/`            | Simple-history (DB) and log-history providers, history REST API                                                          |
| `routing/`            | DMN router SPI, routing REST API, Excel → DMN converter                                                                  |
| `web/`                | Angular UI: workplace, administration, monitor, history (see [`web/README.md`](web/README.md))                           |
| `ci/`                 | Release / version scripts, SonarCloud coverage aggregation                                                               |
| `qa/`                 | Checkstyle config, git hooks, IntelliJ formatter, GMT / Blauer Engel measurements                                        |
| `docker-databases/`   | Local PostgreSQL 17 / DB2 12.1 for IDE runs                                                                              |
| `.run/`               | IntelliJ run configurations for builds, tests and the demo app                                                           |

The user documentation is **not** in this repository: it lives in
[`kadai-io/kadai-doc`](https://github.com/kadai-io/kadai-doc), see [Documentation](#documentation).

## Commands

Always use the Maven wrapper `./mvnw`, never a global `mvn`.

### Backend (Java 21, Maven)

```bash
# Compile and install everything, no tests
./mvnw -B install -DskipTests -Djacoco.skip -T 1C

# Build one module and the modules it depends on
./mvnw -B install -pl :kadai-core -am -DskipTests

# Test one module (H2 by default), exactly what CI runs per module
./mvnw -B verify -pl :kadai-core-test

# One test class / method
./mvnw -B test -pl :kadai-core-test -Dtest=ClaimTaskAccTest
./mvnw -B test -pl :kadai-core-test -Dtest='ClaimTaskAccTest#should_ClaimTask*'

# Against PostgreSQL or DB2 (Testcontainers starts the database, needs Docker)
DB=POSTGRES ./mvnw -B verify -pl :kadai-core-test
DB=DB2 ./mvnw -B verify -pl :kadai-core-test

# Demo app: REST API and UI on http://localhost:8080/kadai, with history
./mvnw -B spring-boot:run -P history.plugin -pl :kadai-rest-spring-example-boot
```

Checkstyle runs in `process-classes` and **fails the build on every warning**. CI checks it, so do
not rely on `-Dcheckstyle.skip`.

### Frontend (`web/`, Node 24, Yarn 4 via Corepack)

```bash
corepack enable
cd web
yarn install --immutable
yarn lint          # ESLint, CI gate
yarn test          # Vitest via `ng test`, 80 % coverage threshold *per file*
yarn build:prod    # the build CI runs
yarn format        # Prettier
yarn start         # dev server on :4200, needs a backend in dev mode (see web/README.md)
yarn e2e-dev       # Cypress, needs the demo app on :8080 (see above)
```

- Use `yarn`. Never `npm`/`npx`, never commit a `package-lock.json`.
- `web/.yarnrc.yml` hardens the supply chain on purpose (`enableScripts: false`,
  `npmMinimalAgeGate: 3d`). Do not loosen it to make an install pass. If a package really needs an
  install script, allow only that package via `dependenciesMeta` in `package.json` and explain why in
  the PR.
- Angular-specific agent skills live in `web/.agents/skills/` (mirrored in `web/.claude/skills/`).

### Before you push

Run what CI runs for the area you touched:

- **Java:** `./mvnw -B verify -pl :<module> -am` for every changed module, plus `:kadai-core-test`
  when `kadai-core` changed. For SQL or mapper changes also run `DB=POSTGRES` and `DB=DB2` when Docker
  is available.
- **Web:** `yarn lint && yarn test && yarn build:prod`.

If you could not run something (no Docker, no network, …), say so in the PR instead of claiming it
passed.

## Code conventions

### Java

- **Google Java Style**, enforced by Checkstyle ([`qa/checkstyle/checkstyle.xml`](qa/checkstyle/checkstyle.xml)),
  100-column limit. Format with google-java-format (version: `version.google-java-format` in the root
  `pom.xml`); an IntelliJ scheme is in `qa/intellij/`. `*Mapper.java` files are exempt from the
  formatter: keep their manual layout.
- **License header:** every new `.java`, `.ts`, `.html` and `.scss` file starts with the header of
  `LICENSE_HEADER.txt`, `LICENSE_HEADER_HTML.txt` or `LICENSE_HEADER_SCSS.txt`
  (`Copyright [<current year>] [envite consulting GmbH]`). Add it yourself: otherwise a CI job pushes a
  bot commit with the header to your branch, and your next push is rejected until you pull it.
- **Layering:** `io.kadai.<domain>.api` holds public interfaces, models and exceptions,
  `io.kadai.<domain>.internal` the implementation (`*Impl`, `*Mapper`). API classes must not depend on
  internal classes, and the domains only depend on each other in the directions that
  [`ArchitectureTest`](lib/kadai-core-test/src/test/java/acceptance/ArchitectureTest.java) allows.
  Fix the code, never relax the rules.
- Further rules enforced by `ArchitectureTest`: no field injection, no `java.util.logging`, no Joda-Time,
  no `System.out`/`System.err`, no generic `Exception`/`RuntimeException` thrown, `*SqlProvider` classes
  are utility classes, mappers do not use `CURRENT_TIMESTAMP`.
- **Public API is a contract.** `…api` and `io.kadai.spi` are used by downstream projects: changing or
  removing anything there needs a deprecation path and a release note.
- **Persistence:** MyBatis annotation mappers with `*SqlProvider` classes for dynamic SQL. The SQL has
  to run on H2, PostgreSQL **and** DB2 (identifier case, `LIMIT` vs. `FETCH FIRST`, booleans, timestamp
  precision).
- **Schema changes** need all of:
  1. the schema of every database in `common/kadai-common/src/main/resources/sql/{h2,postgres,db2}/`,
  2. a migration script for PostgreSQL and DB2 named
     `kadai_<from>_to_kadai_<to>_schema_update_<db>.sql`,
  3. a bump of `KadaiEngine.MINIMAL_KADAI_SCHEMA_VERSION` when older schemas stop working,
  4. a release note.

### Free text

Names, descriptions, notes, comments, custom attributes and similar values are entered by other users or
passed on by connected systems. They are **untrusted plain text**:

- **Input:** store and return them unchanged. Do not escape, strip or reject markup: that alters legitimate
  values, and only the code that outputs a value knows what has to be escaped.
- **Output:** escape them where they are written, for the format they are written to:
  - UI: `{{ }}` or a text binding such as `matTooltip`, and `NotificationService` for toasts and dialogs. Never
    `[innerHTML]` or `HotToastService`, which render HTML (enforced by ESLint).
  - Logs: `LogSanitizer.stripLineBreakingChars`.
  - Generated XML, HTML, CSV, …: the escaping of that format, or an API that does it.

### Tests

- JUnit 5 and AssertJ only. No JUnit 4, no Hamcrest, no `org.junit.jupiter.api.Assertions`.
- Put a test where it fits best: next to the code it tests, or in an acceptance test module
  (`lib/kadai-core-test` with the test API `@KadaiIntegrationTest`, or the `AbstractAccTest` based
  tests in `lib/kadai-core`). Acceptance test classes end with `AccTest`.
- **Test methods** are package-private and named
  `should_<Behaviour>[_When_<Condition> | _For_<Subject>]`, each part starting with an upper-case letter
  and containing no further underscores (regex: `^should_[A-Z][^_]+(_(For|When)_[A-Z][^_]+)?$`),
  e.g. `should_ThrowException_When_TaskIsAlreadyClaimedByAnotherUser`.
- Every bug fix comes with a test that fails without the fix. Never skip, `@Disabled` or weaken a
  test to get CI green.
- The SonarCloud quality gate (coverage on new code, no new issues) must pass.

### TypeScript / Angular

- Standalone components only, no `NgModule`s. Shared state lives in the **NGXS** store.
- Prettier and ESLint must be clean. Specs sit next to the code (`*.spec.ts`).
- The per-file coverage threshold applies to every file: a new file without specs fails `yarn test`.

## Git workflow

Every change starts from a **GitHub issue** in `kadai-io/kadai`. These rules are mandatory for
**everyone, regardless of the tool or agent harness** you work with. If your harness proposes or
checks out a branch with another name (e.g. `claude/…`, `copilot/…`, `codex/…`), rename it before
the first push.

### Issue status

Issues use GitHub's built-in issue status (`Todo`, `In progress`, `In review`, `Done`), not a
project board. Set it to `In progress` when you start working on an issue and to `In review` when
its PR leaves draft, e.g. `gh api -X PATCH repos/kadai-io/kadai/issues/<issue> -f status="In review"`.

### Branches

Branch off `master`:

| Kind           | Pattern                         | Example                                              |
| -------------- | ------------------------------- | ---------------------------------------------------- |
| Feature / task | `task/#<issue>-<kebab-summary>` | `task/#2523-show-more-workbaskets-per-page`          |
| Bug fix        | `fix/#<issue>-<kebab-summary>`  | `fix/#2498-remove-incorrect-invalid-access-id-error` |

`chore/…`, `release/…` and `dependabot/…` branches are created by bots and the release pipeline
only.

### Commits

- Enable the hooks once per clone: `git config core.hooksPath qa/hooks`. `commit-msg` checks the
  message format, `pre-commit` runs google-java-format on the staged Java files. Both need network
  access; without it, Checkstyle (`./mvnw … process-classes`) still catches format violations.
- Message format:

  ```text
  Closes #<issue> - <What the change does, imperative, sentence case>
  ```

  Several commits on a branch are fine: PRs are **squash-merged** with the PR title as subject.

- Never force-push `master` or `release/*`, never rewrite someone else's branch. Do not bump project
  versions (the release pipeline does) or the pinned `kadai-gmt` image (a bot does).

### Pull requests

- **Title** = the future squash commit subject: `Closes #<issue> - <Imperative summary>`,
  e.g. `Closes #2558 - Parse inlined SVG icons in an inert document`.
- One issue per PR. Unrelated findings go to "Noticed, not changed" or into a new issue.
- **Open the PR as a draft** and keep it a draft until it is done: CI green, no SonarCloud findings,
  no open questions, the docs PR (if needed) open and linked. Only then mark it ready for review.
- **Description:** write it **above** the `<!-- if needed please write above the given line -->`
  marker of [`.github/pull_request_template.md`](.github/pull_request_template.md), with these sections:
  - `## What`: the problem and the change, file by file where it helps,
  - `## Things worth a look`: risky spots and non-obvious decisions,
  - `## Verification`: the commands you ran and their results, and what you did **not** verify,
  - `## Noticed, not changed`: adjacent problems left for later.

  See [#2569](https://github.com/kadai-io/kadai/pull/2569) for an example.

- **Definition of Done:** tick only what is true:
  - the issue is linked and its status is `In review`,
  - the SonarCloud quality gate passes,
  - the link to the docs PR (see below), or why none is needed,
  - **release notes**, indented below the last checkbox, for anything users or operators must know:
    API changes, schema migrations, changed configuration or defaults, security fixes.
- CI is path-filtered (backend vs. `web/`). To run everything for a change that only touches
  `.github/workflows`, start the CI workflow manually with `full_run`.
- Agents never approve or merge PRs.

## Documentation

> [!IMPORTANT]
> **A change that affects the documentation is not done without a docs PR.**
> If your change alters anything described on [kadai.io](https://kadai.io/) – public API, SPIs,
> configuration properties, REST endpoints, database support, setup or getting-started steps,
> behaviour visible to users – you **must** also open a PR in
> [`kadai-io/kadai-doc`](https://github.com/kadai-io/kadai-doc) yourself and link it in the
> Definition of Done of the KADAI PR. Until that docs PR exists, the KADAI PR stays a draft.

For the docs PR:

- Change `docs/` (the current version) on `main`; `versioned_docs/` are released versions.
- Reference the KADAI issue: title `Closes kadai#<issue> - <Imperative summary>`, branch
  `task/kadai#<issue>-<kebab-summary>`.
- Link back to the KADAI PR in its description.

If no docs change is needed, say so in the Definition of Done.

Docs inside this repository (`README.md`, `web/README.md`, this file, `.run/` configurations) are
updated in the same PR as the change that makes them stale.

## Domain glossary

- **Task**: unit of work. `READY → CLAIMED → (READY_FOR_REVIEW → IN_REVIEW) → COMPLETED | CANCELLED | TERMINATED`.
  `COMPLETED` and `CANCELLED` can be reopened, `TERMINATED` is final (diagram in `README.md`).
- **Workbasket**: where tasks live and who is responsible for them (personal, group, topic). Access is
  controlled by permissions such as `READ`, `OPEN`, `APPEND`, `TRANSFER`, `DISTRIBUTE`, `EDITTASKS`.
- **Classification**: the type of a task, determines service level and priority.
- **Domain**: partition of workbaskets and classifications.
- **SPI**: extension points in `io.kadai.spi.*` (routing, priority, review required, pre-/post-processors,
  history).

## Gotchas

- Tests pick the database from the `DB` environment variable (`H2` by default, `POSTGRES`, `DB2`), see
  `DataSourceGenerator`. `docker-databases/prepare_db.sh POSTGRES` starts a long-running local
  database for IDE runs.
- DB2 uses the upper-case schema `KADAI`, PostgreSQL the lower-case `kadai`: do not hard-code either.
- `web/` is also a Maven artifact (`:kadai-web`) served by the backend, so
  `environment-information.json` is a production asset, not dev-only configuration.
- Dev-only credentials (`admin`) belong in `web/proxy.conf.mjs` and test configuration, never in
  anything that is bundled or shipped.
