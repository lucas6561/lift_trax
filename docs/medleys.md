# Strongman medleys

A medley is one ordered course in a planned workout. Its stations are real
catalog exercises. LiftTrax never creates a lift for the course.

## Try the examples

If needed, preview and import the [sample catalog](../shared/exercise-catalog/examples/medley-v1.json)
in a test account, or substitute exercises already in your library.
The weights in these files are examples only.

| Workout | What to check |
| --- | --- |
| [Carry and drag](../shared/workouts/examples/medley-distance-v9.json) | Six weeks, three rounds, two implements, separate hand weights and a rest range |
| [Grip gauntlet](../shared/workouts/examples/medley-mixed-v9.json) | Left/right reps, distance per side and a timed hold |
| [Moving medley](../shared/workouts/examples/medley-limited-v9.json) | Maximum work in 90 seconds |
| [Deadlift ladder](../shared/workouts/examples/medley-ladder-v9.json) | Different exact loads each round |
| [Completed carry and drag](../shared/workouts/examples/medley-completed-v9.json) | Two timed rounds with splits and a partial drag |

1. In Workouts, select the six-week file. Check App Preview, Print View
   and Save As Workout JSON. Use Save Workout to keep it in your library.
2. Open Load Workout and expand **Build or edit a medley**. Select a day.
   Copy a block to another scheduled day, duplicate it, reorder exercises or choose **Edit each round**.
   Preview the new workout and save it under a new name. This makes a
   reusable copy. The original and previous results are unchanged. You can
   also start with a blank one-day workout in Workouts.
3. Open Work Along, choose the week and day and start training. Review all
   stations. Select a countdown and press **Start Round**. Reload the page
   during the round, or navigate away and resume on the same device.
   Confirm that elapsed time includes the interruption. Try a split or
   leave the phone untouched until **Finish Round**.
4. Watch the rest clock while reviewing the round. Confirm the targets
   directly or expand a station to change its result. Use a zero for a miss
   with no work. Mark a shortened carry partial and enter actual feet.
   Correct elapsed seconds and any splits as needed. Enter RPE or notes.
   Confirm the round. Use **Edit round** to correct earlier rounds before
   submitting the block. The summary shows completed rounds, fastest and
   average completed times, active time and wall time.
5. Submit the block, finish the workout and open History. Expand the date
   and title to see results and download the completed block. Check the
   ordinary lift history too. Repeat in week two and compare matching
   courses. Try a lighter load or partial station to verify PR exclusion.

## Contract and timing

Use [workout v9](../shared/workouts/schema/workout.schema.v9.json) and the
[AI guide](ai-workout-schema-guide.md). The day has unique block orders.
An exercise's position identifies a station even when names repeat.
A single planned set repeats. A list the length of `rounds` supplies one
target per round. If present, set numbers start at one and follow array
order. Rest and transition units are seconds. Training is always timed,
including completion-only scoring. Transition time is guidance within
the active round. Rest starts when Finish Round is pressed.

The timer uses wall-clock timestamps, including a future start during
countdown. A screen wake lock is best effort. Work Along requires
JavaScript for medleys. Timer, review and confirmed rounds share the
account-scoped device draft until block submission. Resume needs access
to the server and the same browser storage. Corrections replace
`elapsedMs` without moving measured start and finish times. Manual entry
uses entry time as finish and estimates start from elapsed time, bounded
by the previous finish. Actual rest is the gap between rounds.
Wall time spans first start through last finish. Active time includes
partial rounds. For an over-limit finish, enter work done by the cap and
correct elapsed time to the cap, or the over-limit round remains incomplete.

The server validates the course and completion flag. Each submitted medley
has one completed-workout entry with `completionId` (session and block key),
week, day, and a `medley` object containing block order, training date and
ordered rounds. Its ordinary `exercises` array stays empty to avoid counting
results twice. Start and finish are Unix milliseconds. Split values are
cumulative milliseconds since the round start. Each effort uses the planned
station's metric. For paired results, `value` is zero and `left` and `right`
hold actual measurements. Ordinary history stores the sum of paired
distances in feet and retains the side breakdown in notes.
A skipped station has zero work and no execution. A missed or partial
station creates a single missed-target set.

## Scoring

- `completion` counts rounds that meet all work targets within any cap.
- `fastest_round` uses the shortest completed round.
- `total_active` scores the sum only after all rounds are complete.
- `max_work` requires a time limit. Each station is worth one point.
  A partial station earns the fraction of its target achieved, capped at one.
  For paired targets the two side fractions are averaged. Misses, skips
  and over-limit rounds earn zero. A rep range uses its minimum for completion.

History compares complete, unmodified courses. Time records require a
strict improvement over a prior matching result, with the same title,
round count, rules, ordered catalog identities, load basis, side handling,
prescriptions and actual work. Load strings must match exactly. For a rep
range the comparison uses the upper target. Changes and incomplete efforts
remain visible. Substitutions and load adjustments can count as completed
work but cannot earn a time record. The first matching result sets a baseline.

## Storage and exports

Postgres migration [0013](../shared/postgres/migrations/0013__medley-results.sql)
adds nullable snapshot and link columns to the profile's submission receipt.
The existing transaction claims the retry key, inserts each performed lift
and stores its generated IDs. Retrying the same payload returns the receipt.
The SQLite snapshot service copies both columns. Existing restore procedures
require a matching schema version. A completed course is an immutable record
of the submission. Later edits to independent execution rows or library
plans do not recalculate that snapshot.

Account and execution JSON v3 include `medleys`. Each element contains a
v9 `document` with just the submitted day and block and a `links` array of
execution and catalog IDs in round then station order, omitting skips.
Date filters use training date. Count the normal executions once. Use
snapshots to analyze context, splits and recovery. Importing a completed
file previews the supplied results without inserting historical executions.
