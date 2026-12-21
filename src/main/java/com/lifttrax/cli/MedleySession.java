package com.lifttrax.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifttrax.db.TrainingDataStore;
import com.lifttrax.db.WorkoutSubmissionReceipt;
import com.lifttrax.models.ExecutionSet;
import com.lifttrax.models.LiftExecution;
import com.lifttrax.workout.MedleyResult;
import com.lifttrax.workout.PlannedWorkoutFile;
import com.lifttrax.workout.PlannedWorkoutFile.*;
import com.lifttrax.workout.PlannedWorkoutJson;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Save the course, retry receipt and ordinary lift executions in one transaction. */
final class MedleySession {
  private static final ObjectMapper JSON =
      new ObjectMapper()
          .disable(com.fasterxml.jackson.databind.DeserializationFeature.ACCEPT_FLOAT_AS_INT);

  private MedleySession() {}

  static PlannedWorkoutSessionService.SaveSummary save(
      TrainingDataStore db,
      PlannedWorkoutFile plan,
      int week,
      PlannedWorkoutDay day,
      LocalDate date,
      JsonNode data,
      String id,
      String fingerprint)
      throws Exception {
    if (id.isBlank()) {
      throw new IllegalArgumentException("A submission ID is required for medleys");
    }
    var result = JSON.treeToValue(data, MedleyResult.class);
    if (!date.toString().equals(result.trainingDate())) {
      throw new IllegalArgumentException("Check the training date");
    }
    var block =
        day.blocks().stream()
            .filter(b -> b.order() == result.blockOrder() && b.medley() != null)
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown medley"));
    var completion =
        new CompletedWorkout(
            id, week, day.dayOfWeek(), Instant.now().toString(), List.of(), "", result);
    var snapshotDay =
        new PlannedWorkoutDay(day.dayOfWeek(), day.title(), List.of(block), day.notes());
    var snapshot =
        new PlannedWorkoutFile(
            PlannedWorkoutFile.LATEST_SCHEMA_VERSION,
            plan.metadata(),
            plan.source(),
            List.of(new PlannedWorkoutWeek(week, List.of(snapshotDay))),
            List.of(completion));
    List<TrainingDataStore.WorkoutExecution> entries = new ArrayList<>();
    List<PlannedWorkoutSessionService.LoggedExercise> logged = new ArrayList<>();
    int skipped = 0;
    for (var round : result.rounds()) {
      for (int i = 0; i < round.exercises().size(); i++) {
        var effort = round.exercises().get(i);
        if ("skipped".equals(effort.status())) {
          skipped++;
          continue;
        }
        entries.add(execution(date, block, round, i));
        logged.add(
            new PlannedWorkoutSessionService.LoggedExercise(
                effort.performedLift(),
                1,
                !effort.performedLift().equals(block.exercises().get(i).name())));
      }
    }
    db.saveWorkoutBlock(
        id,
        new WorkoutSubmissionReceipt(
            fingerprint, entries.size(), skipped, 0, PlannedWorkoutJson.writeString(snapshot)),
        entries);
    return new PlannedWorkoutSessionService.SaveSummary(List.copyOf(logged), skipped, 0);
  }

  private static TrainingDataStore.WorkoutExecution execution(
      LocalDate date, PlannedWorkoutBlock block, MedleyResult.Round round, int index) {
    var exercise = block.exercises().get(index);
    var effort = round.exercises().get(index);
    int number = round.roundNumber();
    var set =
        new ExecutionSet(
            effort.metric(exercise, number),
            effort.weight(),
            effort.rpe(),
            !effort.met(exercise, number));
    String note =
        "Medley · "
            + block.title()
            + " · round "
            + number
            + " · station "
            + (index + 1)
            + " · "
            + effort.status();
    if (exercise.perSide()) {
      note += " · " + effort.left() + " ft left / " + effort.right() + " ft right";
    }
    return new TrainingDataStore.WorkoutExecution(
        effort.performedLift(),
        new LiftExecution(
            null, date, List.of(set), block.warmup(), exercise.target(number).deload(), note));
  }
}
