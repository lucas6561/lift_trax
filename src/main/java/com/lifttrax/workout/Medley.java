package com.lifttrax.workout;

import com.lifttrax.workout.PlannedWorkoutFile.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Ordered course. A station has one reusable target or one target per round. */
public record Medley(
    String scoring,
    Integer timeLimitSeconds,
    RestRange roundRest,
    int transitionRestSeconds,
    Float rpeCap) {
  public Medley {
    scoring = scoring == null ? "completion" : scoring;
    require(
        Set.of("completion", "fastest_round", "total_active", "max_work").contains(scoring),
        "Unknown medley scoring");
    require(timeLimitSeconds == null || timeLimitSeconds > 0, "Round time limit must be positive");
    require(
        !"max_work".equals(scoring) || timeLimitSeconds != null, "Maximum work needs a time limit");
    require(transitionRestSeconds >= 0, "Negative transition rest");
    checkRpe(rpeCap);
  }

  public String description() {
    List<String> parts = new ArrayList<>();
    parts.add("One station per exercise, targets in round order");
    parts.add(scoring.replace('_', ' '));
    if (timeLimitSeconds != null) {
      parts.add(timeLimitSeconds + " s limit");
    }
    if (roundRest != null) {
      parts.add(
          "Rest "
              + roundRest.minimumSeconds()
              + "–"
              + roundRest.maximumSeconds()
              + " s between rounds");
    }
    parts.add(
        transitionRestSeconds == 0
            ? "Direct transitions"
            : transitionRestSeconds + " s transitions");
    if (rpeCap != null) {
      parts.add("round RPE cap " + rpeCap);
    }
    return String.join(" · ", parts);
  }

  static void validateFile(
      int version, List<PlannedWorkoutWeek> weeks, List<CompletedWorkout> results) {
    for (var week : weeks) {
      for (var day : week.days()) {
        if (day.blocks().stream().anyMatch(block -> block.medley() != null)) {
          require(version >= 9, "Medleys require schemaVersion 9");
          require(
              day.blocks().stream().map(PlannedWorkoutBlock::order).distinct().count()
                  == day.blocks().size(),
              "Use unique block orders on medley days");
        }
      }
    }
    for (var result : results) {
      if (result.medley() != null) {
        var block = blockFor(weeks, result);
        result.medley().validate(block);
      }
    }
  }

  public static PlannedWorkoutBlock blockFor(
      List<PlannedWorkoutWeek> weeks, CompletedWorkout result) {
    return weeks.stream()
        .filter(week -> week.weekNumber() == result.weekNumber())
        .flatMap(week -> week.days().stream())
        .filter(day -> day.dayOfWeek().equals(result.dayOfWeek()))
        .flatMap(day -> day.blocks().stream())
        .filter(item -> item.order() == result.medley().blockOrder() && item.medley() != null)
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Missing planned medley"));
  }

  static void validateBlock(
      String type, Integer rounds, List<PlannedExercise> exercises, Medley rules) {
    require(
        "medley".equals(type) == (rules != null),
        "Use medley settings only and always with blockType medley");
    if (rules == null) {
      require(
          exercises.stream().noneMatch(e -> e.perSide() || e.loadBasis() != null),
          "Station options require a medley");
      return;
    }
    require(
        rounds != null && exercises.size() >= 2,
        "Medleys require rounds and at least two exercises");
    for (var e : exercises) {
      require(
          e.loadBasis() == null
              || Set.of("total", "per_hand", "per_implement").contains(e.loadBasis()),
          "Invalid load basis");
      require(
          e.plannedSets().size() == 1 || e.plannedSets().size() == rounds,
          "Supply one target or one per round");
      int number = 1;
      for (var set : e.plannedSets()) {
        require(
            set.setNumber() == null || set.setNumber() == number,
            "Number station targets in round order");
        number++;
        validateTarget(set, e.perSide());
      }
    }
  }

  private static void validateTarget(PlannedSetTarget s, boolean perSide) {
    require(!perSide || "distance_feet".equals(s.metricType()), "perSide requires distance");
    checkRpe(s.rpe());
    require(s.percent() == null || s.percent() > 0 && s.percent() <= 100, "Invalid percent");
    int count =
        (int)
            java.util.stream.Stream.of(
                    s.reps(),
                    s.repsLeft(),
                    s.repsRight(),
                    s.repsMin(),
                    s.repsMax(),
                    s.seconds(),
                    s.distanceFeet())
                .filter(java.util.Objects::nonNull)
                .count();
    boolean valid =
        switch (s.metricType()) {
          case "reps" -> positive(s.reps()) && count == 1;
          case "reps_lr" -> positive(s.repsLeft()) && positive(s.repsRight()) && count == 2;
          case "reps_range" ->
              positive(s.repsMin())
                  && positive(s.repsMax())
                  && s.repsMin() <= s.repsMax()
                  && count == 2;
          case "distance_feet" -> positive(s.distanceFeet()) && count == 1;
          case "time_seconds" -> positive(s.seconds()) && count == 1;
          default -> false;
        };
    require(valid, "Invalid medley target for " + s.metricType());
  }

  private static boolean positive(Integer value) {
    return value != null && value > 0;
  }

  static void checkRpe(Float value) {
    require(value == null || value >= 0 && value <= 10, "RPE must be 0–10");
  }

  static void require(boolean ok, String message) {
    if (!ok) {
      throw new IllegalArgumentException(message);
    }
  }
}
