package com.lifttrax.db;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lifttrax.cli.CompareSnapshotsCli;
import com.lifttrax.models.LiftRegion;
import com.lifttrax.models.LiftType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PostgresSnapshotComparisonTest {
  @TempDir Path directory;

  @Test
  void startupAcrossMedleyMigrationPreservesReceiptsAndChecksEveryColumn() throws Exception {
    var config = config();
    try (var provider = new HostedPostgresTrainingDataStoreProvider(config)) {
      provider
          .forUser("owner")
          .recordWorkoutSubmission("session", new WorkoutSubmissionReceipt("fingerprint", 1, 0, 0));
    }
    try (var source = HostedPostgresTrainingDataStoreProvider.openConnection(config);
        var sql = source.createStatement()) {
      sql.executeUpdate("DELETE FROM lifttrax_schema_migrations WHERE version = 13");
      assertThrows(
          IllegalStateException.class, () -> snapshot(config, "inconsistent", Instant.EPOCH));
      sql.execute("ALTER TABLE workout_submission_receipts DROP COLUMN medley_json");
      sql.execute("ALTER TABLE workout_submission_receipts DROP COLUMN medley_links");
      Path before = snapshot(config, "before", Instant.EPOCH);
      assertEquals(12, PostgresSqliteBackupService.validate(before).postgresSchemaVersion());
      assertEquals(12, SnapshotIntegrity.snapshotVersion(source));
      assertThrows(
          IllegalStateException.class, () -> PostgresSnapshotRecovery.restore(before, config()));
      PostgresSchemaMigrator.migrate(source);
      Path after = snapshot(config, "after", Instant.EPOCH);
      assertEquals(13, PostgresSqliteBackupService.validate(after).postgresSchemaVersion());
      PostgresSnapshotComparison.requireIdentical(before, after);
      assertThrows(
          IllegalStateException.class,
          () -> PostgresSnapshotComparison.requireIdentical(after, before));
      for (String mutation :
          List.of(
              "UPDATE workout_submission_receipts SET payload_fingerprint='changed'",
              "UPDATE workout_submission_receipts SET medley_json='{}'",
              "UPDATE workout_submission_receipts SET medley_links='[]'",
              "UPDATE lifttrax_schema_migrations SET applied_at='changed' WHERE version=12",
              "UPDATE lifttrax_schema_migrations SET name='wrong' WHERE version=13")) {
        Path modified = Files.copy(after, directory.resolve(UUID.randomUUID() + ".db"));
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + modified);
            var change = connection.createStatement()) {
          assertEquals(1, change.executeUpdate(mutation));
        }
        assertThrows(
            IllegalStateException.class,
            () -> PostgresSnapshotComparison.requireIdentical(before, modified),
            mutation);
      }
    }
  }

  @Test
  void comparesAllRowsWhileIgnoringBackupCreationTimes() throws Exception {
    var config = config();
    try (var provider = new HostedPostgresTrainingDataStoreProvider(config)) {
      var owner = provider.forUser("existing-owner");
      owner.addLift("Bench", LiftRegion.UPPER, LiftType.BENCH_PRESS, List.of(), "private notes");
      provider.forUser("another-owner");
      Path first = snapshot(config, "first", Instant.parse("2026-10-28T10:00:00Z"));
      Path second = snapshot(config, "second", Instant.parse("2026-10-28T10:00:01Z"));
      assertDoesNotThrow(
          () -> CompareSnapshotsCli.main(new String[] {first.toString(), second.toString()}));
      try (var connection = DriverManager.getConnection("jdbc:sqlite:" + second);
          var statement = connection.createStatement()) {
        statement.executeUpdate(
            "UPDATE exercise_catalog_entries SET notes = 'changed private notes'");
      }
      var error =
          assertThrows(
              IllegalStateException.class,
              () -> PostgresSnapshotComparison.requireIdentical(first, second));
      assertTrue(error.getMessage().contains("exercise_catalog_entries"));
      assertTrue(!error.getMessage().contains("private notes"));
    }
  }

  @Test
  void rejectsChangedCountsAndMissingSnapshots() throws Exception {
    var config = config();
    try (var provider = new HostedPostgresTrainingDataStoreProvider(config)) {
      provider.forUser("owner");
      Path before = snapshot(config, "before", Instant.parse("2026-10-28T10:00:00Z"));
      provider.forUser("new-owner");
      Path after = snapshot(config, "after", Instant.parse("2026-10-28T10:00:01Z"));
      assertThrows(
          IllegalStateException.class,
          () -> PostgresSnapshotComparison.requireIdentical(before, after));
      assertThrows(
          IllegalArgumentException.class,
          () ->
              PostgresSnapshotComparison.requireIdentical(before, directory.resolve("missing.db")));
      assertThrows(IllegalArgumentException.class, () -> CompareSnapshotsCli.main(new String[] {}));
    }
  }

  @Test
  void detectsOwnershipAndIdentityChangesEvenWhenCountsAreEqual() throws Exception {
    var config = config();
    try (var provider = new HostedPostgresTrainingDataStoreProvider(config)) {
      provider.forUser("original-owner");
      Path before = snapshot(config, "before", Instant.parse("2026-10-28T10:00:00Z"));
      Path after = snapshot(config, "after", Instant.parse("2026-10-28T10:00:01Z"));
      try (var connection = DriverManager.getConnection("jdbc:sqlite:" + after);
          var statement = connection.createStatement()) {
        statement.executeUpdate("UPDATE app_users SET auth_user_id = 'different-account'");
      }
      assertThrows(
          IllegalStateException.class,
          () -> PostgresSnapshotComparison.requireIdentical(before, after));
    }
  }

  private Path snapshot(HostedPostgresConfig config, String name, Instant time) throws Exception {
    return PostgresSqliteBackupService.createBackup(
            config,
            directory.resolve(name + ".db"),
            false,
            PostgresSqliteBackupService.BackupObserver.NONE,
            Clock.fixed(time, ZoneOffset.UTC))
        .backupPath();
  }

  private static HostedPostgresConfig config() {
    return new HostedPostgresConfig(
        "jdbc:h2:mem:compare_"
            + UUID.randomUUID()
            + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "",
        "");
  }
}
