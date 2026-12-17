package com.lifttrax.cli;

import static com.lifttrax.cli.WebServerCli.*;

import com.lifttrax.db.TrainingDataStoreProvider;
import com.lifttrax.workout.WorkingSetWarmups;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;

/** Work Along for a single block assembled during training. */
final class FreestyleWorkoutRoutes {
  private FreestyleWorkoutRoutes() {}

  static void show(HttpExchange exchange, TrainingDataStoreProvider rootDb) throws IOException {
    try {
      String body =
          FreestyleWorkoutHtml.render(
              databaseFor(exchange, rootDb), WebAccountRoutes.userIdFor(exchange));
      sendHtml(
          exchange,
          ApplicationShellHtml.wrapPage(
              "Freestyle workout", ApplicationShellHtml.Section.TRAIN, body));
    } catch (Exception e) {
      error(exchange, "Could not start workout", e);
    }
  }

  static void save(HttpExchange exchange, TrainingDataStoreProvider rootDb) throws IOException {
    try {
      var db = databaseFor(exchange, rootDb);
      var form = parseForm(exchange.getRequestBody());
      LocalDate date = LocalDate.parse(form.getOrDefault("sessionDate", ""));
      var summary =
          PlannedWorkoutSessionService.saveFreestyle(
              db, date, form.getOrDefault("sessionResultsJson", "[]"), form.get("submissionId"));
      StringBuilder html = new StringBuilder();
      PlannedWorkoutSessionHtml.appendSummary(html, "Freestyle workout", date, summary, 0, 0, 0);
      html.append("<p><a class='compact-btn' href='/?tab=executions'>View history</a> ")
          .append(
              "<a class='compact-btn secondary' href='/?tab=add-execution'>Back to Train</a></p>");
      sendHtml(
          exchange,
          ApplicationShellHtml.wrapPage(
              "Workout Saved", ApplicationShellHtml.Section.TRAIN, html.toString()));
    } catch (Exception e) {
      error(exchange, "Could not save workout", e);
    }
  }

  private static void error(HttpExchange exchange, String heading, Exception e) throws IOException {
    sendHtml(
        exchange,
        ApplicationShellHtml.wrapPage(
            heading,
            ApplicationShellHtml.Section.TRAIN,
            "<h1>"
                + heading
                + "</h1><p class='status error'>"
                + WebHtml.escapeHtml(e.getMessage())
                + "</p><a href='/?tab=add-execution'>Back to Train</a>"));
  }

  static void warmups(HttpExchange exchange) throws IOException {
    Map<String, String> query = parseQuery(exchange.getRequestURI());
    try {
      double weight = Double.parseDouble(query.getOrDefault("weight", ""));
      int bar = Integer.parseInt(query.getOrDefault("bar", ""));
      int reps = Integer.parseInt(query.getOrDefault("reps", ""));
      // Bound the number of plate configurations evaluated for an interactive request.
      if (!SessionBarWeights.values().contains(bar) || weight > 3000 || weight <= bar) {
        throw new IllegalArgumentException(
            "Choose a bar below the working weight (up to 3,000 lb).");
      }
      sendJson(exchange, 200, WorkingSetWarmups.generate(weight, reps, bar, false));
    } catch (IllegalArgumentException e) {
      sendJson(exchange, 400, Map.of("error", e.getMessage()));
    }
  }
}
