(function () {
  const panel = document.querySelector('.planned-session-resume');
  if (!panel) {
    return;
  }
  const prefixes = [panel.dataset.draftPrefix || '', panel.dataset.legacyDraftPrefix || '']
    .filter((prefix) => prefix);
  const status = panel.querySelector('.js-planned-session-resume-status');
  const list = panel.querySelector('.js-planned-session-resume-list');

  function showStorageError(message) {
    panel.classList.remove('is-hidden');
    status.textContent = message;
    status.classList.remove('muted');
    status.classList.add('error');
    list.replaceChildren();
  }

  function readDrafts() {
    const drafts = [];
    for (let index = 0; index < localStorage.length; index++) {
      const key = localStorage.key(index);
      if (!key || !prefixes.some((prefix) => key.startsWith(prefix))) {
        continue;
      }
      try {
        const draft = JSON.parse(localStorage.getItem(key) || 'null');
        const freestyle = key === panel.dataset.draftPrefix + 'freestyle';
        if (!draft || typeof draft !== 'object' || (!draft.plannedWorkoutJson && !freestyle)
            || draft.ownerScope !== panel.dataset.draftPrefix) {
          continue;
        }
        drafts.push({key, draft, freestyle});
      } catch (error) {
        // A damaged draft is ignored without hiding other recoverable workouts.
      }
    }
    return drafts.sort((left, right) =>
      String(right.draft.updatedAt || '').localeCompare(String(left.draft.updatedAt || '')));
  }

  function renderDrafts() {
    let drafts;
    try {
      drafts = readDrafts();
    } catch (error) {
      showStorageError('LiftTrax cannot read this phone\'s workout backups.');
      return;
    }
    list.replaceChildren();
    if (drafts.length === 0) {
      panel.classList.add('is-hidden');
      return;
    }
    panel.classList.remove('is-hidden');
    status.textContent = 'Resume where you left off or discard a device backup.';
    status.classList.remove('error');
    status.classList.add('muted');
    drafts.forEach(({key, draft, freestyle}) => {
      const item = document.createElement('li');
      item.className = 'planned-session-resume-item';
      const detail = document.createElement('p');
      const title = document.createElement('strong');
      title.textContent = draft.workoutName || 'Planned workout';
      const description = document.createElement('span');
      const updated = draft.updatedAt ? new Date(draft.updatedAt).toLocaleString() : 'time unavailable';
      const day = draft.dayTitle || draft.dayOfWeek || 'Workout';
      description.className = 'muted';
      description.textContent = `${day} - saved on this phone ${updated}`;
      detail.append(title, document.createElement('br'), description);

      const resume = document.createElement('a');
      resume.className = 'compact-btn';
      resume.textContent = 'Resume';
      resume.href = freestyle ? '/freestyle-workout' : `/planned-workout-session?draft=${encodeURIComponent(key)}`;

      const discard = document.createElement('button');
      discard.type = 'button';
      discard.className = 'secondary compact-btn';
      discard.textContent = 'Discard';
      discard.addEventListener('click', () => {
        if (!window.confirm(`Discard the device backup for ${title.textContent}?`)) {
          return;
        }
        try {
          localStorage.removeItem(key);
          renderDrafts();
        } catch (error) {
          showStorageError('LiftTrax could not discard this phone\'s workout backup.');
        }
      });
      item.append(detail, resume, discard);
      list.append(item);
    });
  }

  renderDrafts();
})();
