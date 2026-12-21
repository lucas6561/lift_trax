package com.lifttrax.db;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifttrax.db.TrainingDataStore.MedleyLink;
import com.lifttrax.db.TrainingDataStore.MedleySnapshot;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Reserves one submission per profile before writing its executions in the same transaction. */
final class HostedWorkoutReceipts {
  private static final ObjectMapper JSON = new ObjectMapper();
  private final Connection connection;
  private final String lifterProfileId;

  HostedWorkoutReceipts(Connection connection, String lifterProfileId) {
    this.connection = connection;
    this.lifterProfileId = lifterProfileId;
  }

  WorkoutSubmissionReceipt find(String submissionId) throws SQLException {
    try (PreparedStatement statement =
        connection.prepareStatement(
            """
                    SELECT payload_fingerprint, logged_execution_count,
                           skipped_exercises, skipped_sets, medley_json
                    FROM workout_submission_receipts
                    WHERE lifter_profile_id = ? AND submission_id = ?
                    """)) {
      statement.setString(1, lifterProfileId);
      statement.setString(2, submissionId);
      try (ResultSet resultSet = statement.executeQuery()) {
        if (!resultSet.next()) {
          return null;
        }
        return new WorkoutSubmissionReceipt(
            resultSet.getString("payload_fingerprint"),
            resultSet.getInt("logged_execution_count"),
            resultSet.getInt("skipped_exercises"),
            resultSet.getInt("skipped_sets"),
            resultSet.getString("medley_json"));
      }
    }
  }

  List<MedleySnapshot> history() throws Exception {
    try (var query =
        connection.prepareStatement(
            "SELECT medley_json, medley_links FROM workout_submission_receipts WHERE lifter_profile_id = ? AND medley_json IS NOT NULL ORDER BY created_at, submission_id")) {
      query.setString(1, lifterProfileId);
      List<MedleySnapshot> snapshots = new ArrayList<>();
      try (var rows = query.executeQuery()) {
        while (rows.next()) {
          snapshots.add(
              new MedleySnapshot(
                  rows.getString(1),
                  List.of(JSON.readValue(rows.getString(2), MedleyLink[].class))));
        }
      }
      return snapshots;
    }
  }

  void link(String submissionId, List<MedleyLink> links) throws Exception {
    try (var stmt =
        connection.prepareStatement(
            "UPDATE workout_submission_receipts SET medley_links = ? WHERE lifter_profile_id = ? AND submission_id = ?")) {
      stmt.setString(1, JSON.writeValueAsString(links));
      stmt.setString(2, lifterProfileId);
      stmt.setString(3, submissionId);
      stmt.executeUpdate();
    }
  }

  /** Must run first in a new transaction. A concurrent retry waits for the first writer. */
  boolean claim(String submissionId, WorkoutSubmissionReceipt receipt) throws SQLException {
    try {
      insertReceipt(submissionId, receipt);
      return true;
    } catch (SQLException e) {
      if (!"23505".equals(e.getSQLState())) {
        throw e;
      }
      // Postgres requires rollback after a unique constraint violation before querying again.
      connection.rollback();
      WorkoutSubmissionReceipt stored = find(submissionId);
      if (stored == null || !stored.fingerprint().equals(receipt.fingerprint())) {
        throw new IllegalArgumentException(
            "This workout block conflicts with data already submitted from this session.", e);
      }
      return false;
    }
  }

  private void insertReceipt(String submissionId, WorkoutSubmissionReceipt receipt)
      throws SQLException {
    try (PreparedStatement statement =
        connection.prepareStatement(
            """
                    INSERT INTO workout_submission_receipts (
                        lifter_profile_id, submission_id, payload_fingerprint,
                        logged_execution_count, skipped_exercises, skipped_sets, medley_json
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """)) {
      statement.setString(1, lifterProfileId);
      statement.setString(2, submissionId);
      statement.setString(3, receipt.fingerprint());
      statement.setInt(4, receipt.loggedExecutionCount());
      statement.setInt(5, receipt.skippedExercises());
      statement.setInt(6, receipt.skippedSets());
      statement.setString(7, receipt.medleyJson());
      statement.executeUpdate();
    }
  }
}
