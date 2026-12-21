package com.lifttrax.cli;

import com.lifttrax.db.TrainingDataStore;
import com.lifttrax.db.TrainingDataStore.MedleyLink;
import com.lifttrax.workout.MedleyResult;
import com.lifttrax.workout.PlannedWorkoutFile;
import com.lifttrax.workout.PlannedWorkoutFile.PlannedWorkoutBlock;
import com.lifttrax.workout.PlannedWorkoutJson;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A submission snapshot and its non-skipped executions in round/station order. */
record MedleyHistory(PlannedWorkoutFile document, List<MedleyLink> links) {
  static List<MedleyHistory> load(TrainingDataStore db, LocalDate from, LocalDate to)
      throws Exception {
    List<MedleyHistory> entries = new ArrayList<>();
    for (var row : db.medleyHistory()) {
      var item = new MedleyHistory(PlannedWorkoutJson.readString(row.document()), row.links());
      var date = LocalDate.parse(item.result().trainingDate());
      if ((from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to))) {
        entries.add(item);
      }
    }
    entries.sort(java.util.Comparator.comparing(entry -> entry.result().trainingDate()));
    return entries;
  }

  PlannedWorkoutBlock block() {
    return document.weeks().get(0).days().get(0).blocks().get(0);
  }

  MedleyResult result() {
    return document.completedWorkouts().get(0).medley();
  }

  long active() {
    return result().rounds().stream().mapToLong(MedleyResult.Round::elapsedMs).sum();
  }

  private java.util.LongSummaryStatistics times() {
    return result().rounds().stream()
        .filter(MedleyResult.Round::complete)
        .mapToLong(MedleyResult.Round::elapsedMs)
        .summaryStatistics();
  }

  String summary() {
    var rounds = result().rounds();
    var times = times();
    String speed =
        times.getCount() == 0
            ? ""
            : " · fastest " + seconds(times.getMin()) + " · average " + seconds(times.getAverage());
    return times.getCount()
        + "/"
        + rounds.size()
        + " complete"
        + speed
        + " · active "
        + seconds(active())
        + " · elapsed "
        + seconds(rounds.get(rounds.size() - 1).finishMs() - rounds.get(0).startMs())
        + " · "
        + score();
  }

  String score() {
    return switch (block().medley().scoring()) {
      case "max_work" -> String.format(Locale.ROOT, "%.2f stations", work());
      case "fastest_round" ->
          times().getCount() == 0 ? "No time" : "Score " + seconds(times().getMin());
      case "total_active" ->
          times().getCount() == block().rounds() ? "Score " + seconds(active()) : "Incomplete";
      default -> "Completion";
    };
  }

  double work() {
    double total = 0;
    for (var round : result().rounds()) {
      if (round.elapsedMs() > block().medley().timeLimitSeconds() * 1000L) {
        continue;
      }
      for (int i = 0; i < round.exercises().size(); i++) {
        total += round.exercises().get(i).fraction(block().exercises().get(i), round.roundNumber());
      }
    }
    return total;
  }

  static String seconds(double ms) {
    return String.format(Locale.ROOT, "%.2f s", ms / 1000);
  }

  // Compare only whole, unmodified courses. Never reduce weights to a numeric sum.
  boolean eligible() {
    if (times().getCount() != block().rounds() || block().warmup()) {
      return false;
    }
    for (var round : result().rounds()) {
      for (int i = 0; i < round.exercises().size(); i++) {
        var station = block().exercises().get(i);
        if (!round.exercises().get(i).prescribed(station, round.roundNumber())) {
          return false;
        }
      }
    }
    return true;
  }

  record Course(
      String title,
      int rounds,
      com.lifttrax.workout.Medley rules,
      List<Station> stations,
      List<String> catalogIds) {}

  record Station(
      String name, String basis, boolean perSide, PlannedWorkoutFile.PlannedSetTarget target) {}

  Course course() {
    List<Station> stations = new ArrayList<>();
    for (int round = 1; round <= block().rounds(); round++) {
      for (var e : block().exercises()) {
        stations.add(new Station(e.name(), e.loadBasis(), e.perSide(), e.target(round)));
      }
    }
    return new Course(
        block().title(),
        block().rounds(),
        block().medley(),
        stations,
        links.stream().map(MedleyLink::catalogId).toList());
  }

  long timeScore() {
    return "fastest_round".equals(block().medley().scoring()) ? times().getMin() : active();
  }
}
