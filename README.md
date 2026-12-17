# lift_trax

This repository now uses a **root-level Java/Gradle project layout**.

JavaScript behavior tests run as part of `qualityGate`. See
[JavaScript testing](docs/javascript-testing.md) for pinned setup, focused tests,
desktop/phone Chromium acceptance, coverage, and diagnostics, and
[JavaScript static analysis](docs/javascript-static-analysis.md) for the lint,
complexity, global, risky-construct, and duplicate-code policy.

## Everyday home app use on Windows

After home HTTPS setup, open your configured DuckDNS address on home Wi-Fi.
To **rebuild and restart that app after code changes**, run this from the
repository root in an ordinary PowerShell or Command Prompt window:

```powershell
.\https.bat -Action Restart
```

Both `Start` and `Restart` select the DuckDNS network app by default. The
loopback developer preview is available only when explicitly requested with
`-Mode Preview`.

Check whether it is running with:

```powershell
.\https.bat -Action Status
```

When automatic startup is installed, HTTPS starts after your Windows account
**signs in**, including after a reboot. Allow about a minute. Its entry is
**Task Scheduler → Task Scheduler Library → LiftTrax Home HTTPS**. It does not
appear in Task Manager's Startup apps list. Keep the PC awake and clients on the
home network.

**`gradlew.bat runWeb` starts a loopback-only HTTP server on port 8080. It does not
restart or update the DuckDNS HTTPS app.** Use `https.bat -Action Restart` for
normal home-app updates. That command rebuilds, checks database snapshots,
restarts HTTPS, and resumes automatic recovery. Refresh the browser afterward;
sign in again if prompted.

