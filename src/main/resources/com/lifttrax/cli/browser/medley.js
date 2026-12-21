(function () {
  const seconds = ms => (ms / 1000).toFixed(2) + ' s';
  function element(parent, tag, text, style) {
    const node = document.createElement(tag);
    if (text !== undefined) {node.textContent = text;}
    if (style) {node.className = style;}
    parent.append(node);
    return node;
  }
  function button(parent, label, name, action, primary = false) {
    const node = element(parent, 'button', label, (primary ? 'round-action' : 'secondary compact-btn') + ' js-' + name);
    node.type = 'button';
    node.addEventListener('click', action);
    return node;
  }
  function field(parent, title, item, key, options = {}) {
    const label = element(parent, 'label', title);
    const input = element(label, options.list ? 'select' : 'input');
    input.dataset.field = key;
    const scale = options.scale || 1;
    if (options.list) {
      for (const value of options.list) {element(input, 'option', value).value = value;}
    } else if (!options.text) {
      Object.assign(input, {type: 'number', min: options.min ?? 0, step: options.step || 1, required: !options.optional});
      if (options.max) {input.max = options.max;}
    }
    input.value = item[key] === null ? '' : (scale === 1 ? item[key] : item[key] / scale);
    function update() {
      if (options.text || options.list) {item[key] = input.value;}
      else {item[key] = input.value === '' ? null : Number(input.value) * scale;}
      if (scale !== 1 && item[key] !== null) {item[key] = Math.round(item[key]);}
    }
    input.addEventListener('input', update);
    input.addEventListener('change', update);
    return input;
  }
  const rpe = {max: 10, step: 0.1, optional: true};
  const time = {min: 0.001, max: 86400, step: 0.001, scale: 1000};
  function target(station, n) {
    return station.plannedSets.length === 1 ? station.plannedSets[0] : station.plannedSets[n];
  }
  function basis(station, set) {
    return (station.loadBasis || (set.weight?.includes('|') ? 'per_hand' : 'total')).replaceAll('_', ' ');
  }
  function measures(station, n) {
    const set = target(station, n);
    if (station.perSide) {return {left: set.distanceFeet, right: set.distanceFeet, value: 0};}
    if (set.metricType === 'reps_lr') {return {left: set.repsLeft, right: set.repsRight, value: 0};}
    return {left: null, right: null, value: set.reps ?? set.repsMax ?? set.seconds ?? set.distanceFeet};
  }
  function meets(station, n, actual) {
    const expected = measures(station, n);
    expected.value = target(station, n).repsMin ?? expected.value;
    return actual.status === 'complete' && actual.value >= expected.value &&
      actual.left >= expected.left && actual.right >= expected.right;
  }
  function reviewStation(parent, station, effort, n, lifts, index) {
    const details = element(parent, 'details');
    element(details, 'summary', (index + 1) + '. ' + station.name + ' · ' + effort.status);
    const fields = element(details, 'div', '', 'medley-fields');
    const status = field(fields, 'Result', effort, 'status', {list: ['complete', 'partial', 'missed', 'skipped']});
    const choices = [...new Set([station.name, ...station.substitutionOptions, ...lifts, effort.performedLift])];
    const lift = field(fields, 'Performed lift', effort, 'performedLift', {list: choices});
    const set = target(station, n);
    field(fields, 'Weight · ' + basis(station, set), effort, 'weight', {text: true});
    const unit = set.distanceFeet ? 'ft' : set.seconds ? 'seconds' : 'reps';
    if (effort.left !== null) {
      field(fields, 'Left ' + unit, effort, 'left');
      field(fields, 'Right ' + unit, effort, 'right');
    } else {
      field(fields, unit, effort, 'value');
    }
    field(fields, 'RPE', effort, 'rpe', rpe);
    field(fields, 'Split (s)', effort, 'splitMs', {...time, optional: true});
    const warning = element(details, 'p', '', 'status error');
    function check() {
      const missing = !lifts.includes(lift.value) && status.value !== 'skipped';
      warning.textContent = missing ? 'Choose a lift from your library or skip this station.' : '';
      lift.setCustomValidity(warning.textContent);
      if (missing) {details.open = true;}
      fields.querySelectorAll('input').forEach(node => {node.disabled = status.value === 'skipped';});
      details.querySelector('summary').textContent = (index + 1) + '. ' + lift.value + ' · ' + status.value;
    }
    lift.addEventListener('change', check);
    status.addEventListener('change', check);
    check();
  }
  function workScore(plan, rounds) {
    const ratio = (actual, goal) => Math.min(1, actual / goal);
    return rounds.reduce((total, round, n) => {
      if (round.elapsedMs > plan.medley.timeLimitSeconds * 1000) {return total;}
      return total + round.exercises.reduce((score, effort, i) => {
        if (['skipped','missed'].includes(effort.status)) {return score;}
        const station = plan.exercises[i];
        const expected = measures(station, n);
        if (expected.left === null) {return score + ratio(effort.value, target(station, n).repsMin ?? expected.value);}
        return score + (ratio(effort.left, expected.left) + ratio(effort.right, expected.right)) / 2;
      }, 0);
    }, 0);
  }
  function summary(host, rounds, plan) {
    const times = rounds.filter(r => r.complete).map(r => r.elapsedMs);
    const sum = values => values.reduce((a, b) => a + b, 0);
    element(host, 'h3', 'Medley summary');
    element(host, 'p', times.length + '/' + rounds.length + ' complete · Active ' +
      seconds(sum(rounds.map(r => r.elapsedMs))) + ' · Elapsed ' + seconds(rounds.at(-1).finishMs - rounds[0].startMs));
    if (plan.medley.scoring === 'max_work') {
      element(host, 'p', 'Work · ' + workScore(plan, rounds).toFixed(2) + ' stations');
    }
    if (times.length) {
      element(host, 'p', 'Fastest ' + seconds(Math.min(...times)) + ' · Average ' + seconds(sum(times) / times.length));
    }
  }

  function reviewControls(host, plan, lifts, state, n, cap, changed) {
    const round = state.review;
    const fields = element(host, 'div', '', 'medley-fields');
    field(fields, 'Round time (s)', round, 'elapsedMs', time);
    field(fields, 'Round RPE', round, 'rpe', rpe);
    field(fields, 'Round notes', round, 'notes', {text: true});
    const prompt = element(host, 'p');
    function capNotice() {
      prompt.textContent = round.elapsedMs > cap ?
        'Over time. Record only work done by the limit and correct the time, or save as incomplete.' :
        'Check the targets above. Expand a station to correct or skip it.';
    }
    fields.addEventListener('input', capNotice);
    capNotice();
    round.exercises.forEach((effort, i) => reviewStation(host, plan.exercises[i], effort, n, lifts, i));
    const error = element(host, 'p', '', 'status error');
    button(host, 'Confirm round', 'confirm-round', () => confirm(error), true);
    button(host, n < state.rounds.length ? 'Discard changes' : 'Discard this round', 'discard-round', () => {
      state.review = null;
      changed();
    });
    function confirm(error) {
      const invalid = host.querySelector(':invalid');
      if (invalid) {
        const details = invalid.closest('details');
        if (details) {details.open = true;}
        invalid.reportValidity();
        return;
      }
      const round = state.review;
      let last = 0;
      for (const effort of round.exercises) {
        if (effort.splitMs !== null) {
          if (effort.splitMs <= last || effort.splitMs > round.elapsedMs) {
            error.textContent = 'Splits must increase and fit within the round.';
            return;
          }
          last = effort.splitMs;
        }
        if (effort.status === 'skipped') {
          effort.value = 0;
          if (effort.left !== null) {effort.left = 0; effort.right = 0;}
          effort.weight = '';
        }
        if (effort.status === 'complete' && !(effort.value || effort.left || effort.right)) {
          error.textContent = 'Mark zero work as missed or skipped.';
          return;
        }
      }
      const prior = state.rounds[n - 1]?.finishMs || 0;
      if (round.startMs === round.finishMs && !state.rounds[n]) {round.startMs = Math.max(prior, round.finishMs - round.elapsedMs);}
      round.restBeforeMs = n ? round.startMs - prior : 0;
      round.exercises.forEach((effort, i) => {
        if (effort.status === 'complete' && !meets(plan.exercises[i], n, effort)) {effort.status = 'partial';}
      });
      round.complete = round.elapsedMs <= cap && round.exercises.every(e => e.status === 'complete');
      state.rounds[n] = round;
      state.review = null;
      changed();
      host.scrollIntoView({block: 'start'});
    }
  }

  function canRestore(saved, plan) {
    if (!Array.isArray(saved?.rounds) || saved.rounds.length > plan.rounds) {return false;}
    if (saved.running && (!Number.isFinite(saved.running.startMs) ||
        !Array.isArray(saved.running.splits) || saved.rounds.length >= plan.rounds)) {return false;}
    const records = saved.review ? [...saved.rounds, saved.review] : saved.rounds;
    return records.every(round => Number.isInteger(round?.roundNumber) && round.roundNumber >= 1 &&
      round.roundNumber <= plan.rounds && Array.isArray(round.exercises) &&
      round.exercises.length === plan.exercises.length && round.exercises.every(e => !!e?.performedLift));
  }

  window.LiftTraxMedley = function (host, save) {
    const {plan, lifts, targets} = JSON.parse(host.dataset.course);
    const rules = plan.medley;
    let state = {rounds: [], countdown: '0', running: null, review: null};
    let lock;
    let acquiring = false;
    const cap = rules.timeLimitSeconds ? rules.timeLimitSeconds * 1000 : Infinity;
    const ready = () => !state.review && state.rounds.length === plan.rounds;
    const suggestion = (i, n) => targets[i].length === 1 ? targets[i][0] : targets[i][n];

    async function wake() {
      if (!navigator.wakeLock || acquiring || document.hidden) {return;}
      if (!state.running) {
        await lock?.release();
        lock = null;
      } else if (!lock || lock.released) {
        acquiring = true;
        try {
          lock = await navigator.wakeLock.request('screen');
          if (!state.running) {await lock.release();}
        } catch (error) {
          // Background and power-saving modes can refuse the lock. The clock uses timestamps.
        } finally {acquiring = false;}
      }
    }
    function tick() {
      const now = Date.now();
      const clock = host.querySelector('.clock');
      if (clock && state.running) {
        const elapsed = now - state.running.startMs;
        clock.textContent = elapsed < 0 ? 'In ' + Math.ceil(-elapsed / 1000) : seconds(elapsed);
        clock.classList.toggle('over', elapsed > cap);
        host.querySelector('.js-finish-round').disabled = elapsed <= 0;
      }
      const recovery = host.querySelector('.recovery');
      if (recovery) {
        const rest = rules.roundRest;
        const elapsed = Math.max(0, Math.floor((now - Number(recovery.dataset.finish)) / 1000));
        recovery.textContent = 'Rest ' + elapsed + ' s' + (rest ?
          ' · ' + (elapsed < rest.minimumSeconds ? (rest.minimumSeconds - elapsed) + ' s until ready' :
            elapsed <= rest.maximumSeconds ? 'Ready' : 'Past range') : '');
      }
    }
    function render() {
      host.replaceChildren();
      const n = state.review ? state.review.roundNumber - 1 : state.rounds.length;
      if (ready()) {summary(host, state.rounds, plan);}
      else {
        element(host, 'h3', 'Round ' + (n + 1) + ' of ' + plan.rounds);
        if (rules.timeLimitSeconds) {element(host, 'strong', 'Limit ' + rules.timeLimitSeconds + ' s');}
        const previous = state.rounds.at(-1);
        if (previous && !state.review) {element(host, 'p', 'Last round · ' + roundLabel(previous));}
        const finish = state.rounds[n] ? previous?.finishMs : state.review?.finishMs ?? previous?.finishMs;
        if (!state.running && finish && Math.max(state.rounds.length, state.review ? n + 1 : 0) < plan.rounds) {
          element(host, 'div', '', 'recovery').dataset.finish = finish;
        }
        if (state.running) {runningControls();}
        sequence(n);
        if (state.review) {reviewControls(host, plan, lifts, state, n, cap, changed);}
        else if (!state.running) {startControls();}
      }
      if (!state.running && !state.review) {
        state.rounds.forEach((round, i) => button(host, 'Edit round ' + (i + 1) + ' · ' + roundLabel(round), 'edit-round', () => {
          state.review = JSON.parse(JSON.stringify(round));
          changed();
        }));
      }
      tick();
      wake();
    }
    function roundLabel(round) {
      return seconds(round.elapsedMs) + (round.complete ? ' complete' : ' partial') + (round.rpe === null ? '' : ' · RPE ' + round.rpe);
    }
    function changed() {
      render();
      save();
    }
    function sequence(n) {
      const list = element(host, 'ol');
      plan.exercises.forEach((station, i) => {
        const item = element(list, 'li');
        element(item, 'strong', station.name);
        const hint = suggestion(i, n);
        const set = target(station, n);
        const load = hint.load && !set.weight ? ' · suggested ' + hint.load : '';
        element(item, 'span', hint.text + (station.perSide ? ' per side' : '') + load +
          (hint.load || set.weight ? ' · ' + basis(station, set) : ''));
        if (station.notes) {element(item, 'small', station.notes);}
        if (state.running?.splits[i]) {element(item, 'span', 'Split ' + seconds(state.running.splits[i]));}
      });
    }
    function startControls() {
      field(host, 'Countdown (s)', state, 'countdown', {list: ['0','3','5','10']});
      button(host, 'Start Round', 'start-round', () => {
        state.running = {startMs: Date.now() + Number(state.countdown) * 1000, splits: []};
        changed();
        host.scrollIntoView({block: 'center'});
      }, true);
      button(host, 'Enter time manually', 'manual-round', () => finish(true));
    }
    function runningControls() {
      element(host, 'div', '', 'clock');
      button(host, 'Finish Round', 'finish-round', () => finish(false), true);
      if (state.running.splits.length < plan.exercises.length) {
        button(host, 'Split ' + (state.running.splits.length + 1), 'split', () => {
          const elapsed = Date.now() - state.running.startMs;
          if (elapsed > (state.running.splits.at(-1) || 0)) {
            state.running.splits.push(elapsed);
            changed();
          }
        });
      }
      button(host, 'Cancel start', 'cancel-round', () => {state.running = null; changed();});
    }
    function finish(manual) {
      const finishMs = Math.max(Date.now(), state.rounds.at(-1)?.finishMs || 0);
      const startMs = manual ? finishMs : Math.max(state.running.startMs, state.rounds.at(-1)?.finishMs || 0);
      const n = state.rounds.length;
      const elapsedMs = manual ? null : finishMs - startMs;
      const exercises = plan.exercises.map((station, i) => ({
        performedLift: station.name, status: 'complete', weight: suggestion(i, n).load || '',
        ...measures(station, n), rpe: null, splitMs: state.running?.splits[i] ?? null
      }));
      state.review = {roundNumber: n + 1, startMs, finishMs, elapsedMs, restBeforeMs: 0, rpe: null, notes: '', exercises};
      state.running = null;
      changed();
    }
    window.setInterval(() => {
      if (!host.closest('.is-hidden') && !host.closest('[data-session-block-saved=true]')) {tick();}
    }, 100);
    document.addEventListener('visibilitychange', () => {tick(); wake();});
    render();
    return {
      ready, busy: () => !!state.running, started: () => !!(state.running || state.review || state.rounds.length),
      draft: () => state,
      restore(saved) {if (canRestore(saved, plan)) {state = saved; render();}},
      result: () => ({medley: {blockOrder: plan.order, trainingDate: host.closest('form').querySelector('[name=sessionDate]').value, rounds: state.rounds}})
    };
  };
})();
