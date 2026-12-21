# JSON Schema Versioning

LiftTrax keeps published program and planned-workout JSON formats loadable after
new versions ship. New files should always use the latest schema snapshot.

## Current Versions

| Contract | Latest version | Supported versions |
| --- | --- | --- |
| Program schema | `3` | `1`, `2`, `3` |
| Planned workout format | `9` | `1` through `9` |
| Exercise catalog import | `1` | `1` |
| Account export | `3` | Frozen v1 and v2, new exports use v3 |
| Execution dump | `3` | Frozen v1 and v2, new exports use v3 |

Planned-workout version `3` keeps the version `2` payload shape but tightens
new planned-set intensity authoring: a set can specify `percent` or `rpe`, but
not both. Versions `1` and `2` remain loadable for already-generated workout
files that may contain both fields.

Planned-workout version `4` adds an optional machine-readable `rest` range to
each planned set. The range uses inclusive `minimumSeconds` and
`maximumSeconds` values; LiftTrax also requires the maximum to be greater than
or equal to the minimum. Versions `1` through `3` remain loadable without rest
guidance.

Planned-workout version `5` adds optional `rpeCap` and `percentOf` load
guidance. `rpeCap` can accompany a percentage target without changing `rpe`
from its existing role as the prescribed intensity mode. `percentOf` names the
exercise whose max or history supplies the percentage base. Versions `1`
through `4` remain loadable without these fields.

Planned-workout version `6` makes the `percentOf` relationship explicit in the
contract: a non-null value must be a nonblank lift name and must accompany
`percent`. Null or omitted `percentOf` continues to mean the exercise being
performed. Versions `1` through `5` remain loadable unchanged.

Planned-workout version `7` adds optional exact `weight` prescriptions to
planned sets. A weight uses the same text syntax as execution logging and is
mutually exclusive with `percent`, `percentOf`, `rpe`, and `rpeCap`. This keeps
one unambiguous load mode while preserving the exact value and unit. Versions
`1` through `6` remain loadable unchanged.

Planned-workout version `8` allows an exact weight with an RPE cap.
Version `9` adds the [medley block and round results](medleys.md). Versions
1 through 8 still use their original readers. The program contract stays
at v3. Account and execution exports independently advance to v3 to add
medley snapshots and links to executions.

Program schema version `3` adds the same optional `percentOf` field to fixed set
schemes and progression steps. It may accompany `percent`, `percentMin`, or
`percentMax`; omitting it keeps same-exercise percentage behavior. Program
versions `1` and `2` remain supported without migration.

## Numbered Snapshots and Latest Entrypoints

Numbered schema files are frozen compatibility snapshots. For example,
`shared/workouts/schema/workout.schema.v2.json` describes planned-workout
version `2` forever, even after a newer version ships. Do not use numbered
schema paths in public AI prompts or long-lived external instructions unless
the instruction intentionally targets that exact version.

Stable latest entrypoints are copies of the currently latest numbered snapshot:

- `shared/programs/schema/program.schema.latest.json`
- `shared/workouts/schema/workout.schema.latest.json`
- `shared/exercise-catalog/schema/exercise-catalog.schema.latest.json`
- `shared/account-export/schema/account-export.schema.latest.json`
- `shared/executions/schema/execution-dump.schema.latest.json`

Use these stable latest paths for public guidance, including raw GitHub links.
Guard tests compare each latest entrypoint with the latest version registered in
`ProgramSchemaVersions` and `PlannedWorkoutSchemaVersions`, so advancing the
catalog without refreshing the latest files fails loudly.

## Rules

1. Never edit a published schema snapshot after it ships.
2. Add a new numbered schema file for a contract change.
3. Keep readers or validators registered for every supported older version.
4. Make creation and export paths use the latest registered version.
5. Add fixtures that prove older versions still load and new files use latest.
6. Refresh the matching `*.latest.json` entrypoint when a new latest version is
   registered.

Program schema snapshots live under `shared/programs/schema/`. Planned-workout
snapshots live under `shared/workouts/schema/`.

In Java, `ProgramSchemaVersions` and `PlannedWorkoutSchemaVersions` are the
authoritative catalogs. `ProgramSchemaValidator` dispatches validation by
program schema version. `PlannedWorkoutJson` dispatches workout imports by
planned-workout schema version, and `PlannedWorkoutExporter` always writes the
latest version.

## Updating Latest During a Release

When a schema version advances:

1. Add the new numbered schema snapshot.
2. Register the new version in the appropriate schema catalog.
3. Copy the new numbered schema payload to the matching `*.latest.json` file.
4. Update this document's current-version table.
5. Run `./gradlew.bat qualityGate` before publishing links or release notes.
