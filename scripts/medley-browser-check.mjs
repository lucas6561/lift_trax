import { readFile } from 'node:fs/promises';

export async function checkMedley({send, evaluate, navigate, waitFor, once, screenshot, assert}, mobile) {
  const file = JSON.parse(await readFile('shared/workouts/examples/medley-distance-v9.json', 'utf8'));
  for (const week of file.weeks) {
    const block = week.days[0].blocks[0];
    block.exercises.forEach(item => {item.name = 'Browser Squat';});
    block.rounds = 2;
  }
  await navigate('/?tab=import-workout', 'workouts');
  const loaded = once('Page.loadEventFired');
  await evaluate(`(() => {
    const form = document.querySelector('.planned-import-form');
    form.querySelector('[name=plannedWorkoutJson]').value = ${JSON.stringify(JSON.stringify(file))};
    const button = form.querySelector('[formaction="/planned-workout-work-along"]');
    button.disabled = false;
    button.click();
  })()`);
  await loaded;
  await waitFor("document.querySelector('.planned-workalong-form')", 'medley chooser');
  const started = once('Page.loadEventFired');
  await evaluate("document.querySelector('.planned-workalong-form button').click()");
  await started;
  await waitFor("!!document.querySelector('.js-start-round')", 'start medley');
  assert(await evaluate("document.querySelector('.medley').textContent.includes('150lb|150lb')"), 'Missing implement load');
  await evaluate(`(() => {
    const select = document.querySelector('[data-field=countdown]');
    select.value = '3';
    select.dispatchEvent(new Event('change', {bubbles:true}));
    document.querySelector('.js-start-round').click();
  })()`);
  const reload = once('Page.loadEventFired');
  await send('Page.reload');
  await reload;
  await waitFor("document.querySelector('.js-finish-round')?.disabled === false", 'round resumed');
  assert(await evaluate('document.documentElement.scrollWidth <= innerWidth + 1'), 'Medley causes horizontal overflow');
  await screenshot((mobile ? 'mobile' : 'desktop') + '-medley.png');
  await evaluate("document.querySelector('.js-finish-round').click()");
  await evaluate("document.querySelector('.js-confirm-round').click()");
  await waitFor("!!document.querySelector('.recovery') && !!document.querySelector('.js-manual-round')", 'rest');
  await evaluate(`(() => {
    document.querySelector('.js-manual-round').click();
    const input = document.querySelector('[data-field=elapsedMs]');
    input.value = '45';
    input.dispatchEvent(new Event('input', {bubbles:true}));
    document.querySelector('.js-confirm-round').click();
    document.querySelector('.js-session-next-block').click();
  })()`);
  await waitFor("document.querySelector('h1')?.textContent === 'Workout Saved'", 'save medley');
  await navigate('/?tab=executions', 'history');
  assert(await evaluate("document.body.textContent.includes('Download completed medley JSON')"), 'Medley history missing');
}
