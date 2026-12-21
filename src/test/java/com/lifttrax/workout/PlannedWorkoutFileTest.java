package com.lifttrax.workout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lifttrax.models.ExecutionSet;
import com.lifttrax.models.LiftExecution;
import com.lifttrax.models.SetMetric;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlannedWorkoutFileTest {
  private static final ObjectMapper JSON = new ObjectMapper();

  @Test
  void formatsBlockAndExerciseMetadataForDisplay() {
    PlannedWorkoutFile.PlannedExercise exercise =
        new PlannedWorkoutFile.PlannedExercise(
            "Back Squat", "LOWER", "SQUAT", List.of("QUADS", "GLUTES"), List.of(), null, List.of());
    PlannedWorkoutFile.PlannedExercise minimalExercise =
        new PlannedWorkoutFile.PlannedExercise(
            "Farmer Carry", "", null, List.of(), List.of(), null, List.of());
    PlannedWorkoutFile.PlannedWorkoutBlock block =
        new PlannedWorkoutFile.PlannedWorkoutBlock(
            1, "Main work", "max_effort", 3, true, List.of(exercise), List.of());

    assertEquals("max effort, 3 rounds, warm-up", PlannedWorkoutText.blockMeta(block));
    assertEquals("LOWER, SQUAT, QUADS, GLUTES", PlannedWorkoutText.exerciseDetails(exercise));
    assertEquals("", PlannedWorkoutText.exerciseDetails(minimalExercise));
  }

  @Test
  void exportsGeneratedWaveToPlannedWorkoutFile() throws Exception {
    ConjugateWorkoutBuilderTest.FakeDb db = ConjugateWorkoutBuilderTest.FakeDb.withSeedData();
    var wave = new ConjugateWorkoutBuilder().getWave(1, db);

    PlannedWorkoutFile workoutFile =
        PlannedWorkoutExporter.fromWave(
            "Conjugate Wave", "conjugate", "2026-05-29T00:00:00Z", wave);

    assertEquals(PlannedWorkoutSchemaVersions.latest(), workoutFile.schemaVersion());
    assertEquals("Conjugate Wave Planned Workouts", workoutFile.metadata().name());
    assertEquals("wave-generation", workoutFile.source().kind());
    assertEquals(1, workoutFile.weeks().size());

    PlannedWorkoutFile.PlannedWorkoutWeek week = workoutFile.weeks().get(0);
    assertEquals(1, week.weekNumber());
    assertEquals("MONDAY", week.days().get(0).dayOfWeek());
    assertEquals("THURSDAY", week.days().get(2).dayOfWeek());

    PlannedWorkoutFile.PlannedWorkoutBlock maxEffort = week.days().get(0).blocks().get(1);
    assertEquals("max_effort", maxEffort.blockType());
    assertFalse(maxEffort.exercises().get(0).name().isBlank());
    assertEquals(1, maxEffort.exercises().get(0).plannedSets().get(0).reps());

    PlannedWorkoutFile.PlannedWorkoutBlock dynamic = week.days().get(2).blocks().get(1);
    assertEquals("dynamic_effort", dynamic.blockType());
    assertEquals(6, dynamic.exercises().get(0).plannedSets().size());
    assertEquals(60, dynamic.exercises().get(0).plannedSets().get(0).percent());
  }

  @Test
  void plannedWorkoutJsonRoundTripsTypedFiles() throws Exception {
    ConjugateWorkoutBuilderTest.FakeDb db = ConjugateWorkoutBuilderTest.FakeDb.withSeedData();
    var wave = new HypertrophyWorkoutBuilder().getWave(1, db);
    PlannedWorkoutFile workoutFile =
        PlannedWorkoutExporter.fromWave(
            "Hypertrophy Wave", "hypertrophy", "2026-05-29T00:00:00Z", wave);

    String json = PlannedWorkoutJson.writeString(workoutFile);
    PlannedWorkoutFile roundTrip = PlannedWorkoutJson.readString(json);

    assertEquals(workoutFile, roundTrip);
    assertTrue(json.contains("\"schemaVersion\""));
    assertTrue(json.contains("\"completedWorkouts\""));
  }

  @Test
  void plannedWorkoutJsonNormalizesCompactAiGeneratedSetTargets() throws Exception {
    PlannedWorkoutFile workoutFile =
        PlannedWorkoutJson.readString(
            Files.readString(Path.of("src/test/resources/workouts/compact-ai-generated-v2.json")));

    List<PlannedWorkoutFile.PlannedSetTarget> sets =
        workoutFile.weeks().get(0).days().get(0).blocks().get(0).exercises().stream()
            .flatMap(exercise -> exercise.plannedSets().stream())
            .toList();

    assertEquals("time_seconds", sets.get(0).metricType());
    assertEquals(300, sets.get(0).seconds());
    assertEquals("reps_range", sets.get(1).metricType());
    assertEquals(8, sets.get(1).repsMin());
    assertEquals(10, sets.get(1).repsMax());
  }

  @Test
  void plannedWorkoutJsonStillLoadsLegacySetsWithPercentAndRpe() throws Exception {
    String legacy =
        """
            {
              "schemaVersion": 2,
              "metadata": {"name": "Legacy", "description": "", "totalWeeks": 1, "tags": []},
              "source": {
                "kind": "manual",
                "generator": "test",
                "programName": "Legacy",
                "programSchemaVersion": null,
                "generatedAt": "2026-06-08T00:00:00Z"
              },
              "weeks": [
                {
                  "weekNumber": 1,
                  "days": [
                    {
                      "dayOfWeek": "MONDAY",
                      "title": "Monday",
                      "blocks": [
                        {
                          "order": 1,
                          "title": "Main",
                          "blockType": "single",
                          "warmup": false,
                          "exercises": [
                            {
                              "name": "Back Squat",
                              "region": "LOWER",
                              "type": "SQUAT",
                              "muscles": [],
                              "plannedSets": [
                                {
                                  "setNumber": 1,
                                  "metricType": "reps",
                                  "reps": 5,
                                  "percent": 80,
                                  "rpe": 8.0,
                                  "deload": false
                                }
                              ],
                              "notes": "",
                              "substitutionOptions": []
                            }
                          ],
                          "notes": []
                        }
                      ],
                      "notes": []
                    }
                  ]
                }
              ],
              "completedWorkouts": []
            }
            """;

    PlannedWorkoutFile workoutFile = PlannedWorkoutJson.readString(legacy);
    PlannedWorkoutFile.PlannedSetTarget target =
        workoutFile
            .weeks()
            .get(0)
            .days()
            .get(0)
            .blocks()
            .get(0)
            .exercises()
            .get(0)
            .plannedSets()
            .get(0);

    assertEquals(80, target.percent());
    assertEquals(8.0f, target.rpe());
    assertFalse(PlannedWorkoutJson.writeString(workoutFile).contains("\"rest\""));
  }

  @Test
  void plannedWorkoutJsonRejectsV3SetsWithPercentAndRpe() {
    String invalid =
        """
            {
              "schemaVersion": 3,
              "metadata": {"name": "Invalid v3", "description": "", "totalWeeks": 1, "tags": []},
              "source": {
                "kind": "manual",
                "generator": "test",
                "programName": "Invalid v3",
                "programSchemaVersion": null,
                "generatedAt": "2026-06-08T00:00:00Z"
              },
              "weeks": [
                {
                  "weekNumber": 1,
                  "days": [
                    {
                      "dayOfWeek": "MONDAY",
                      "title": "Monday",
                      "blocks": [
                        {
                          "order": 1,
                          "title": "Main",
                          "blockType": "single",
                          "warmup": false,
                          "exercises": [
                            {
                              "name": "Back Squat",
                              "region": "LOWER",
                              "type": "SQUAT",
                              "muscles": [],
                              "plannedSets": [
                                {
                                  "setNumber": 1,
                                  "metricType": "reps",
                                  "reps": 5,
                                  "percent": 80,
                                  "rpe": 8.0,
                                  "deload": false
                                }
                              ],
                              "notes": "",
                              "substitutionOptions": []
                            }
                          ],
                          "notes": []
                        }
                      ],
                      "notes": []
                    }
                  ]
                }
              ],
              "completedWorkouts": []
            }
            """;

    JsonProcessingException exception =
        assertThrows(JsonProcessingException.class, () -> PlannedWorkoutJson.readString(invalid));

    assertTrue(
        exception
            .getOriginalMessage()
            .contains("plannedSet cannot set both percent and rpe in schemaVersion 3 or later"));
  }

  @Test
  void plannedWorkoutV4LoadsAndDisplaysRestRanges() throws Exception {
    PlannedWorkoutFile workoutFile =
        PlannedWorkoutJson.readPath(
            Path.of("shared", "workouts", "examples", "conjugate-wave-v4.json"));
    PlannedWorkoutFile.PlannedSetTarget target =
        workoutFile
            .weeks()
            .get(0)
            .days()
            .get(0)
            .blocks()
            .get(0)
            .exercises()
            .get(0)
            .plannedSets()
            .get(0);

    assertEquals(180, target.rest().minimumSeconds());
    assertEquals(300, target.rest().maximumSeconds());
    assertEquals("1 reps · rest 3-5 min", PlannedWorkoutText.plannedSet(target));
    assertEquals(
        workoutFile, PlannedWorkoutJson.readString(PlannedWorkoutJson.writeString(workoutFile)));

    PlannedWorkoutFile.PlannedSetTarget secondsRange =
        new PlannedWorkoutFile.PlannedSetTarget(
            1,
            "reps",
            5,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            new PlannedWorkoutFile.RestRange(90, 120),
            false);
    PlannedWorkoutFile.PlannedSetTarget exactRest =
        new PlannedWorkoutFile.PlannedSetTarget(
            1,
            "reps",
            5,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            new PlannedWorkoutFile.RestRange(120, 120),
            false);

    assertEquals("5 reps · rest 90-120 sec", PlannedWorkoutText.plannedSet(secondsRange));
    assertEquals("5 reps · rest 2 min", PlannedWorkoutText.plannedSet(exactRest));
  }

  @Test
  void plannedWorkoutV5LoadsAndUsesPercentageReferencesWithRpeCaps() throws Exception {
    PlannedWorkoutFile workoutFile =
        PlannedWorkoutJson.readPath(
            Path.of("shared", "workouts", "examples", "conjugate-wave-v5.json"));
    PlannedWorkoutFile.PlannedExercise exercise =
        workoutFile.weeks().get(0).days().get(0).blocks().get(0).exercises().get(0);
    PlannedWorkoutFile.PlannedSetTarget target = exercise.plannedSets().get(0);

    assertEquals(70, target.percent());
    assertEquals("Conventional Deadlift", target.percentOf());
    assertEquals(8.0f, target.rpeCap());
    assertEquals(
        "4 reps @ 70% of Conventional Deadlift · cap RPE 8 · rest 3-5 min",
        PlannedWorkoutText.plannedSet(target));
    assertEquals(
        workoutFile, PlannedWorkoutJson.readString(PlannedWorkoutJson.writeString(workoutFile)));

    ConjugateWorkoutBuilderTest.FakeDb db = ConjugateWorkoutBuilderTest.FakeDb.withSeedData();
    db.exec(
        "Conventional Deadlift",
        new LiftExecution(
            10,
            LocalDate.of(2026, 8, 1),
            List.of(new ExecutionSet(new SetMetric.Reps(1), "445 lb", 9.0f)),
            false,
            false,
            ""));

    assertEquals("315 lb", PlannedWorkoutText.suggestedWeight(db, exercise.name(), target));
    assertEquals(
        "315 lb",
        PlannedWorkoutHistory.load(db, workoutFile).suggestedWeight(exercise.name(), target));
  }

  @Test
  void plannedWorkoutV8PreservesExactWeightsAndRpeCapsWithoutHistorySuggestions() throws Exception {
    PlannedWorkoutFile workoutFile =
        PlannedWorkoutJson.readPath(
            Path.of("shared", "workouts", "examples", "conjugate-wave-v8.json"));
    PlannedWorkoutFile.PlannedSetTarget weighted =
        workoutFile
            .weeks()
            .get(0)
            .days()
            .get(0)
            .blocks()
            .get(0)
            .exercises()
            .get(0)
            .plannedSets()
            .get(1);

    assertEquals("225 lb", weighted.weight());
    assertEquals(8.0f, weighted.rpeCap());
    assertEquals(
        "4 reps @ 225 lb · cap RPE 8 · rest 3-5 min", PlannedWorkoutText.plannedSet(weighted));
    assertEquals(
        "3×4 reps @ 225 lb · cap RPE 8 · rest 3-5 min",
        PlannedWorkoutText.plannedSets(List.of(weighted, weighted, weighted)));
    PlannedWorkoutFile.PlannedSetTarget weightedWithoutCap =
        PlannedWorkoutJson.readPath(
                Path.of("shared", "workouts", "examples", "conjugate-wave-v7.json"))
            .weeks()
            .get(0)
            .days()
            .get(0)
            .blocks()
            .get(0)
            .exercises()
            .get(0)
            .plannedSets()
            .get(1);
    assertEquals(
        "3×4 reps @ 225 lb · rest 3-5 min",
        PlannedWorkoutText.plannedSets(
            List.of(weightedWithoutCap, weightedWithoutCap, weightedWithoutCap)));
    assertEquals("225 lb", WorkoutHistoryFormatter.suggestedWeight(List.of(), weighted));
    assertEquals(
        workoutFile, PlannedWorkoutJson.readString(PlannedWorkoutJson.writeString(workoutFile)));
    assertTrue(PlannedWorkoutJson.writeString(workoutFile).contains("\"weight\" : \"225 lb\""));
  }

  @Test
  void plannedWorkoutV8RejectsInvalidOrAmbiguousExactWeights() throws Exception {
    ObjectNode root =
        (ObjectNode)
            JSON.readTree(
                Path.of("shared", "workouts", "examples", "conjugate-wave-v8.json").toFile());
    ObjectNode weighted =
        (ObjectNode)
            root.path("weeks")
                .get(0)
                .path("days")
                .get(0)
                .path("blocks")
                .get(0)
                .path("exercises")
                .get(0)
                .path("plannedSets")
                .get(1);

    weighted.put("weight", "none");
    JsonProcessingException none =
        assertThrows(
            JsonProcessingException.class, () -> PlannedWorkoutJson.readString(root.toString()));
    assertTrue(none.getOriginalMessage().contains("must be a non-empty logged weight"));

    weighted.put("weight", "100 kg");
    weighted.put("percent", 75);
    JsonProcessingException percentage =
        assertThrows(
            JsonProcessingException.class, () -> PlannedWorkoutJson.readString(root.toString()));
    assertTrue(percentage.getOriginalMessage().contains("cannot be combined with percent"));

    weighted.remove("percent");
    weighted.put("percentOf", "Conventional Deadlift");
    JsonProcessingException percentageReference =
        assertThrows(
            JsonProcessingException.class, () -> PlannedWorkoutJson.readString(root.toString()));
    assertTrue(percentageReference.getOriginalMessage().contains("percent or percentOf"));

    weighted.remove("percentOf");
    weighted.put("rpe", 8);
    JsonProcessingException rpe =
        assertThrows(
            JsonProcessingException.class, () -> PlannedWorkoutJson.readString(root.toString()));
    assertTrue(rpe.getOriginalMessage().contains("cannot be combined with rpe"));

    weighted.remove("rpe");
    weighted.put("rpeCap", 8);
    ((ObjectNode) root).put("schemaVersion", 7);
    JsonProcessingException v7Cap =
        assertThrows(
            JsonProcessingException.class, () -> PlannedWorkoutJson.readString(root.toString()));
    assertTrue(v7Cap.getOriginalMessage().contains("requires workout schemaVersion 8"));

    weighted.remove("rpeCap");
    ((ObjectNode) root).put("schemaVersion", 6);
    JsonProcessingException olderVersion =
        assertThrows(
            JsonProcessingException.class, () -> PlannedWorkoutJson.readString(root.toString()));
    assertTrue(olderVersion.getOriginalMessage().contains("requires workout schemaVersion 7"));
  }

  @Test
  void plannedWorkoutV5GuidanceRejectsInvalidCapsAndOlderVersions() throws Exception {
    JsonNode root =
        JSON.readTree(Path.of("shared", "workouts", "examples", "conjugate-wave-v5.json").toFile());
    ObjectNode target =
        (ObjectNode)
            root.path("weeks")
                .get(0)
                .path("days")
                .get(0)
                .path("blocks")
                .get(0)
                .path("exercises")
                .get(0)
                .path("plannedSets")
                .get(0);

    target.put("rpeCap", 11);
    JsonProcessingException invalidCap =
        assertThrows(
            JsonProcessingException.class, () -> PlannedWorkoutJson.readString(root.toString()));
    assertTrue(
        invalidCap.getOriginalMessage().contains("plannedSet.rpeCap must be between 0 and 10"));

    target.put("rpeCap", 8);
    ((ObjectNode) root).put("schemaVersion", 4);
    JsonProcessingException olderVersion =
        assertThrows(
            JsonProcessingException.class, () -> PlannedWorkoutJson.readString(root.toString()));
    assertTrue(
        olderVersion
            .getOriginalMessage()
            .contains(
                "plannedSet.percentOf and plannedSet.rpeCap require workout schemaVersion 5 or later"));
  }

  @Test
  void plannedWorkoutRestRangesRejectInvalidBoundsAndOlderVersions() throws Exception {
    assertThrows(IllegalArgumentException.class, () -> new PlannedWorkoutFile.RestRange(null, 120));
    assertThrows(IllegalArgumentException.class, () -> new PlannedWorkoutFile.RestRange(60, null));
    assertThrows(IllegalArgumentException.class, () -> new PlannedWorkoutFile.RestRange(-1, 60));
    assertThrows(IllegalArgumentException.class, () -> new PlannedWorkoutFile.RestRange(180, 120));

    JsonNode root =
        JSON.readTree(Path.of("shared", "workouts", "examples", "conjugate-wave-v4.json").toFile());
    ((ObjectNode) root).put("schemaVersion", 3);

    JsonProcessingException exception =
        assertThrows(
            JsonProcessingException.class, () -> PlannedWorkoutJson.readString(root.toString()));

    assertTrue(
        exception
            .getOriginalMessage()
            .contains("plannedSet.rest requires workout schemaVersion 4 or later"));
  }

  @Test
  void generatedWorkoutFilesUseOnlyOneIntensityModePerSet() throws Exception {
    ConjugateWorkoutBuilderTest.FakeDb db = ConjugateWorkoutBuilderTest.FakeDb.withSeedData();
    PlannedWorkoutFile workoutFile =
        PlannedWorkoutExporter.fromWave(
            "Hypertrophy Wave",
            "hypertrophy",
            "2026-05-29T00:00:00Z",
            new HypertrophyWorkoutBuilder().getWave(1, db));

    List<PlannedWorkoutFile.PlannedSetTarget> sets =
        workoutFile.weeks().stream()
            .flatMap(week -> week.days().stream())
            .flatMap(day -> day.blocks().stream())
            .flatMap(block -> block.exercises().stream())
            .flatMap(exercise -> exercise.plannedSets().stream())
            .toList();

    assertTrue(sets.stream().noneMatch(set -> set.percent() != null && set.rpe() != null));
  }

  @Test
  void plannedWorkoutMarkdownWorksForImportedWorkoutFiles() throws Exception {
    PlannedWorkoutFile workoutFile =
        PlannedWorkoutJson.readPath(
            Path.of("shared", "workouts", "examples", "conjugate-wave-v2.json"));

    String markdown =
        String.join("\n", PlannedWorkoutMarkdownWriter.createMarkdown(workoutFile, null));

    assertTrue(markdown.contains("# Example Conjugate Planned Wave"));
    assertTrue(markdown.contains("## Week 1"));
    assertTrue(markdown.contains("### Monday"));
    assertTrue(markdown.contains("#### Max Effort Single"));
    assertTrue(markdown.contains("**Back Squat** - 1 reps"));
    assertTrue(markdown.contains("Swap options: Safety Bar Squat, Front Squat"));
  }

  @Test
  void plannedWorkoutJsonRejectsUnsupportedSchemaVersion() {
    String invalid =
        """
            {
              "schemaVersion": 99,
              "metadata": {
                "name": "Bad",
                "description": "",
                "totalWeeks": 1,
                "tags": []
              },
              "source": {
                "kind": "import",
                "generator": "test",
                "programName": "Bad",
                "programSchemaVersion": null,
                "generatedAt": "2026-05-29T00:00:00Z"
              },
              "weeks": [
                {
                  "weekNumber": 1,
                  "days": [
                    {
                      "dayOfWeek": "MONDAY",
                      "title": "Monday",
                      "blocks": [
                        {
                          "order": 1,
                          "title": "Test",
                          "blockType": "single",
                          "rounds": null,
                          "warmup": false,
                          "exercises": [
                            {
                              "name": "Back Squat",
                              "region": "LOWER",
                              "type": "SQUAT",
                              "muscles": [],
                              "plannedSets": [],
                              "notes": "",
                              "substitutionOptions": []
                            }
                          ],
                          "notes": []
                        }
                      ],
                      "notes": []
                    }
                  ]
                }
              ],
              "completedWorkouts": []
            }
            """;

    JsonProcessingException exception =
        assertThrows(JsonProcessingException.class, () -> PlannedWorkoutJson.readString(invalid));

    assertTrue(
        exception
            .getOriginalMessage()
            .contains(
                "Unsupported workout schemaVersion 99; supported versions: [1, 2, 3, 4, 5, 6, 7, 8, 9]."));
  }

  @Test
  void plannedWorkoutJsonLoadsOlderAndLatestSchemaVersions() throws Exception {
    for (int schemaVersion : PlannedWorkoutSchemaVersions.supported()) {
      Path example =
          Path.of("shared", "workouts", "examples", "conjugate-wave-v" + schemaVersion + ".json");
      PlannedWorkoutFile workoutFile = PlannedWorkoutJson.readPath(example);

      assertEquals(schemaVersion, workoutFile.schemaVersion(), example.toString());
    }
  }

  @Test
  void workoutSchemaAssetsAreValidJsonAndDeclareSupportedShapes() throws Exception {
    for (int schemaVersion : PlannedWorkoutSchemaVersions.supported()) {
      Path schema =
          Path.of("shared", "workouts", "schema", "workout.schema.v" + schemaVersion + ".json");
      Path example =
          Path.of("shared", "workouts", "examples", "conjugate-wave-v" + schemaVersion + ".json");

      assertTrue(Files.isRegularFile(schema));
      assertTrue(Files.isRegularFile(example));
      JsonNode schemaRoot = JSON.readTree(schema.toFile());
      assertFalse(schemaRoot.isMissingNode());

      JsonNode root = JSON.readTree(example.toFile());
      assertEquals(schemaVersion, root.path("schemaVersion").asInt());
      assertTrue(root.path("metadata").has("name"));
      assertTrue(root.path("source").has("kind"));
      assertTrue(root.path("weeks").isArray());
      assertTrue(root.path("weeks").get(0).path("days").get(0).path("blocks").isArray());
      assertTrue(root.path("completedWorkouts").isArray());
      if (schemaVersion >= 4) {
        JsonNode rest =
            root.path("weeks")
                .get(0)
                .path("days")
                .get(0)
                .path("blocks")
                .get(0)
                .path("exercises")
                .get(0)
                .path("plannedSets")
                .get(0)
                .path("rest");
        assertEquals(180, rest.path("minimumSeconds").asInt());
        assertEquals(300, rest.path("maximumSeconds").asInt());
        assertTrue(schemaRoot.path("$defs").has("restRange"));
      }
      if (schemaVersion >= 5) {
        JsonNode plannedSetProperties =
            schemaRoot.path("$defs").path("plannedSet").path("properties");
        assertEquals(0, plannedSetProperties.path("rpeCap").path("minimum").asInt());
        assertEquals(10, plannedSetProperties.path("rpeCap").path("maximum").asInt());
        assertTrue(plannedSetProperties.path("percentOf").path("type").isArray());

        JsonNode plannedSet =
            root.path("weeks")
                .get(0)
                .path("days")
                .get(0)
                .path("blocks")
                .get(0)
                .path("exercises")
                .get(0)
                .path("plannedSets")
                .get(0);
        assertEquals("Conventional Deadlift", plannedSet.path("percentOf").asText());
        assertEquals(8, plannedSet.path("rpeCap").asInt());
      }
      assertWeightSchema(schemaVersion, schemaRoot, root);
    }
  }

  private static void assertWeightSchema(int schemaVersion, JsonNode schemaRoot, JsonNode example) {
    if (schemaVersion < 7) {
      return;
    }
    JsonNode plannedSetProperties = schemaRoot.path("$defs").path("plannedSet").path("properties");
    JsonNode weightedSet =
        example
            .path("weeks")
            .get(0)
            .path("days")
            .get(0)
            .path("blocks")
            .get(0)
            .path("exercises")
            .get(0)
            .path("plannedSets")
            .get(1);
    assertEquals("string", plannedSetProperties.path("weight").path("type").get(0).asText());
    assertEquals("225 lb", weightedSet.path("weight").asText());
    assertTrue(schemaForbidsCombination(schemaRoot, "weight", "percent"));
    assertTrue(schemaForbidsCombination(schemaRoot, "weight", "percentOf"));
    assertTrue(schemaForbidsCombination(schemaRoot, "weight", "rpe"));
    assertEquals(schemaVersion == 7, schemaForbidsCombination(schemaRoot, "weight", "rpeCap"));
    if (schemaVersion >= 8) {
      assertEquals(8, weightedSet.path("rpeCap").asInt());
    }
  }

  @Test
  void nullAndOmittedPercentageReferencesKeepSameLiftBehavior() throws Exception {
    JsonNode root =
        JSON.readTree(Path.of("shared", "workouts", "examples", "conjugate-wave-v6.json").toFile());
    ObjectNode plannedSet =
        (ObjectNode)
            root.path("weeks")
                .get(0)
                .path("days")
                .get(0)
                .path("blocks")
                .get(0)
                .path("exercises")
                .get(0)
                .path("plannedSets")
                .get(0);
    plannedSet.putNull("percentOf");
    PlannedWorkoutFile explicitNull = PlannedWorkoutJson.readString(root.toString());
    PlannedWorkoutFile.PlannedExercise explicitNullExercise =
        explicitNull.weeks().get(0).days().get(0).blocks().get(0).exercises().get(0);
    assertEquals(
        explicitNullExercise.name(),
        explicitNullExercise.plannedSets().get(0).loadReference(explicitNullExercise.name()));

    plannedSet.remove("percentOf");
    PlannedWorkoutFile omitted = PlannedWorkoutJson.readString(root.toString());
    PlannedWorkoutFile.PlannedExercise omittedExercise =
        omitted.weeks().get(0).days().get(0).blocks().get(0).exercises().get(0);
    assertEquals(
        omittedExercise.name(),
        omittedExercise.plannedSets().get(0).loadReference(omittedExercise.name()));
    assertFalse(PlannedWorkoutJson.writeString(omitted).contains("\"percentOf\""));
  }

  @Test
  void latestWorkoutSchemaRejectsBlankOrUnpairedPercentageReferences() throws Exception {
    JsonNode root =
        JSON.readTree(Path.of("shared", "workouts", "examples", "conjugate-wave-v6.json").toFile());
    ObjectNode plannedSet =
        (ObjectNode)
            root.path("weeks")
                .get(0)
                .path("days")
                .get(0)
                .path("blocks")
                .get(0)
                .path("exercises")
                .get(0)
                .path("plannedSets")
                .get(0);

    plannedSet.put("percentOf", " ");
    JsonProcessingException blank =
        assertThrows(
            JsonProcessingException.class, () -> PlannedWorkoutJson.readString(root.toString()));
    assertTrue(blank.getOriginalMessage().contains("percentOf must name a lift"));

    plannedSet.put("percentOf", "Overhead Press");
    plannedSet.remove("percent");
    JsonProcessingException unpaired =
        assertThrows(
            JsonProcessingException.class, () -> PlannedWorkoutJson.readString(root.toString()));
    assertTrue(unpaired.getOriginalMessage().contains("percentOf requires plannedSet.percent"));
  }

  private static boolean schemaForbidsCombination(
      JsonNode schemaRoot, String firstProperty, String secondProperty) {
    for (JsonNode clause : schemaRoot.path("$defs").path("plannedSet").path("allOf")) {
      JsonNode required = clause.path("not").path("required");
      if (required.isArray()
          && required.size() == 2
          && containsText(required, firstProperty)
          && containsText(required, secondProperty)) {
        return true;
      }
    }
    return false;
  }

  private static boolean containsText(JsonNode values, String expected) {
    for (JsonNode value : values) {
      if (expected.equals(value.asText())) {
        return true;
      }
    }
    return false;
  }
}
