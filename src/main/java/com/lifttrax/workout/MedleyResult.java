package com.lifttrax.workout;

import static com.lifttrax.workout.Medley.require;

import com.lifttrax.models.SetMetric;
import com.lifttrax.workout.PlannedWorkoutFile.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Immutable round log. Times are epoch milliseconds, splits are cumulative offsets. */
public record MedleyResult(int blockOrder, String trainingDate, List<Round> rounds) {
  public MedleyResult {
    trainingDate = LocalDate.parse(trainingDate).toString();
    rounds = List.copyOf(rounds);
    require(!rounds.isEmpty(), "Empty medley");
  }

  public record Round(
      int roundNumber,
      long startMs,
      long finishMs,
      long elapsedMs,
      long restBeforeMs,
      Float rpe,
      String notes,
      List<Effort> exercises,
      boolean complete) {
    public Round {
      require(
          startMs > 0 && finishMs >= startMs && elapsedMs > 0 && elapsedMs <= 86400000,
          "Invalid round timing");
      Medley.checkRpe(rpe);
      notes = Objects.requireNonNullElse(notes, "");
      exercises = List.copyOf(exercises);
    }

    boolean meets(PlannedWorkoutBlock block) {
      Integer cap = block.medley().timeLimitSeconds();
      boolean success = cap == null || elapsedMs <= cap * 1000L;
      require(
          exercises.size() == block.exercises().size(), "Record every station, including skips");
      long previous = 0;
      for (int index = 0; index < exercises.size(); index++) {
        Effort effort = exercises.get(index);
        if (effort.splitMs() != null) {
          require(
              effort.splitMs() > previous && effort.splitMs() <= elapsedMs, "Check split times");
          previous = effort.splitMs();
        }
        var exercise = block.exercises().get(index);
        effort.validate(exercise, roundNumber);
        if (!effort.met(exercise, roundNumber)) {
          success = false;
        }
      }
      return success;
    }
  }

  public record Effort(
      String performedLift,
      String status,
      String weight,
      int value,
      Integer left,
      Integer right,
      Float rpe,
      Long splitMs) {
    public Effort {
      require(performedLift != null && !performedLift.isBlank(), "Choose a lift");
      require(
          Set.of("complete", "partial", "skipped", "missed").contains(status),
          "Invalid station status");
      weight = Objects.requireNonNullElse(weight, "").trim();
      Medley.checkRpe(rpe);
      require(value >= 0 && nonNegative(left) && nonNegative(right), "Negative performance");
    }

    private static boolean nonNegative(Integer number) {
      return number == null || number >= 0;
    }

    void validate(PlannedExercise e, int round) {
      boolean paired = e.perSide() || "reps_lr".equals(e.target(round).metricType());
      require(
          paired ? left != null && right != null && value == 0 : left == null && right == null,
          "Invalid station measurements");
      long work = paired ? (long) left + right : value;
      require(work <= Integer.MAX_VALUE, "Measurement too large");
      if ("skipped".equals(status)) {
        require(work == 0, "Skipped station cannot contain work");
      }
      if ("complete".equals(status)) {
        require(work > 0, "Enter a result or mark missed");
      }
    }

    public SetMetric metric(PlannedExercise e, int round) {
      return switch (e.target(round).metricType()) {
        case "reps_lr" -> new SetMetric.RepsLr(left, right);
        case "distance_feet" -> new SetMetric.DistanceFeet(e.perSide() ? left + right : value);
        case "time_seconds" -> new SetMetric.TimeSecs(value);
        default -> new SetMetric.Reps(value);
      };
    }

    public boolean met(PlannedExercise e, int round) {
      return "complete".equals(status) && fraction(e, round) >= 1;
    }

    public double fraction(PlannedExercise e, int round) {
      if ("skipped".equals(status) || "missed".equals(status)) {
        return 0;
      }
      var s = e.target(round);
      return switch (s.metricType()) {
        case "reps_lr" -> pairedFraction(s.repsLeft(), s.repsRight());
        case "distance_feet" ->
            e.perSide()
                ? pairedFraction(s.distanceFeet(), s.distanceFeet())
                : ratio(value, s.distanceFeet());
        case "time_seconds" -> ratio(value, s.seconds());
        case "reps_range" -> ratio(value, s.repsMin());
        default -> ratio(value, s.reps());
      };
    }

    private double pairedFraction(int a, int b) {
      return (ratio(left, a) + ratio(right, b)) / 2;
    }

    private static double ratio(int actual, int target) {
      return Math.min(1, actual / (double) target);
    }

    public boolean prescribed(PlannedExercise e, int round) {
      var s = e.target(round);
      if (!performedLift.equals(e.name())
          || !Objects.equals(weight, Objects.requireNonNullElse(s.weight(), ""))) {
        return false;
      }
      return switch (s.metricType()) {
        case "reps_lr" -> left.equals(s.repsLeft()) && right.equals(s.repsRight());
        case "distance_feet" ->
            e.perSide()
                ? left.equals(s.distanceFeet()) && right.equals(s.distanceFeet())
                : value == s.distanceFeet();
        case "time_seconds" -> value == s.seconds();
        case "reps_range" -> value == s.repsMax();
        default -> value == s.reps();
      };
    }
  }

  public void validate(PlannedWorkoutBlock block) {
    require(rounds.size() == block.rounds(), "Confirm each round before submitting");
    long last = 0;
    int number = 1;
    for (var round : rounds) {
      require(round.roundNumber() == number++, "Invalid round order");
      require(
          round.startMs() >= last
              && round.restBeforeMs() == (last == 0 ? 0 : round.startMs() - last),
          "Invalid recovery time");
      require(
          round.meets(block) == round.complete(),
          "Round completion does not match the recorded work and cap");
      last = round.finishMs();
    }
  }
}
