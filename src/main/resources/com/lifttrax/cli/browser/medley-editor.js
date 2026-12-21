(function () {
  const editor = document.querySelector('.medley-editor');
  if (!editor) {return;}
  const host = editor.querySelector('div');
  const lifts = JSON.parse(editor.dataset.lifts);
  const copy = value => JSON.parse(JSON.stringify(value));
  let file;
  let day;
  let block;
  const metrics = {distance_feet: ['distanceFeet'], reps: ['reps'], reps_lr: ['repsLeft', 'repsRight'],
    time_seconds: ['seconds'], reps_range: ['repsMin', 'repsMax']};

  function add(parent, tag, title, style) {
    const node = document.createElement(tag);
    node.textContent = title || '';
    if (style) {node.className = style;}
    parent.append(node);
    return node;
  }
  function action(parent, title, perform) {
    const button = add(parent, 'button', title, 'secondary compact-btn');
    button.type = 'button';
    button.addEventListener('click', () => {perform(); render();});
    return button;
  }
  function input(parent, title, obj, key, settings = {}) {
    const label = add(parent, 'label', title);
    const node = add(label, settings.list ? 'select' : 'input');
    node.dataset.key = key;
    if (settings.list) {
      for (const choice of settings.list) {add(node, 'option', choice.replaceAll('_', ' ')).value = choice;}
    } else if (settings.min !== undefined) {
      Object.assign(node, {type: 'number', min: settings.min, step: settings.step || 1});
      if (settings.max) {node.max = settings.max;}
    }
    node.required = !!settings.required;
    node.value = obj[key] ?? '';
    const update = () => {
      if (node.value === '' && !settings.empty) {delete obj[key];}
      else {obj[key] = node.type === 'number' ? Number(node.value) : node.value;}
    };
    node.addEventListener('input', update);
    node.addEventListener('change', () => {update(); settings.after?.(node.value);});
    return node;
  }
  function station() {
    return {name: '', region: null, type: null, muscles: [], plannedSets: [{metricType: 'distance_feet', deload: false}],
      notes: '', substitutionOptions: [], loadBasis: 'total'};
  }
  function newBlock() {
    block = {order: Math.max(0, ...day.blocks.map(item => item.order)) + 1, title: 'New medley',
      blockType: 'medley', rounds: 1, warmup: false, notes: [], exercises: [station(), station()],
      medley: {scoring: 'completion', transitionRestSeconds: 0}};
    day.blocks.push(block);
  }
  function initialize() {
    if (!editor.open) {return;}
    const source = document.querySelector('.planned-output-form [name=plannedWorkoutJson], .js-planned-workout-json')?.value;
    if (source && !Array.isArray(JSON.parse(source)?.weeks?.[0]?.days)) {
      host.textContent = 'Choose a valid planned workout first.';
      return;
    }
    file = source ? JSON.parse(source) : {metadata: {name: 'Medley training', description: '', totalWeeks: 1, tags: []},
      source: {kind: 'manual', generator: 'LiftTrax', programName: 'Medley training', programSchemaVersion: null},
      weeks: [{weekNumber: 1, days: [{title: 'Event training', dayOfWeek: 'MONDAY', blocks: [], notes: []}]}]};
    file.schemaVersion = 9;
    file.completedWorkouts = [];
    day = file.weeks[0].days[0];
    block = day.blocks.find(b => b.medley);
    if (!source) {newBlock();}
    render();
  }
  editor.addEventListener('toggle', () => {if (!file) {initialize();}});
  document.addEventListener('workout-selected', () => {file = null; initialize();});

  function chooseDay() {
    const days = file.weeks.flatMap(week => week.days.map(item => ({item, label: 'Week ' + week.weekNumber + ' · ' + item.dayOfWeek})));
    const selector = add(add(host, 'label', 'Training day'), 'select');
    for (const {item, label} of days) {
      add(selector, 'option', label).selected = item === day;
    }
    selector.addEventListener('change', () => {
      day = days[selector.selectedIndex].item;
      block = day.blocks.find(b => b.medley);
      render();
    });
    day.blocks.filter(item => item.medley).forEach(item => {
      action(host, 'Edit ' + item.title, () => {block = item;}).disabled = item === block;
    });
    action(host, 'Add medley', newBlock);
    if (block) {
      if (days.length > 1) {
        const destination = add(add(host, 'label', 'Copy to another day'), 'select');
        for (const option of days) {add(destination, 'option', option.label).disabled = option.item === day;}
        destination.selectedIndex = days.findIndex(option => option.item !== day);
        action(host, 'Copy to day', () => {
          day = days[destination.selectedIndex].item;
          block = copy(block);
          block.order = Math.max(0, ...day.blocks.map(item => item.order)) + 1;
          day.blocks.push(block);
        });
      }
      action(host, 'Duplicate medley', () => {
        block = copy(block);
        block.order = Math.max(...day.blocks.map(item => item.order)) + 1;
        block.title += ' copy';
        day.blocks.push(block);
      });
    }
  }
  const intensity = {min: 0, max: 10, step: 0.1};
  function prescription(parent, set, station) {
    const grid = add(parent, 'div', '', 'medley-fields');
    input(grid, 'Target', set, 'metricType', {list: Object.keys(metrics), after(type) {
      Object.values(metrics).flat().forEach(key => delete set[key]);
      if (type !== 'distance_feet') {delete station.perSide;}
      render();
    }});
    for (const key of metrics[set.metricType]) {
      input(grid, key.replace(/([A-Z])/g, ' $1'), set, key, {min: 1, required: true});
    }
    input(grid, 'Weight (include units)', set, 'weight');
    input(grid, 'RPE cap', set, 'rpeCap', intensity);
    input(grid, 'RPE instead of weight', set, 'rpe', intensity);
  }
  function resize(station, count) {
    const sets = station.plannedSets;
    if (!Number.isInteger(count) || count < 1 || count > 1000) {return;}
    while (sets.length < count) {sets.push(copy(sets.at(-1)));}
    sets.length = count;
    sets.forEach((set, i) => {set.setNumber = i + 1;});
  }
  function exercise(item, i) {
    const card = add(host, 'article');
    const items = block.exercises;
    input(card, 'Station ' + (i + 1), item, 'name', {list: [...new Set(['', ...lifts, item.name])], required: true,
      after() {item.region = null; item.type = null; item.muscles = [];}});
    item.loadBasis ??= item.plannedSets[0].weight?.includes('|') ? 'per_hand' : 'total';
    input(card, 'Load shown', item, 'loadBasis', {list: ['total', 'per_hand', 'per_implement']});
    if (item.plannedSets.every(s => s.metricType === 'distance_feet')) {
      const check = add(add(card, 'label', 'Distance per side '), 'input');
      check.type = 'checkbox';
      check.checked = !!item.perSide;
      check.addEventListener('change', () => {item.perSide = check.checked;});
    }
    const varying = item.plannedSets.length > 1;
    item.plannedSets.forEach((set, index) => {
      add(card, 'strong', varying ? 'Round ' + (index + 1) : 'Every round');
      prescription(card, set, item);
    });
    if (block.rounds > 1) {
      action(card, varying ? 'Repeat first target' : 'Edit each round', () => resize(item, varying ? 1 : block.rounds));
    }
    input(card, 'Instructions', item, 'notes', {empty: true});
    input(card, 'Substitutions (comma separated)', {options: item.substitutionOptions.join(', ')}, 'options',
      {after(value) {item.substitutionOptions = [...new Set(value.split(',').map(v => v.trim()).filter(Boolean))];}});
    action(card, 'Move up', () => items.splice(i - 1, 0, ...items.splice(i, 1))).disabled = i === 0;
    action(card, 'Move down', () => items.splice(i + 1, 0, ...items.splice(i, 1))).disabled = i === items.length - 1;
    action(card, 'Duplicate', () => items.splice(i + 1, 0, copy(item)));
    action(card, 'Remove', () => items.splice(i, 1));
  }
  function render() {
    host.replaceChildren();
    add(host, 'p', 'Preview a new copy, then save it as a reusable workout. Completed results stay with the original.');
    input(host, 'Workout name', file.metadata, 'name', {required: true});
    chooseDay();
    if (!block) {return;}
    const grid = add(host, 'div', '', 'medley-fields');
    input(grid, 'Medley name', block, 'title', {required: true});
    input(grid, 'Rounds', block, 'rounds', {min: 1, max: 1000, required: true, after() {
      block.exercises.filter(item => item.plannedSets.length > 1).forEach(item => resize(item, block.rounds));
      render();
    }});
    const rules = block.medley;
    rules.scoring ??= 'completion';
    rules.roundRest ??= {minimumSeconds: 0, maximumSeconds: 0};
    input(grid, 'Minimum rest (s)', rules.roundRest, 'minimumSeconds', {min: 0, required: true});
    input(grid, 'Maximum rest (s)', rules.roundRest, 'maximumSeconds', {min: 0, required: true});
    input(grid, 'Transition (s)', rules, 'transitionRestSeconds', {min: 0});
    input(grid, 'Round limit (s)', rules, 'timeLimitSeconds', {min: 1});
    input(grid, 'Round RPE cap', rules, 'rpeCap', intensity);
    input(grid, 'Scoring', rules, 'scoring', {list: ['completion','fastest_round','total_active','max_work']});
    input(host, 'Block instructions', {notes: block.notes.join(' ')}, 'notes', {after(value) {block.notes = value ? [value] : [];}});
    block.exercises.forEach(exercise);
    action(host, 'Add exercise', () => block.exercises.push(station()));
    const error = add(host, 'p', '', 'status error');
    const preview = add(host, 'button', 'Preview new workout', 'js-medley-preview');
    preview.type = 'button';
    preview.addEventListener('click', () => {
      const invalid = host.querySelector(':invalid');
      if (invalid) {invalid.reportValidity(); return;}
      if (block.exercises.length < 2 || rules.roundRest.minimumSeconds > rules.roundRest.maximumSeconds ||
          (rules.scoring === 'max_work' && !rules.timeLimitSeconds)) {
        error.textContent = 'Check the rest range, include two stations and set a time limit for max work.';
        return;
      }
      file.source.generatedAt = new Date().toISOString();
      const form = document.querySelector('.planned-output-form, .planned-import-form');
      form.querySelector('[name=plannedWorkoutJson]').value = JSON.stringify(file);
      const button = form.querySelector('[formaction="/planned-workout-preview"]');
      button.disabled = false;
      button.click();
    });
  }
})();
