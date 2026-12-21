package com.lifttrax.cli;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lifttrax.db.HostedPostgresConfig;
import com.lifttrax.db.HostedPostgresTrainingDataStoreProvider;
import com.lifttrax.db.TrainingDataStore;
import com.lifttrax.models.LiftRegion;
import com.lifttrax.models.LiftType;
import com.lifttrax.models.WeightText;
import com.lifttrax.workout.PlannedWorkoutFile;
import com.lifttrax.workout.PlannedWorkoutJson;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MedleyTest {
  private static final ObjectMapper JSON = new ObjectMapper();
  private static final LocalDate DATE = LocalDate.of(2026, 12, 21);

  private static PlannedWorkoutFile plan(String type) throws Exception {
    return PlannedWorkoutJson.readPath(
        Path.of("shared/workouts/examples/medley-" + type + "-v9.json"));
  }

  private static PlannedWorkoutFile.PlannedWorkoutBlock block(PlannedWorkoutFile file) {
    return file.weeks().get(0).days().get(0).blocks().get(0);
  }

  @Test
  void examplesRoundTrip() throws Exception {
    for (String type : List.of("distance", "mixed", "limited", "ladder", "completed")) {
      var file = plan(type);
      assertEquals(file, PlannedWorkoutJson.readString(PlannedWorkoutJson.writeString(file)));
      assertTrue(PlannedWorkoutHtml.renderPage(file).contains("transition"));
    }
    assertTrue(PlannedWorkoutPrintHtml.renderPage(plan("completed"), null).contains("25 ft"));
    assertTrue(
        String.join(
                " ",
                com.lifttrax.workout.PlannedWorkoutMarkdownWriter.createMarkdown(
                    plan("completed"), null))
            .contains("25 ft"));
    assertEquals(6, plan("distance").weeks().size());
    assertEquals(
        300, WeightText.toPounds(block(plan("distance")).exercises().get(0).target(3).weight()));
    assertEquals("315 lb", block(plan("ladder")).exercises().get(0).target(3).weight());
    var mixed = block(plan("mixed"));
    assertTrue(mixed.exercises().get(1).perSide());
    assertEquals("reps_lr", mixed.exercises().get(0).target(1).metricType());
    assertEquals(20, mixed.exercises().get(2).target(2).seconds());
  }

  @Test
  void invalidCourses() throws Exception {
    ObjectNode file = JSON.valueToTree(plan("limited"));
    ObjectNode block = (ObjectNode) file.at("/weeks/0/days/0/blocks/0");
    ObjectNode rules = (ObjectNode) block.get("medley");
    for (var node :
        List.of(file.deepCopy().put("schemaVersion", 8), file.deepCopy().put("schemaVersion", 7))) {
      reject(node);
    }
    block.put("rounds", 0);
    reject(file);
    block.put("rounds", 1);
    rules.put("timeLimitSeconds", 0);
    reject(file);
    rules.put("timeLimitSeconds", 90);
    rules.put("transitionRestSeconds", -1);
    reject(file);
    rules.put("transitionRestSeconds", 0);
    var rest = (ObjectNode) rules.get("roundRest");
    rest.put("maximumSeconds", 10);
    reject(file);
    rest.put("maximumSeconds", 130);
    var stations = block.withArray("exercises");
    stations.remove(2);
    stations.set(1, stations.get(0).deepCopy());
    assertEquals(2, block(PlannedWorkoutJson.readString(file.toString())).exercises().size());
    var sets = ((ObjectNode) stations.get(0)).withArray("plannedSets");
    sets.add(sets.get(0).deepCopy());
    reject(file);
    sets.remove(1);
    ((ObjectNode) sets.get(0)).put("distanceFeet", -5);
    reject(file);
    stations.remove(0);
    reject(file);
  }

  private static void reject(ObjectNode file) {
    assertThrows(
        com.fasterxml.jackson.core.JsonProcessingException.class,
        () -> PlannedWorkoutJson.readString(file.toString()));
  }

  private static TrainingDataStore store() throws Exception {
    var provider = new HostedPostgresTrainingDataStoreProvider(isolated());
    var owner =
        provider.forUser(
            provider.createLocalAccount("trainer", "one@example.test", "strong-pass").authUserId());
    for (String name : List.of("Farmer Carry", "Backward Sled Drag", "Other")) {
      owner.addLift(name, LiftRegion.LOWER, LiftType.CONDITIONING, List.of(), "");
    }
    var other =
        provider.forUser(
            provider.createLocalAccount("second", "two@example.test", "second-pass").authUserId());
    save(owner, "first", payload(60));
    assertTrue(other.medleyHistory().isEmpty());
    return owner;
  }

  private static String payload(int time) throws Exception {
    ObjectNode data = JSON.valueToTree(plan("completed").completedWorkouts().get(0).medley());
    var rounds = data.withArray("rounds");
    var first = (ObjectNode) rounds.get(0);
    first.put("elapsedMs", time * 1000);
    rounds.remove(1);
    for (int i = 1; i < 3; i++) {
      var next = first.deepCopy();
      next.put("startMs", first.get("startMs").asLong() + 180000 * i);
      next.put("finishMs", first.get("finishMs").asLong() + 180000 * i);
      next.put("roundNumber", i + 1);
      next.put("restBeforeMs", 120000);
      rounds.add(next);
    }
    return "[{\"medley\":" + data + "}]";
  }

  private static void save(TrainingDataStore db, String id, String payload) throws Exception {
    PlannedWorkoutSessionService.saveSubmittedResults(
        db, plan("distance"), 1, "MONDAY", DATE, payload, false, id);
  }

  @Test
  void atomicAndComparable() throws Exception {
    var db = store();
    save(db, "first", payload(60));
    assertThrows(Exception.class, () -> save(db, "first", payload(45)));
    assertThrows(
        Exception.class,
        () -> save(db, "invalid", payload(45).replace("Backward Sled Drag", "Missing lift")));
    assertEquals(6, db.performedHistory().size());
    assertEquals(3, db.getExecutions("Farmer Carry").size());
    assertEquals(1, db.medleyHistory().size());
    assertEquals(6, db.medleyHistory().get(0).links().size());
    save(db, "second", payload(55));
    save(db, "light", payload(35).replace("135 lb", "95 lb"));
    save(db, "swapped", payload(32).replace("Backward Sled Drag", "Other"));
    assertEquals(3, db.getExecutions("Other").size());
    var entries = MedleyHistory.load(db, null, null);
    assertEquals(2, entries.stream().filter(MedleyHistory::eligible).count());
    var html = MedleyHtml.history(db, "Carry");
    assertEquals(1, html.split("Personal best", -1).length - 1);
    assertTrue(html.contains("Previous 2026-12-21"));
    assertTrue(html.contains("95 lb"));
    var output = new ByteArrayOutputStream();
    ExecutionDumpWriter.write(
        db, DATE, DATE, ExecutionDumpWriter.Format.JSON, new PrintStream(output));
    assertEquals(4, JSON.readTree(output.toByteArray()).get("medleys").size());
    assertEquals(0, MedleyHistory.load(db, DATE.plusDays(1), null).size());
  }

  private static HostedPostgresConfig isolated() {
    return new HostedPostgresConfig(
        "jdbc:h2:mem:medley"
            + UUID.randomUUID()
            + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "",
        "");
  }

  @Test
  void backupRestoresCourseAndReferences(@org.junit.jupiter.api.io.TempDir Path folder)
      throws Exception {
    var config = isolated();
    var db = new HostedPostgresTrainingDataStoreProvider(config).forUser("fixture-owner");
    var catalog =
        com.lifttrax.catalog.ExerciseCatalogFile.parse(
            java.nio.file.Files.readString(
                Path.of("shared/exercise-catalog/examples/medley-v1.json")));
    db.importCatalog(
        catalog,
        com.lifttrax.catalog.CatalogImportPlan.preview(catalog, db.listCatalogEntries())
            .fingerprint());
    save(db, "restore:block:0", payload(60));
    var backup =
        com.lifttrax.db.PostgresSqliteBackupService.createBackup(
            config, folder.resolve("backup.db"), false);
    var target = isolated();
    com.lifttrax.db.PostgresSnapshotRecovery.restore(backup.backupPath(), target);
    var recovered = new HostedPostgresTrainingDataStoreProvider(target).forUser("fixture-owner");
    assertEquals(db.medleyHistory(), recovered.medleyHistory());
    save(recovered, "restore:block:0", payload(60));
    assertEquals(6, recovered.performedHistory().size());
    var account = new com.lifttrax.db.AccountProfile("fixture-owner", "fixture", "");
    var export =
        JSON.readTree(AccountExportWriter.write(recovered, account, java.time.Instant.EPOCH));
    assertEquals(6, export.at("/medleys/0/links").size());
    assertEquals(3, export.at("/medleys/0/document/completedWorkouts/0/medley/rounds").size());
  }

  @Test
  void skippedStationHasNoExecutionAndChangedPlanKeepsPriorCourse() throws Exception {
    var db = store();
    var body = JSON.readTree(payload(45));
    ObjectNode first = (ObjectNode) body.at("/0/medley/rounds/0");
    first.put("complete", false);
    ((ObjectNode) first.at("/exercises/0")).put("status", "skipped").put("value", 0);
    save(db, "skip", body.toString());
    assertEquals(5, db.medleyHistory().get(1).links().size());
    assertEquals(11, db.performedHistory().size());
    assertFalse(MedleyHistory.load(db, null, null).get(1).eligible());
    var modified =
        PlannedWorkoutJson.readString(
            PlannedWorkoutJson.writeString(plan("distance")).replace("135 lb", "155 lb"));
    PlannedWorkoutSessionService.saveSubmittedResults(
        db, modified, 1, "MONDAY", DATE, payload(35).replace("135 lb", "155 lb"), false, "heavier");
    var history = MedleyHistory.load(db, null, null);
    assertNotEquals(history.get(0).course(), history.get(2).course());
    assertEquals("135 lb", history.get(0).block().exercises().get(1).target(1).weight());
    assertFalse(MedleyHtml.history(db, "Carry").contains("Personal best"));
  }

  @Test
  void partialResultsDoNotEarnRecords() throws Exception {
    var db = store();
    var plan = plan("completed");
    var data = JSON.valueToTree(plan.completedWorkouts().get(0).medley());
    String payload = "[{\"medley\":" + data + "}]";
    PlannedWorkoutSessionService.saveSubmittedResults(
        db, plan, 1, "MONDAY", DATE, payload, false, "partial");
    var entries = MedleyHistory.load(db, null, null);
    var partial = entries.get(1);
    assertFalse(partial.eligible());
    assertEquals(3.5, partial.work());
    assertTrue(partial.summary().contains("1/2 complete"));
    assertTrue(partial.summary().contains("active 150.00 s"));
    assertTrue(
        db.getExecutions("Backward Sled Drag").stream().anyMatch(e -> e.sets().get(0).missed()));
    assertThrows(
        Exception.class,
        () ->
            PlannedWorkoutSessionService.saveSubmittedResults(
                db,
                plan,
                1,
                "MONDAY",
                DATE,
                payload.replace("\"complete\":false", "\"complete\":true"),
                false,
                "invalid"));
  }
}
