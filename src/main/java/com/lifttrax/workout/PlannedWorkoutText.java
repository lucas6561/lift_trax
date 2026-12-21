package com.lifttrax.workout;

import com.lifttrax.db.Database;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/** Shared human-readable formatting for planned-workout display formats. */
public final class PlannedWorkoutText {
  private PlannedWorkoutText() {}

  public static String blockMeta(PlannedWorkoutFile.PlannedWorkoutBlock block) {
    List<String> parts = new ArrayList<>();
    parts.add(block.blockType().replace('_', ' '));
    if (block.rounds() != null) {
      parts.add(block.rounds() + " rounds");
    }
    if (block.medley() != null) {
      parts.add(block.medley().description());
    }
    if (block.warmup()) {
      parts.add("warm-up");
    }
    return join(parts);
  }

  public static String exerciseDetails(PlannedWorkoutFile.PlannedExercise exercise) {
    List<String> details = new ArrayList<>();
    if (exercise.loadBasis() != null) {
      details.add(exercise.loadBasis().replace('_', ' '));
    }
    if (exercise.perSide()) {
      details.add("distance per side");
    }
    if (exercise.region() != null && !exercise.region().isBlank()) {
      details.add(exercise.region());
    }
    if (exercise.type() != null && !exercise.type().isBlank()) {
      details.add(exercise.type());
    }
    if (!exercise.muscles().isEmpty()) {
      details.add(join(exercise.muscles()));
    }
    return join(details);
  }

  public static String targets(
      PlannedWorkoutFile.PlannedWorkoutBlock block, PlannedWorkoutFile.PlannedExercise exercise) {
    var sets = exercise.plannedSets();
    if (block.medley() == null) {
      return plannedSets(sets);
    }
    if (sets.size() == 1) {
      return "Every round · " + plannedSet(sets.get(0));
    }
    List<String> targets = new ArrayList<>();
    for (int i = 0; i < sets.size(); i++) {
      targets.add("Round " + (i + 1) + " · " + plannedSet(sets.get(i)));
    }
    return String.join(" / ", targets);
  }

  public static String plannedSets(List<PlannedWorkoutFile.PlannedSetTarget> sets) {
    if (sets.isEmpty()) {
      return "No planned set targets.";
    }
    List<String> groups = new ArrayList<>();
    int index = 0;
    while (index < sets.size()) {
      PlannedWorkoutFile.PlannedSetTarget target = sets.get(index);
      int count = 1;
      while (index + count < sets.size() && samePlannedTarget(target, sets.get(index + count))) {
        count++;
      }
      groups.add(plannedSet(target, count));
      index += count;
    }
    return join(groups);
  }

  public static String loadSuggestions(
      Database db, String liftName, List<PlannedWorkoutFile.PlannedSetTarget> sets) {
    if (db == null || sets.isEmpty()) {
      return "";
    }
    return loadSuggestions(sets, target -> suggestedWeight(db, liftName, target));
  }

  public static String loadSuggestions(
      PlannedWorkoutHistory.Snapshot history,
      String liftName,
      List<PlannedWorkoutFile.PlannedSetTarget> sets) {
    if (history == null || sets.isEmpty()) {
      return "";
    }
    return loadSuggestions(sets, target -> history.suggestedWeight(liftName, target));
  }

  public static List<String> loadErrors(
      PlannedWorkoutHistory.Snapshot history,
      String liftName,
      List<PlannedWorkoutFile.PlannedSetTarget> sets) {
    if (history == null || sets.isEmpty()) {
      return List.of();
    }
    Set<String> errors = new LinkedHashSet<>();
    for (PlannedWorkoutFile.PlannedSetTarget target : sets) {
      PlannedWorkoutHistory.WeightResolution resolution = history.resolveWeight(liftName, target);
      if (resolution.hasError()) {
        errors.add(resolution.error());
      }
    }
    return List.copyOf(errors);
  }

  private static String loadSuggestions(
      List<PlannedWorkoutFile.PlannedSetTarget> sets,
      Function<PlannedWorkoutFile.PlannedSetTarget, String> suggestion) {
    List<String> groups = new ArrayList<>();
    int index = 0;
    while (index < sets.size()) {
      PlannedWorkoutFile.PlannedSetTarget target = sets.get(index);
      int count = 1;
      while (index + count < sets.size() && samePlannedTarget(target, sets.get(index + count))) {
        count++;
      }
      String suggested = suggestion.apply(target);
      if (target.weight() == null && !suggested.isBlank()) {
        groups.add(count > 1 ? count + "x " + suggested : suggested);
      }
      index += count;
    }
    return join(groups);
  }

  public static String plannedSet(PlannedWorkoutFile.PlannedSetTarget target) {
    return plannedSet(target, 1);
  }

  private static String plannedSet(
      PlannedWorkoutFile.PlannedSetTarget target, int identicalSetCount) {
    List<String> parts = new ArrayList<>();
    StringBuilder prescription = new StringBuilder(plannedMetric(target, identicalSetCount));
    if (target.weight() != null) {
      prescription.append(" @ ").append(target.weight());
    }
    addPercent(prescription, target);
    addRpe(prescription, parts, target);
    parts.add(0, prescription.toString());
    addDecimal(parts, "cap RPE ", target.rpeCap());
    addResistance(parts, target.accommodatingResistance());
    addRest(parts, target.rest());
    addDeload(parts, target.deload());
    return String.join(" · ", parts);
  }

