(function () {
  window.LiftTraxFreestyle = function (form, {
    bindExecutionWidget, updateLiftNote, updateLiftHistory, persistDraft, setSyncStatus,
    setEntryMode, widgetDetailedSets, fetchWithTimeout
  }) {
    const cards = form.querySelector('.js-freestyle-cards');
    const template = document.querySelector('#freestyle-exercise');
    const add = form.querySelector('.js-add-exercise');
    const finish = form.querySelector('.js-session-next-block');
    const date = form.querySelector('[name=sessionDate]');
    const now = new Date();
    date.value = new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
    let sequence = 0;

    function refresh() {
      const ready = cards.childElementCount > 0 && !cards.querySelector('select:required:invalid');
      add.disabled = !ready;
      finish.disabled = !ready;
      for (const card of cards.children) {
        const pick = card.querySelector('.js-session-performed-lift');
        card.querySelector('.js-remove-exercise').hidden = !pick.value && cards.childElementCount === 1;
        card.querySelector('.js-freestyle-entry').classList.toggle('is-hidden', !pick.value);
      }
    }

    function appendCard(saved) {
      const fragment = template.content.cloneNode(true);
      const card = fragment.querySelector('.session-exercise');
      const pick = card.querySelector('.js-session-performed-lift');
      const widget = card.querySelector('.js-session-execution-input');
      const key = saved?.exerciseKey || 'free-' + (++sequence);
      card.dataset.exerciseKey = key;
      // Each cloned radio group must be independent even after removing an earlier card.
      for (const radio of card.querySelectorAll('input[type=radio]')) {
        radio.name = radio.dataset.controlName + '-' + key;
      }
      widget.querySelector('[name=date]').closest('label').remove();
      if (saved?.performedLift) {
        pick.value = saved.performedLift;
        if (!pick.value) {
          pick.selectedIndex = 0;
          card.dataset.unavailableLift = saved.performedLift;
          pick.options[0].textContent = saved.performedLift + ' unavailable — choose a replacement';
        }
      }
      pick.addEventListener('change', () => {
        delete card.dataset.unavailableLift;
        updateLiftNote(card);
        updateLiftHistory(card);
        card.querySelector('.js-session-load-last-status').textContent = '';
        refresh();
      });
      card.querySelector('.js-remove-exercise').addEventListener('click', () => {
        const name = pick.value || card.dataset.unavailableLift;
        if (name && !window.confirm('Remove ' + name + ' and its sets from this workout?')) {
          return;
        }
        card.remove();
        ensureCard();
        refresh();
        persistDraft();
        (add.disabled ? cards.querySelector('select:invalid') : add)?.focus();
      });
      bindExecutionWidget(widget);
      widget.querySelector('[data-control-name=setEntryMode][value=multiple]').addEventListener('change', event => {
        if (event.target.checked && widgetDetailedSets(widget).length) {
          if (window.confirm('Clear the individual set log and switch to matching sets?')) {
            widget.querySelector('.js-clear-sets').click();
          } else {
            widget.querySelector('[data-control-name=setEntryMode][value=individual]').click();
          }
        }
      });
      window.LiftTraxSessionGuidance.bind(fragment, persistDraft);
      bindFreestyleWarmups(card, fetchWithTimeout);
      cards.append(fragment);
      refresh();
      return pick;
    }

    function ensureCard() {
      if (!cards.childElementCount) {
        appendCard();
      }
    }

    function restore(exercises) {
      for (const exercise of exercises) {
        if (/^free-\d+$/.test(exercise.exerciseKey)) {
          sequence = Math.max(sequence, Number(exercise.exerciseKey.slice(5)));
          appendCard(exercise);
        }
      }
    }

    add.addEventListener('click', () => {
      const pick = appendCard();
      pick.focus();
      persistDraft();
    });

    function validateEntry(widget) {
      const controls = widget.querySelectorAll('input[type=number]');
      for (const field of controls) {
        if (field.closest('.is-hidden')) {
          continue;
        }
        const required = ['metricValue', 'metricLeft', 'metricRight', 'setCount', 'setCopies'].includes(field.name);
        field.required = required;
        if (!field.checkValidity()) {
          const more = field.closest('.session-entry-more');
          if (more) {
            more.open = true;
          }
          field.focus();
          field.reportValidity();
          setSyncStatus('Enter a valid ' + field.closest('label').textContent.trim() + ' value.', true, false);
          return false;
        }
      }
      return true;
    }

    function validate() {
      if (!date.reportValidity() || !cards.childElementCount) {
        return false;
      }
      for (const card of cards.children) {
        const pick = card.querySelector('.js-session-performed-lift');
        if (!pick.reportValidity()) {
          return false;
        }
        const widget = card.querySelector('.js-session-execution-input');
        if (setEntryMode(widget) === 'individual') {
          if (!widgetDetailedSets(widget).length) {
            widget.querySelector('.session-entry-more').open = true;
            widget.querySelector('.js-add-set').focus();
            setSyncStatus('Add a set to the log for ' + pick.value + ' or use matching sets.', true, false);
            return false;
          }
        } else if (!validateEntry(widget)) {
          return false;
        }
      }
      return true;
    }

    return { ensureCard, restore, validate, validateEntry,
      hasWork: () => Boolean(cards.querySelector('.js-session-performed-lift:valid, [data-unavailable-lift]')) };
  };

  function bindFreestyleWarmups(card, fetchWithTimeout) {
    const output = card.querySelector('.js-warmup-result');
    const button = card.querySelector('.js-warmup-calculate');
    function inputs() {
      const weight = card.querySelector('[name=weightValue]').value;
      const reps = card.querySelector('[name=metricValue]').value;
      const bar = card.querySelector('.js-session-bar').value;
      if (!card.querySelector('[data-control-name=metricType][value=reps]:checked')
          || !card.querySelector('[data-control-name=weightMode][value=weight]:checked')
          || card.querySelector('[name=weightUnit]').value !== 'lb'
          || !(Number(weight) > 0 && Number.isInteger(Number(reps)) && Number(reps) > 0)) {
        return '';
      }
      return new URLSearchParams({ weight, reps, bar }).toString();
    }
    let previous = '';
    function invalidate() {
      if (inputs() !== previous) {
        output.textContent = '';
      }
    }
    card.addEventListener('input', invalidate);
    card.addEventListener('change', invalidate);
    button.addEventListener('click', async () => {
      const query = inputs();
      previous = query;
      if (!query) {
        output.textContent = 'Enter a barbell weight in pounds and a positive rep count.';
        return;
      }
      button.disabled = true;
      output.textContent = 'Calculating…';
      try {
        const response = await fetchWithTimeout('/freestyle-warmups?' + query, { credentials: 'same-origin' }, 15000);
        const result = await response.json();
        if (inputs() === query) {
          output.textContent = response.ok
            ? result.sets.map(set => set.load + ' lb × ' + set.reps).join(' → ')
              + (result.finalGapSatisfied ? '' : ' Check the spacing before your working set.')
            : result.error;
        }
      } catch (error) {
        output.textContent = 'Could not calculate warm-ups. Check your connection and try again.';
      } finally {
        button.disabled = false;
        invalidate();
      }
    });
  }
})();
