package com.lifttrax.db;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Compares validated snapshots without writing to either snapshot or connecting to Postgres. */
public final class PostgresSnapshotComparison {
  private PostgresSnapshotComparison() {}

  public static void requireIdentical(Path before, Path after) throws Exception {
    var baseline = PostgresSqliteBackupService.validate(before);
    var current = PostgresSqliteBackupService.validate(after);
    boolean medleyUpgrade =
        baseline.postgresSchemaVersion() == 12 && current.postgresSchemaVersion() == 13;
    if (!medleyUpgrade && baseline.postgresSchemaVersion() != current.postgresSchemaVersion()) {
      throw new IllegalStateException("Incompatible snapshot schema versions.");
    }
    try (Connection first = openReadOnly(before);
        Connection second = openReadOnly(after)) {
      for (String table : baseline.rowCounts().keySet()) {
        String beforeQuery = "SELECT * FROM " + table;
        String afterQuery = beforeQuery;
        // Migration 0013 adds exactly one validated ledger entry and two nullable fields.
        if (medleyUpgrade && PostgresSchemaMigrator.MIGRATIONS_TABLE.equals(table)) {
          afterQuery += " WHERE version <> 13";
        }
        if (medleyUpgrade && "workout_submission_receipts".equals(table)) {
          String receipts =
              "SELECT "
                  + String.join(", ", PostgresSqliteBackupService.receiptTable(false).columns());
          beforeQuery = receipts + ", NULL, NULL FROM workout_submission_receipts";
          afterQuery = receipts + ", medley_json, medley_links FROM workout_submission_receipts";
        }
        compareTable(first, second, table, beforeQuery, afterQuery);
      }
    }
  }

  private static Connection openReadOnly(Path path) throws SQLException {
    return DriverManager.getConnection(
        "jdbc:sqlite:" + path.toAbsolutePath().normalize().toUri() + "?mode=ro");
  }

  private static void compareTable(
      Connection first, Connection second, String table, String beforeQuery, String afterQuery)
      throws SQLException {
    int count = columnCount(first, beforeQuery);
    if (count != columnCount(second, afterQuery)) {
      throw changed(table);
    }
    try (Statement firstStatement = first.createStatement();
        Statement secondStatement = second.createStatement()) {
      String order =
          IntStream.rangeClosed(1, count)
              .mapToObj(Integer::toString)
              .collect(Collectors.joining(","));
      try (ResultSet before = firstStatement.executeQuery(beforeQuery + " ORDER BY " + order);
          ResultSet after = secondStatement.executeQuery(afterQuery + " ORDER BY " + order)) {
        while (before.next()) {
          if (!after.next()) {
            throw changed(table);
          }
          for (int index = 1; index <= count; index++) {
            if (!Objects.equals(before.getString(index), after.getString(index))) {
              throw changed(table);
            }
          }
        }
        if (after.next()) {
          throw changed(table);
        }
      }
    }
  }

  private static int columnCount(Connection connection, String query) throws SQLException {
    try (Statement statement = connection.createStatement();
        ResultSet columns = statement.executeQuery(query + " LIMIT 0")) {
      return columns.getMetaData().getColumnCount();
    }
  }

  private static IllegalStateException changed(String table) {
    // Report the affected table, never the private account data or password hashes.
    return new IllegalStateException("Application rows differ in snapshot table: " + table);
  }
}
