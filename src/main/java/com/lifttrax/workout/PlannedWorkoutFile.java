package com.lifttrax.workout;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Versioned planned-workout file that can be exported, imported, and displayed. */
public record PlannedWorkoutFile(
    int schemaVersion,
    PlannedWorkoutMetadata metadata,
    PlannedWorkoutSource source,
    List<PlannedWorkoutWeek> weeks,
    List<CompletedWorkout> completedWorkouts) {
  public static final int LATEST_SCHEMA_VERSION = PlannedWorkoutSchemaVersions.latest();

  public PlannedWorkoutFile {
    if (!PlannedWorkoutSchemaVersions.supports(schemaVersion)) {
      throw new IllegalArgumentException(
          PlannedWorkoutSchemaVersions.unsupportedVersionMessage(schemaVersion));
    }
    metadata = Objects.requireNonNull(metadata, "metadata is required");
    source = Objects.requireNonNull(source, "source is required");
    weeks = copyRequired(weeks, "weeks");
    completedWorkouts = copyOptional(completedWorkouts);
    if (schemaVersion >= 3) {
      validateSingleIntensityMode(weeks);
    }
    validateRestRangeVersion(schemaVersion, weeks);
    validateLoadGuidanceVersion(schemaVersion, weeks);
    validatePlannedWeight(schemaVersion, weeks);
    validateLoadReference(schemaVersion, weeks);
    Medley.validateFile(schemaVersion, weeks, completedWorkouts);
  }

  public record PlannedWorkoutMetadata(
      String name, String description, int totalWeeks, List<String> tags) {
    public PlannedWorkoutMetadata {
      name = requiredText(name, "metadata.name");
      description = optionalText(description);
      if (totalWeeks < 1) {
        throw new IllegalArgumentException("metadata.totalWeeks must be greater than 0");
      }
      tags = copyOptional(tags);
    }
  }

  public record PlannedWorkoutSource(
      String kind,
      String generator,
      String programName,
      Integer programSchemaVersion,
      String generatedAt) {
    public PlannedWorkoutSource {
      kind = requiredText(kind, "source.kind");
      generator = requiredText(generator, "source.generator");
      programName = requiredText(programName, "source.programName");
      generatedAt = requiredText(generatedAt, "source.generatedAt");
      if (programSchemaVersion != null && programSchemaVersion < 1) {
        throw new IllegalArgumentException("source.programSchemaVersion must be positive");
      }
    }
  }

  public record PlannedWorkoutWeek(int weekNumber, List<PlannedWorkoutDay> days) {
    public PlannedWorkoutWeek {
      if (weekNumber < 1) {
        throw new IllegalArgumentException("weekNumber must be greater than 0");
      }
      days = copyRequired(days, "weeks[" + weekNumber + "].days");
    }
  }

  public record PlannedWorkoutDay(
      String dayOfWeek, String title, List<PlannedWorkoutBlock> blocks, List<String> notes) {
    public PlannedWorkoutDay {
      dayOfWeek = requiredText(dayOfWeek, "day.dayOfWeek");
      title = requiredText(title, "day.title");
      blocks = copyRequired(blocks, "day.blocks");
      notes = copyOptional(notes);
    }
  }

  public record PlannedWorkoutBlock(
      int order,
      String title,
      String blockType,
      Integer rounds,
      boolean warmup,
      List<PlannedExercise> exercises,
      List<String> notes,
      @JsonInclude(JsonInclude.Include.NON_NULL) Medley medley) {
    public PlannedWorkoutBlock(
        int order,
        String title,
        String blockType,
        Integer rounds,
        boolean warmup,
        List<PlannedExercise> exercises,
        List<String> notes) {
      this(order, title, blockType, rounds, warmup, exercises, notes, null);
    }

    public PlannedWorkoutBlock {
      if (order < 1) {
        throw new IllegalArgumentException("block.order must be greater than 0");
      }
      title = requiredText(title, "block.title");
      blockType = requiredText(blockType, "block.blockType");
      if (rounds != null && rounds < 1) {
        throw new IllegalArgumentException("block.rounds must be positive when present");
      }
      exercises = copyRequired(exercises, "block.exercises");
      Medley.validateBlock(blockType, rounds, exercises, medley);
      notes = copyOptional(notes);
    }
  }

  public record PlannedExercise(
      String name,
      String region,
      String type,
      List<String> muscles,
      List<PlannedSetTarget> plannedSets,
      String notes,
      List<String> substitutionOptions,
      @JsonInclude(JsonInclude.Include.NON_NULL) String loadBasis,
      @JsonInclude(JsonInclude.Include.NON_DEFAULT) boolean perSide) {
    public PlannedExercise(
        String name,
        String region,
        String type,
        List<String> muscles,
        List<PlannedSetTarget> plannedSets,
        String notes,
        List<String> substitutionOptions) {
      this(name, region, type, muscles, plannedSets, notes, substitutionOptions, null, false);
    }

    public PlannedSetTarget target(int round) {
      return plannedSets.get(plannedSets.size() == 1 ? 0 : round - 1);
    }

    public PlannedExercise {
      name = requiredText(name, "exercise.name");
      muscles = copyOptional(muscles);
      plannedSets = copyOptional(plannedSets);
      notes = optionalText(notes);
      substitutionOptions = copyOptional(substitutionOptions);
    }
  }

  public record PlannedSetTarget(
      Integer setNumber,
      String metricType,
      Integer reps,
      Integer repsLeft,
      Integer repsRight,
      Integer repsMin,
      Integer repsMax,
      Integer seconds,
      Integer distanceFeet,
      Integer percent,
      @JsonInclude(JsonInclude.Include.NON_NULL) String percentOf,
      Float rpe,
      @JsonInclude(JsonInclude.Include.NON_NULL) Float rpeCap,
      String accommodatingResistance,
      @JsonInclude(JsonInclude.Include.NON_NULL) RestRange rest,
      @JsonInclude(JsonInclude.Include.NON_NULL) String weight,
      boolean deload) {
    public PlannedSetTarget(
        Integer setNumber,
        String metricType,
        Integer reps,
        Integer repsLeft,
        Integer repsRight,
        Integer repsMin,
        Integer repsMax,
        Integer seconds,
        Integer distanceFeet,
        Integer percent,
        Float rpe,
        String accommodatingResistance,
        boolean deload) {
      this(
          setNumber,
          metricType,
          reps,
          repsLeft,
          repsRight,
          repsMin,
          repsMax,
          seconds,
          distanceFeet,
          percent,
          null,
          rpe,
          null,
          accommodatingResistance,
          null,
          null,
          deload);
    }

    public PlannedSetTarget(
        Integer setNumber,
        String metricType,
        Integer reps,
        Integer repsLeft,
        Integer repsRight,
        Integer repsMin,
        Integer repsMax,
        Integer seconds,
        Integer distanceFeet,
        Integer percent,
        Float rpe,
        String accommodatingResistance,
        RestRange rest,
        boolean deload) {
      this(
          setNumber,
          metricType,
          reps,
          repsLeft,
          repsRight,
          repsMin,
          repsMax,
          seconds,
          distanceFeet,
          percent,
          null,
          rpe,
          null,
          accommodatingResistance,
          rest,
          null,
          deload);
    }

    /** Preserves the published v5/v6 Java constructor while v7 adds the weight component. */
    @SuppressWarnings("PMD.ExcessiveParameterList")
    public PlannedSetTarget(
        Integer setNumber,
        String metricType,
        Integer reps,
        Integer repsLeft,
        Integer repsRight,
        Integer repsMin,
        Integer repsMax,
        Integer seconds,
        Integer distanceFeet,
        Integer percent,
        String percentOf,
        Float rpe,
        Float rpeCap,
        String accommodatingResistance,
        RestRange rest,
        boolean deload) {
      this(
          setNumber,
          metricType,
          reps,
          repsLeft,
          repsRight,
          repsMin,
          repsMax,
          seconds,
          distanceFeet,
          percent,
          percentOf,
          rpe,
          rpeCap,
          accommodatingResistance,
          rest,
          null,
          deload);
    }

    public PlannedSetTarget {
      metricType = requiredText(metricType, "plannedSet.metricType");
      metricType = normalizeMetricType(metricType);
      if ("reps".equals(metricType) && reps == null && repsMin != null && repsMax != null) {
        metricType = "reps_range";
      }
      if (setNumber != null && setNumber < 1) {
        throw new IllegalArgumentException("plannedSet.setNumber must be positive when present");
      }
      if (rpeCap != null && (rpeCap < 0.0f || rpeCap > 10.0f)) {
        throw new IllegalArgumentException("plannedSet.rpeCap must be between 0 and 10");
      }
      if (weight != null && (weight.isBlank() || "none".equalsIgnoreCase(weight.trim()))) {
        throw new IllegalArgumentException(
            "plannedSet.weight must be a non-empty logged weight such as 225 lb or 100 kg");
      }
    }

    public String loadReference(String exerciseName) {
      return percentOf == null || percentOf.isBlank() ? exerciseName : percentOf;
    }
  }

  public record RestRange(Integer minimumSeconds, Integer maximumSeconds) {
    public RestRange {
      if (minimumSeconds == null) {
        throw new IllegalArgumentException("plannedSet.rest.minimumSeconds is required");
      }
      if (maximumSeconds == null) {
        throw new IllegalArgumentException("plannedSet.rest.maximumSeconds is required");
      }
      if (minimumSeconds < 0) {
        throw new IllegalArgumentException("plannedSet.rest.minimumSeconds cannot be negative");
      }
      if (maximumSeconds < minimumSeconds) {
        throw new IllegalArgumentException(
            "plannedSet.rest.maximumSeconds must be greater than or equal to minimumSeconds");
      }
    }
  }

  public record CompletedWorkout(
      String completionId,
      int weekNumber,
      String dayOfWeek,
      String completedAt,
      List<CompletedExerciseResult> exercises,
      String notes,
      @JsonInclude(JsonInclude.Include.NON_NULL) MedleyResult medley) {
    public CompletedWorkout(
        String completionId,
        int weekNumber,
        String dayOfWeek,
        String completedAt,
        List<CompletedExerciseResult> exercises,
        String notes) {
      this(completionId, weekNumber, dayOfWeek, completedAt, exercises, notes, null);
    }

    public CompletedWorkout {
      completionId = requiredText(completionId, "completedWorkout.completionId");
      if (weekNumber < 1) {
        throw new IllegalArgumentException("completedWorkout.weekNumber must be greater than 0");
      }
      dayOfWeek = requiredText(dayOfWeek, "completedWorkout.dayOfWeek");
      completedAt = requiredText(completedAt, "completedWorkout.completedAt");
      exercises = copyOptional(exercises);
      notes = optionalText(notes);
    }
  }

  public record CompletedExerciseResult(String name, List<CompletedSetResult> sets, String notes) {
    public CompletedExerciseResult {
      name = requiredText(name, "completedExercise.name");
      sets = copyOptional(sets);
      notes = optionalText(notes);
    }
  }

  public record CompletedSetResult(
      int setNumber, String result, String weight, Float rpe, String notes) {
    public CompletedSetResult {
      if (setNumber < 1) {
        throw new IllegalArgumentException("completedSet.setNumber must be greater than 0");
      }
      result = requiredText(result, "completedSet.result");
      weight = optionalText(weight);
      notes = optionalText(notes);
    }
  }

  private static String requiredText(String value, String field) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(field + " is required");
    }
    return value.trim();
  }

  private static String normalizeMetricType(String value) {
    String normalized = value.trim().replace('-', '_');
    String lower = normalized.toLowerCase(Locale.ROOT);
    return switch (lower) {
      case "repslr", "reps_lr" -> "reps_lr";
      case "repsrange", "reps_range" -> "reps_range";
      case "timesecs", "time_seconds" -> "time_seconds";
      case "distancefeet", "distance_feet" -> "distance_feet";
      default -> lower;
    };
  }

  private static String optionalText(String value) {
    return value == null ? "" : value;
  }

  private static <T> List<T> copyRequired(List<T> values, String field) {
    if (values == null || values.isEmpty()) {
      throw new IllegalArgumentException(field + " must contain at least one item");
    }
    return List.copyOf(values);
  }

  private static <T> List<T> copyOptional(List<T> values) {
    if (values == null || values.isEmpty()) {
      return List.of();
    }
    return List.copyOf(values);
  }

  static void validateSingleIntensityMode(List<PlannedWorkoutWeek> weeks) {
    for (PlannedWorkoutWeek week : weeks) {
      for (PlannedWorkoutDay day : week.days()) {
        for (PlannedWorkoutBlock block : day.blocks()) {
          for (PlannedExercise exercise : block.exercises()) {
            for (PlannedSetTarget set : exercise.plannedSets()) {
              if (set.percent() != null && set.rpe() != null) {
                throw new IllegalArgumentException(
                    "plannedSet cannot set both percent and rpe in schemaVersion 3 or later");
              }
            }
          }
        }
      }
    }
  }

  static void validateRestRangeVersion(int schemaVersion, List<PlannedWorkoutWeek> weeks) {
    if (schemaVersion >= 4) {
      return;
    }
    for (PlannedWorkoutWeek week : weeks) {
      for (PlannedWorkoutDay day : week.days()) {
        for (PlannedWorkoutBlock block : day.blocks()) {
          for (PlannedExercise exercise : block.exercises()) {
            for (PlannedSetTarget set : exercise.plannedSets()) {
              if (set.rest() != null) {
                throw new IllegalArgumentException(
                    "plannedSet.rest requires workout schemaVersion 4 or later");
              }
            }
          }
        }
      }
    }
  }

  static void validateLoadGuidanceVersion(int schemaVersion, List<PlannedWorkoutWeek> weeks) {
    if (schemaVersion >= 5) {
      return;
    }
    for (PlannedWorkoutWeek week : weeks) {
      for (PlannedWorkoutDay day : week.days()) {
        for (PlannedWorkoutBlock block : day.blocks()) {
          for (PlannedExercise exercise : block.exercises()) {
            for (PlannedSetTarget set : exercise.plannedSets()) {
              if (set.percentOf() != null || set.rpeCap() != null) {
                throw new IllegalArgumentException(
                    "plannedSet.percentOf and plannedSet.rpeCap require workout schemaVersion 5 or later");
              }
            }
          }
        }
      }
    }
  }

  static void validateLoadReference(int schemaVersion, List<PlannedWorkoutWeek> weeks) {
    if (schemaVersion < 6) {
      return;
    }
    for (PlannedWorkoutWeek week : weeks) {
      for (PlannedWorkoutDay day : week.days()) {
        for (PlannedWorkoutBlock block : day.blocks()) {
          for (PlannedExercise exercise : block.exercises()) {
            for (PlannedSetTarget set : exercise.plannedSets()) {
              if (set.percentOf() == null) {
                continue;
              }
              if (set.percentOf().isBlank()) {
                throw new IllegalArgumentException(
                    "plannedSet.percentOf must name a lift when present");
              }
              if (set.percent() == null) {
                throw new IllegalArgumentException(
                    "plannedSet.percentOf requires plannedSet.percent");
              }
            }
          }
        }
      }
    }
  }

  static void validatePlannedWeight(int schemaVersion, List<PlannedWorkoutWeek> weeks) {
    weeks.stream()
        .flatMap(week -> week.days().stream())
        .flatMap(day -> day.blocks().stream())
        .flatMap(block -> block.exercises().stream())
        .flatMap(exercise -> exercise.plannedSets().stream())
        .forEach(set -> validatePlannedWeight(schemaVersion, set));
  }

  private static void validatePlannedWeight(int schemaVersion, PlannedSetTarget set) {
    if (set.weight() == null) {
      return;
    }
    if (schemaVersion < 7) {
      throw new IllegalArgumentException(
          "plannedSet.weight requires workout schemaVersion 7 or later");
    }
    if (set.percent() != null || set.percentOf() != null) {
      throw new IllegalArgumentException(
          "plannedSet.weight cannot be combined with percent or percentOf");
    }
    if (set.rpe() != null) {
      throw new IllegalArgumentException("plannedSet.weight cannot be combined with rpe");
    }
    if (set.rpeCap() != null && schemaVersion < 8) {
      throw new IllegalArgumentException(
          "plannedSet.weight with rpeCap requires workout schemaVersion 8 or later");
    }
  }
}
