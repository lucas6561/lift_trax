package com.lifttrax.cli;

import com.lifttrax.db.TrainingDataStore;
import com.lifttrax.models.CatalogEntry;
import com.lifttrax.models.Lift;
import com.lifttrax.workout.PlannedWorkoutHistory;
import java.util.Comparator;
import java.util.List;

/** One reusable Work Along card, with a library picker instead of planned targets. */
final class FreestyleWorkoutHtml {
  private FreestyleWorkoutHtml() {}

  static String render(TrainingDataStore db, String owner) throws Exception {
    List<Lift> lifts =
        db.listCatalogEntries().stream()
            .filter(CatalogEntry::enabled)
            .map(CatalogEntry::lift)
            .sorted(Comparator.comparing(Lift::name, String.CASE_INSENSITIVE_ORDER))
            .toList();
    StringBuilder html = new StringBuilder("<h1>Freestyle workout</h1>");
    if (lifts.isEmpty()) {
      return html.append("<p>Add or enable an exercise to start a workout.</p>")
          .append("<a class='compact-btn' href='/?tab=exercises'>Open Exercise Catalog</a>")
          .toString();
    }
    String scope = WebHtml.escapeHtml(PlannedWorkoutSessionHtml.draftPrefix(owner));
    html.append(
        """
        <p class='muted'>Add exercises as you train. Submit the whole block to History when you're done.</p>
        <noscript>This builder needs JavaScript. <a href='/?tab=add-execution'>Use Quick Log</a></noscript>
        <form method='post' action='/save-freestyle-workout' class='planned-session-form freestyle-workout'
            data-draft-key='%sfreestyle' data-owner-scope='%s' data-workout-name='Freestyle workout'>
          <input type='hidden' name='sessionResultsJson' class='js-session-results' value='[]'/>
          <label class='session-date'>Training date <input type='date' name='sessionDate' required/></label>
          <section class='session-block is-current' data-session-block-index='0'>
            <header><h2 class='session-block-label'>Work Along</h2></header>
            <div class='js-freestyle-cards'></div>
            <button type='button' class='secondary js-add-exercise' disabled>Add exercise</button>
          </section>
          <div class='session-block-actions'>
            <button type='button' class='js-session-next-block' disabled>Submit workout</button>
          </div>
        """
            .formatted(scope, scope));
    PlannedWorkoutSessionHtml.appendSessionFooter(html);
    appendTemplate(
        html, lifts, PlannedWorkoutHistory.load(db, lifts.stream().map(Lift::name).toList()));
    return html.append(ClasspathText.script("session-guidance"))
        .append(ClasspathText.script("freestyle"))
        .append(ClasspathText.script("planned-session"))
        .toString();
  }

  private static void appendTemplate(
      StringBuilder html, List<Lift> lifts, PlannedWorkoutHistory.Snapshot history) {
    html.append(
        """
        <template id='freestyle-exercise'>
          <article class='session-exercise'>
            <header>
              <label>Exercise
                <select class='js-session-performed-lift' required>
                  <option value='' disabled selected>Choose an exercise</option>
        """);
    for (Lift lift : lifts) {
      PlannedWorkoutSessionHtml.appendLiftOption(
          html, lift.name(), lift.notes(), history.lookup(lift.name(), false, false, 6), false);
    }
    html.append(
        """
                </select>
              </label>
              <button type='button' class='secondary compact-btn js-remove-exercise'>Remove</button>
            </header>
            <input type='hidden' class='js-session-exercise-state' value='complete'/>
            <div class='js-freestyle-entry is-hidden'>
        """);
    PlannedWorkoutSessionHtml.appendLiftNote(html, "");
    PlannedWorkoutSessionHtml.appendHistory(html, PlannedWorkoutHistory.Summary.empty());
    html.append(
        """
        <details class='session-guidance session-warmup' data-pane='warmups'>
          <summary>Warm-up ramp</summary>
          <label>Bar weight<select class='js-session-warmup-bar'>%s</select></label>
          <p class='muted'>Enter your working weight in pounds and reps below. Warm-ups are for reference only.</p>
          <button type='button' class='secondary compact-btn js-warmup-calculate'>Calculate warm-ups</button>
          <p class='js-warmup-result' role='status'></p>
        </details>
        """
            .formatted(SessionBarWeights.optionsHtml()));
    html.append(SessionBarWeights.plateCalculatorHtml());
    PlannedWorkoutSessionHtml.appendWidget(
        html,
        new WebUiRenderer.AddExecutionPrefill(
            "", "", "1", "", "reps", "", "", "", "", false, false, ""),
        List.of(),
        "freestyle");
    html.append("</div></article></template>");
  }
}
