package com.lifttrax.cli;

import static com.lifttrax.cli.MedleyHistory.seconds;
import static com.lifttrax.cli.WebHtml.escapeHtml;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifttrax.db.TrainingDataStore;
import com.lifttrax.workout.MedleyResult;
import com.lifttrax.workout.PlannedWorkoutFile;
import com.lifttrax.workout.PlannedWorkoutFile.PlannedWorkoutBlock;
import com.lifttrax.workout.PlannedWorkoutHistory;
import com.lifttrax.workout.PlannedWorkoutJson;
import com.lifttrax.workout.PlannedWorkoutText;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class MedleyHtml {
  private static final ObjectMapper JSON = new ObjectMapper();

  private MedleyHtml() {}

  static String session(
      PlannedWorkoutBlock block, Set<String> lifts, PlannedWorkoutHistory.Snapshot history) {
    var targets =
        block.exercises().stream()
            .map(
                e ->
                    e.plannedSets().stream()
                        .map(
                            s ->
                                Map.of(
                                    "text",
                                    PlannedWorkoutText.plannedSet(s),
                                    "load",
                                    history.suggestedWeight(e.name(), s)))
                        .toList())
            .toList();
    return "<div class='medley' data-course='"
        + attribute(Map.of("plan", block, "lifts", lifts, "targets", targets))
        + "'><noscript>Enable JavaScript to record medley rounds.</noscript></div>";
  }

  static String editor(com.lifttrax.db.Database db) {
    if (db == null) {
      return "";
    }
    try {
      Map<String, Boolean> statuses =
          db instanceof TrainingDataStore store ? store.liftEnabledStatuses() : Map.of();
      var names =
          db.listLifts().stream()
              .map(com.lifttrax.models.Lift::name)
              .filter(name -> statuses.getOrDefault(name, true))
              .sorted()
              .toList();
      return "<details class='medley-editor' data-lifts='"
          + attribute(names)
          + "'><summary>Build or edit a medley</summary><div></div></details>"
          + ClasspathText.script("medley-editor");
    } catch (Exception e) {
      return "<p class='status error'>Could not load the medley exercise catalog.</p>";
    }
  }

  static String attribute(Object value) {
    try {
      return escapeHtml(JSON.writeValueAsString(value));
    } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
      throw new IllegalArgumentException("Cannot render medley", e);
    }
  }

  static String history(TrainingDataStore db, String search) {
    try {
      var entries = MedleyHistory.load(db, null, null);
      Map<MedleyHistory.Course, Long> best = new HashMap<>();
      Map<MedleyHistory.Course, MedleyHistory> previous = new HashMap<>();
      List<String> cards = new java.util.ArrayList<>();
      for (var entry : entries) {
        String title = entry.block().title();
        if (search != null
            && !title.toLowerCase(Locale.ROOT).contains(search.trim().toLowerCase(Locale.ROOT))) {
          continue;
        }
        String comparison = compare(entry, previous, best);
        cards.add(
            "<details class='planned-block'><summary>"
                + escapeHtml(entry.result().trainingDate() + " · " + title + comparison)
                + "</summary><p>"
                + escapeHtml(entry.summary())
                + "</p><p>"
                + escapeHtml(PlannedWorkoutText.blockMeta(entry.block()))
                + "</p>"
                + rounds(entry.block(), entry.result())
                + "<form method='post' action='/planned-workout-json'><input type='hidden' name='plannedWorkoutJson' value='"
                + escapeHtml(PlannedWorkoutJson.writeString(entry.document()))
                + "'><button class='secondary compact-btn'>Download completed medley JSON</button></form></details>");
      }
      java.util.Collections.reverse(cards);
      return cards.isEmpty() ? "" : "<h2>Medley history</h2>" + String.join("", cards);
    } catch (Exception e) {
      return "<p class='status error'>Could not load medley history.</p>";
    }
  }

  static String compare(
      MedleyHistory entry,
      Map<MedleyHistory.Course, MedleyHistory> previous,
      Map<MedleyHistory.Course, Long> best) {
    if (!entry.eligible()) {
      return " · Modified or incomplete";
    }
    var key = entry.course();
    var prior = previous.put(key, entry);
    boolean timed = Set.of("fastest_round", "total_active").contains(key.rules().scoring());
    Long record = best.get(key);
    long score = entry.timeScore();
    best.merge(key, score, Math::min);
    if (prior == null) {
      return "";
    }
    String label = timed && score < record ? " · Personal best" : "";
    return label + " · Previous " + prior.result().trainingDate() + " · " + prior.score();
  }

  static String completed(PlannedWorkoutFile file) {
    StringBuilder out = new StringBuilder();
    for (var item : file.completedWorkouts()) {
      if (item.medley() != null) {
        var block = com.lifttrax.workout.Medley.blockFor(file.weeks(), item);
        out.append("<h3>")
            .append(escapeHtml(block.title()))
            .append("</h3>")
            .append(rounds(block, item.medley()));
      }
    }
    return out.toString();
  }

  private static String rounds(PlannedWorkoutBlock block, MedleyResult result) {
    var html = new StringBuilder();
    for (var round : result.rounds()) {
      html.append("<h4>Round ")
          .append(round.roundNumber())
          .append(round.complete() ? " · complete" : " · partial")
          .append(" · ")
          .append(seconds(round.elapsedMs()))
          .append("</h4><p>Rest before ")
          .append(seconds(round.restBeforeMs()));
      if (round.rpe() != null) {
        html.append(" · RPE ").append(round.rpe());
      }
      html.append(" ").append(escapeHtml(round.notes())).append("</p><ol>");
      for (int i = 0; i < round.exercises().size(); i++) {
        var station = block.exercises().get(i);
        var effort = round.exercises().get(i);
        var target = station.target(round.roundNumber());
        String details =
            station.name()
                + " · "
                + PlannedWorkoutText.plannedSet(target)
                + " "
                + PlannedWorkoutText.exerciseDetails(station);
        String actual =
            effort.performedLift()
                + " · "
                + effort.status()
                + " · "
                + com.lifttrax.models.ExecutionSummaryFormatter.formatMetric(
                    effort.metric(station, round.roundNumber()))
                + " "
                + effort.weight();
        if (station.perSide()) {
          actual += " (" + effort.left() + " left / " + effort.right() + " right)";
        }
        if (effort.rpe() != null) {
          actual += " · RPE " + effort.rpe();
        }
        if (effort.splitMs() != null) {
          actual += " · split " + seconds(effort.splitMs());
        }
        html.append("<li>")
            .append(escapeHtml(details))
            .append("<br>Logged ")
            .append(escapeHtml(actual))
            .append("</li>");
      }
      html.append("</ol>");
    }
    return html.toString();
  }
}