  private static void addPercent(
      StringBuilder prescription, PlannedWorkoutFile.PlannedSetTarget target) {
    if (target.percent() != null) {
      String percentOf =
          target.percentOf() == null || target.percentOf().isBlank()
              ? ""
              : " of " + target.percentOf();
      prescription.append(" @ ").append(target.percent()).append('%').append(percentOf);
    }
  }

  private static void addRpe(
      StringBuilder prescription, List<String> parts, PlannedWorkoutFile.PlannedSetTarget target) {
    if (target.rpe() == null) {
      return;
    }
    String rpe = "RPE " + decimal(target.rpe());
    if (target.weight() == null && target.percent() == null) {
      prescription.append(" @ ").append(rpe);
    } else {
      parts.add(rpe);
    }
  }

  private static void addDecimal(List<String> parts, String label, Float value) {
    if (value != null) {
      parts.add(label + decimal(value));
    }
  }

  private static String decimal(Float value) {
    if (value == Math.rint(value)) {
      return String.format(Locale.ROOT, "%.0f", value);
    }
    return String.format(Locale.ROOT, "%.1f", value);
  }

  private static void addResistance(List<String> parts, String resistance) {
    if (resistance != null && !resistance.isBlank() && !"STRAIGHT".equals(resistance)) {
      parts.add(resistance);
    }
  }

  private static void addRest(List<String> parts, PlannedWorkoutFile.RestRange plannedRest) {
    if (plannedRest != null) {
      parts.add(rest(plannedRest));
    }
  }

  private static void addDeload(List<String> parts, boolean deload) {
    if (deload) {
      parts.add("deload");
    }
  }

  public static String suggestedWeight(
      Database db, String liftName, PlannedWorkoutFile.PlannedSetTarget target) {
    try {
      String suggested = WorkoutHistoryFormatter.suggestedWeight(db, liftName, target);
      return suggested == null ? "" : suggested;
    } catch (Exception ignored) {
      // Load guidance should disappear, not break workout rendering.
      return "";
    }
  }

  private static boolean samePlannedTarget(
      PlannedWorkoutFile.PlannedSetTarget first, PlannedWorkoutFile.PlannedSetTarget second) {
    return Objects.equals(first.metricType(), second.metricType())
        && Objects.equals(first.reps(), second.reps())
        && Objects.equals(first.repsLeft(), second.repsLeft())
        && Objects.equals(first.repsRight(), second.repsRight())
        && Objects.equals(first.repsMin(), second.repsMin())
        && Objects.equals(first.repsMax(), second.repsMax())
        && Objects.equals(first.seconds(), second.seconds())
        && Objects.equals(first.distanceFeet(), second.distanceFeet())
        && Objects.equals(first.percent(), second.percent())
        && Objects.equals(first.percentOf(), second.percentOf())
        && Objects.equals(first.rpe(), second.rpe())
        && Objects.equals(first.rpeCap(), second.rpeCap())
        && Objects.equals(first.accommodatingResistance(), second.accommodatingResistance())
        && Objects.equals(first.rest(), second.rest())
        && Objects.equals(first.weight(), second.weight())
        && first.deload() == second.deload();
  }

  private static String plannedMetric(
      PlannedWorkoutFile.PlannedSetTarget target, int identicalSetCount) {
    if (identicalSetCount == 1) {
      return plannedMetric(target);
    }
    String prefix = identicalSetCount + "×";
    return switch (target.metricType()) {
      case "reps" ->
          target.reps() == null ? prefix + repRange(target) : prefix + target.reps() + " reps";
      case "reps_lr" -> prefix + target.repsLeft() + "L/" + target.repsRight() + "R reps";
      case "reps_range" -> prefix + repRange(target);
      case "time_seconds" -> prefix + target.seconds() + " sec";
      case "distance_feet" -> prefix + target.distanceFeet() + " ft";
      default -> prefix + "planned work";
    };
  }

  private static String plannedMetric(PlannedWorkoutFile.PlannedSetTarget target) {
    return switch (target.metricType()) {
      case "reps" -> target.reps() == null ? repRange(target) : target.reps() + " reps";
      case "reps_lr" -> target.repsLeft() + "L/" + target.repsRight() + "R reps";
      case "reps_range" -> repRange(target);
      case "time_seconds" -> target.seconds() + " sec";
      case "distance_feet" -> target.distanceFeet() + " ft";
      default -> "planned work";
    };
  }

  private static String repRange(PlannedWorkoutFile.PlannedSetTarget target) {
    if (target.repsMin() != null && target.repsMax() != null) {
      return target.repsMin() + "-" + target.repsMax() + " reps";
    }
    if (target.repsMin() != null) {
      return target.repsMin() + "+ reps";
    }
    if (target.repsMax() != null) {
      return "up to " + target.repsMax() + " reps";
    }
    return "reps";
  }

  private static String rest(PlannedWorkoutFile.RestRange rest) {
    int minimum = rest.minimumSeconds();
    int maximum = rest.maximumSeconds();
    if (minimum == maximum) {
      return "rest " + duration(minimum);
    }
    if (minimum % 60 == 0 && maximum % 60 == 0) {
      return "rest " + (minimum / 60) + "-" + (maximum / 60) + " min";
    }
    return "rest " + minimum + "-" + maximum + " sec";
  }

  private static String duration(int seconds) {
    if (seconds % 60 == 0) {
      return (seconds / 60) + " min";
    }
    return seconds + " sec";
  }

  private static String join(List<String> values) {
    return String.join(", ", values);
  }
}
