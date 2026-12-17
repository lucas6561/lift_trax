package com.lifttrax.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Reserves one submission per profile before writing its executions in the same transaction. */
final class HostedWorkoutReceipts {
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
                           skipped_exercises, skipped_sets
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
            resultSet.getInt("skipped_sets"));
      }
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
                        logged_execution_count, skipped_exercises, skipped_sets
                    )
                    VALUES (?, ?, ?, ?, ?, ?)
                    """)) {
      statement.setString(1, lifterProfileId);
      statement.setString(2, submissionId);
      statement.setString(3, receipt.fingerprint());
      statement.setInt(4, receipt.loggedExecutionCount());
      statement.setInt(5, receipt.skippedExercises());
      statement.setInt(6, receipt.skippedSets());
      statement.executeUpdate();
    }
  }
}