See [everyday HTTPS commands](docs/local-https.md#everyday-use-after-setup) and
the [full operation guide](docs/local-https.md#operation-renewal-and-rollback),
including how to stop the app and automatic recovery intentionally.

## Project structure

- `src/main/java` – application source code
- `src/test/java` – tests
- `build.gradle` / `settings.gradle` – Gradle project configuration
- `shared/postgres` - ordered Postgres application migrations
- `shared/sql` – legacy SQLite import/test schema assets
- `shared/programs` - program schema and example training program assets
- `shared/workouts` - generated workout schema and example planned workout assets
- `docs` - project documentation, including program schema authoring guidance

## Run

From the repository root:

```bash
./gradlew run --args='--user local-user'
```

All database-aware commands use the configured Postgres database. Set
`LIFTTRAX_HOSTED_JDBC_URL`, `LIFTTRAX_HOSTED_JDBC_USER`, and
`LIFTTRAX_HOSTED_JDBC_PASSWORD`, or place equivalent properties in the selected
configuration file. Do not commit a file containing credentials.

## Web UI

For the normal DuckDNS home app, use `https.bat -Action Restart` as described
above. The command below runs an HTTP development server on port 8080 that is
reachable only from the same PC; changes served there do not update an
already-running HTTPS app.

From the repository root:

```bash
./gradlew runWeb --args='8080'
```

- Arg 1: port (defaults to `8080`)
- Server bind address: `127.0.0.1`

Non-loopback binds are rejected unless a hosted edge deployment explicitly sets
`lifttrax.web.allowNonLoopback=true`. Do not use that opt-in for home-network
access; the supported LAN entry point is Caddy HTTPS on ports 443/80.

The hosted command has the same Postgres-only runtime behavior but selects the
ignored hosted configuration file:

```bash
./gradlew runHostedWeb --args='8080'
```

`runHostedWeb` reads `config/lifttrax-hosted.properties`, which is ignored by
Git so local database credentials do not get committed. Start from
`config/lifttrax-hosted.example.properties`, fill in the hosted JDBC settings,
then run the command above. Neither web command accepts a SQLite path.

## Java project notes

See `JAVA_PROJECT.md` for detailed package and feature documentation.

## Exercise catalog import

Use **Add Execution → Import exercise catalog file** to validate and preview a
standalone exercise-catalog JSON file, then confirm changes to your own catalog.
Source identities make reimports deterministic, and completed history retains
the exercise metadata captured when it was logged. See the
[catalog import guide](docs/exercise-catalog-import.md) for the schema, examples,
matching rules, and how this differs from program and workout imports.

## Program schema

The stable latest program schema is available at
`shared/programs/schema/program.schema.latest.json`. New program files should
use the latest supported version. Frozen numbered snapshots remain under
`shared/programs/schema/` so old files stay loadable. Example conjugate and
hypertrophy program files live in `shared/programs/examples/`. The v1 shape
guidance is in `docs/program-schema-v1.md`, and the compatibility policy is in
`docs/schema-versioning.md`.

## Training without a plan

Open **Train → Start without a plan** to build a single Work Along block.
Pick an enabled exercise, enter your sets, and use **Add exercise** as you go.
History, Load last, the plate calculator, and warm-up ramps are available on
each card. For a ramp, enter a working weight in pounds and reps, choose a bar,
and select **Calculate warm-ups**.

The builder needs JavaScript and keeps one unfinished block per account in
this browser. Resume it from Today or Train. **Submit workout** logs all the
exercises for the selected date in History without creating a saved plan.

## Workout file format

The stable latest generated workout format is available at
`shared/workouts/schema/workout.schema.latest.json`. New exports use the latest
supported version automatically. Frozen numbered snapshots remain under
`shared/workouts/schema/` so old workout files stay importable. Example planned
workout files live in `shared/workouts/examples/`, display/import guidance is
in `docs/workout-file-format-v1.md`, and the compatibility policy is in
`docs/schema-versioning.md`. If you want another AI tool to create an importable
workout JSON file, start with `docs/ai-workout-schema-guide.md`.

The Workout Waves and Import Workout tabs share the same planned-workout output
options: app preview, print view, Markdown download, and workout JSON download.
The print view uses a compact white layout with print-friendly page breaks.
After previewing an imported file, choose `Start This Day` for the workout you
want to train. The follow-along screen seeds planned set counts and exact
planned weights, accepts completed reps, left/right reps, seconds, distance,
weight, and RPE, and saves completed work
into normal execution history. Planned-set rest ranges appear in preview,
print, Markdown, and follow-along targets. Workout-file swap choices are
available when the matching lifts exist locally.

To record a failed attempt or a set that falls short of the prescribed load,
reps, or RPE target, check **Missed target** in Work Along or Add Execution.
Enter the actual weight and completed reps (including **0** if none were
completed), with actual RPE when useful. For a mix of successful sets and misses,
use **Individual set log** and mark only the affected sets. Misses stay visible
in history and can be corrected in Edit Execution; they do not establish best
lifts or raise suggested working weights. Use Notes for the reason or context.

Wave generation can still save markdown. To export a loadable planned workout
JSON file instead, use a `.json` output name:

```bash
./gradlew generateWave --args='4 planned-workout.json'
```

User-scoped local CLI commands read their default account from an optional,
machine-specific config. Copy
`config/lifttrax-local.override.example.properties` to
`config/lifttrax-local.override.properties` and set:

```properties
lifttrax.config.include=lifttrax-hosted.properties
lifttrax.cli.userId=your-username
```

The override file is ignored by Git and layered over
`config/lifttrax-local.properties`. The include reuses the JDBC URL, username,
and password from the existing ignored `config/lifttrax-hosted.properties`, so
credentials are not duplicated. The value can be a LiftTrax username or the
underlying authentication ID. Passing `--user <username-or-id>` or setting
`LIFTTRAX_CLI_USER_ID` still overrides the local default.

### More than one local user

Open `/auth/login` and choose **Create a local account** for each new user.
Choose a unique username, a password of at least one character, and an optional email. Each account has its own lifts,
execution history, and saved browser drafts. A new account starts with an empty
lift list; use **Add Execution → New Lift** to add exercises.

Users on separate phones or browser profiles can stay signed in at the same
time. In one shared browser profile, use **Sign Out**, then sign in with the
other username. Tabs share that sign-in; a form left open for the previous user
cannot save into the new account. Sign back into the original account to resume
its drafts. Refresh any pages left open before this update.

Local accounts require passwords. Existing users need a first password set by the
server owner with `./set-local-password.bat --user <username-or-account-id>`; the
command prompts for a hidden password and preserves the existing account and data.
It also resets forgotten passwords. Signed-in users can change passwords under
**Account**. Password changes sign out existing sessions. Use HTTPS and secure
cookies when accessing the server across a network. Local mode still uses the
configured Postgres database. See
[account authentication](docs/account-authentication.md).

For HTTPS on home Wi-Fi, use the [local HTTPS setup](docs/local-https.md).
It uses a DuckDNS hostname and public certificates with automatic renewal, so
phones need no certificate installation. Restart it with
`https.bat -Action Restart` after source changes. A loopback-only HTTP app on
port 8080 can remain available on the PC against the same database, but phones
and other LAN clients use only the HTTPS address.
Away-from-home access is future work in LT-0100.

### Export account data

Open **Account** and choose **Download my data** to download a versioned JSON
export containing the signed-in account's complete lift catalog, execution
history, and saved planned workouts. The route does not accept another account
identifier, and exports never include authentication IDs, emails, passwords,
tokens, or another user's records. See
[account data export and hosted recovery](docs/account-data-export-and-recovery.md)
for the format contract and operator recovery runbook.

## Database schema migrations

Runtime Postgres migrations live in `shared/postgres/migrations/`. LiftTrax
applies pending files in numeric filename order and records them in
`lifttrax_schema_migrations` before serving requests or running a database-aware
operator command.

To add a migration:

1. Add a file named `NNNN__short-description.sql` under
   `shared/postgres/migrations/`, using the next schema version.
2. Add the filename to `shared/postgres/migrations/index.txt`.
3. Add or update a Postgres-mode integration test for the changed schema.

Do not edit a migration after it has shipped. Add a new migration instead.

## Quality gate

Before considering a change shippable, run the single project quality gate from
the repository root:

```bash
./gradlew qualityGate
```

This checks Java formatting, runs Java PMD plus maintained-JavaScript
static/duplicate analysis, runs the test suite, and verifies at least 90%
instruction coverage across all production Java code.
GitHub Actions runs the same command for every pull request and push to `main`
and preserves the test, PMD, ESLint/CPD, JavaScript coverage, and JaCoCo reports.

PMD scans production Java for correctness, security, best-practice, style,
maintainability, concurrency, and selected file/string performance risks. It
also scans production and test sources for physical size, NCSS, cyclomatic,
NPath, and method-count growth. Thresholds and the zero-exception ratchet are
documented in `docs/source-size-and-complexity.md`; other intentional rule
exclusions remain documented in `config/pmd/ruleset.xml`.
Package responsibilities, test expectations, and ADR guidance are documented in
`docs/code-organization-and-quality.md`.

## Mutation testing

Core workout generation, planned-workout files, and active-workout input helpers
have focused PIT mutation-test targets. Run the ratcheted check locally from the
repository root:

```bash
./gradlew mutationGate
```

The target set includes `ConjugateWorkoutBuilder`, `WaveMarkdownWriter`,
the planned-workout JSON/export/text/schema-version boundary,
`PlannedWorkoutSessionService`, `WeightInputParser`, and
`ExecutionSetFormValues`. Renderer-heavy HTML classes remain outside PIT because
their large string/JavaScript output creates noisy mutations better protected by
focused renderer and browser tests. PIT writes repeatable HTML and XML reports
to `build/reports/pitest/`. The ratchet requires at least an 85 percent mutation
score and 90 percent mutated-class line coverage; surviving and uncovered
mutations remain the backlog for assertion tightening.

## Dump execution history

Dump every execution for the locally configured CLI user as JSON:

```bash
./gradlew --quiet run --args='--executions-only' > executions.json
```

`--from` and `--to` add optional inclusive `YYYY-MM-DD` bounds. Either bound
can be used alone; omitting both exports all execution dates:

```bash
./gradlew --quiet run --args='--executions-only --from 2026-01-01 --to 2026-03-31' > executions-q1.json
```

For output intended to be read directly, select the human format:

```bash
./gradlew run --args='--executions-only --format human'
```

JSON output is chronological and includes lift context, execution flags and
notes, plus every recorded set. Its versioned contract is
`shared/executions/schema/execution-dump.schema.v2.json`; use
`shared/executions/schema/execution-dump.schema.latest.json` when a consumer
should follow the newest format. See `docs/execution-dump-format.md` for the
field layout and metric variants. Use `--user <username-or-id>` to select a
different account for one invocation.

## Dump lifts only (no executions)

From the repository root:

```bash
./gradlew run --args='--lifts-only'
```

This uses the locally configured CLI user and prints lift/exercise metadata
(name, region, main lift type, muscles, notes) without execution history.
Disabled lifts are omitted by default. Include the entire catalog with:

```bash
./gradlew run --args='--lifts-only --include-disabled'
```

Use `--user <username-or-id>` to select a different account for one invocation.

## Database backups

LiftTrax can create a complete point-in-time SQLite `.db` artifact from the
configured Postgres database. This is an operator snapshot of every
LiftTrax-owned table and every user's rows. It is an operator recovery artifact;
the runtime continues to use Postgres. The supplied destination is a base filename;
the published file always includes its UTC creation date and time, for example
`lifttrax-snapshot-20260718-143522Z.db`.

Create a backup:

```bash
./gradlew postgresSqliteBackup --args='data/backups/lifttrax-snapshot.db'
```

The command refuses to overwrite the resulting timestamped destination. After
verifying the path, an operator can explicitly replace it:

```bash
./gradlew postgresSqliteBackup --args='data/backups/lifttrax-snapshot.db --confirm-overwrite'
```

The snapshot is read from one repeatable-read Postgres transaction, written to
a temporary SQLite file, validated by expected tables and per-table row counts,
then atomically published. Failed snapshots remove the temporary artifact.
Provider-level Postgres restoration remains an operator/provider procedure.
Provider expectations, off-provider snapshot checks, and the account/whole-
service recovery runbooks are documented in
[account data export and hosted recovery](docs/account-data-export-and-recovery.md).
