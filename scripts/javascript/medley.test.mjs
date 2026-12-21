import test from 'node:test';
import assert from 'node:assert/strict';
import { page, until, response } from './dom.mjs';

function workout(t, clock, backup) {
  return page(t, 'medley', { before(w) {
    w.Date.now = () => clock.now;
    const form = w.document.querySelector('.planned-session-form');
    if (backup) {w.localStorage.setItem(form.dataset.draftKey, JSON.stringify(backup));}
    const host = form.querySelector('.medley');
    const config = JSON.parse(host.dataset.course);
    config.lifts.push(...config.plan.exercises.map(e => e.name));
    host.dataset.course = JSON.stringify(config);
    w.navigator.wakeLock = {request: async () => ({release() {clock.released = true;}})};
  } });
}
test('countdown, lock, reload, background, review, correction, skips and manual finish', async t => {
  const clock = {now: 1700000000000};
  let p = workout(t, clock);
  p.click('.js-start-round');
  p.click('.js-cancel-round');
  p.change('[data-field=countdown]', '5');
  p.click('.js-start-round');
  assert.equal(p.$('.clock').textContent, 'In 5');
  assert.ok(p.$('.js-session-next-block').disabled);
  clock.now += 15000;
  p = workout(t, clock, p.draft());
  assert.equal(p.$('.clock').textContent, '10.00 s');
  p.click('.js-split');
  await Promise.resolve();
  clock.now += 20000;
  p.document.dispatchEvent(new p.w.Event('visibilitychange'));
  assert.equal(p.$('.clock').textContent, '30.00 s');
  p.click('.js-finish-round');
  await until(() => clock.released);
  clock.now += 6000;
  p.document.dispatchEvent(new p.w.Event('visibilitychange'));
  assert.match(p.$('.recovery').textContent, /Rest 6 s/);
  p.change('[data-field=elapsedMs]', '5');
  p.click('.js-confirm-round');
  assert.match(p.$('.medley').textContent, /Splits must increase/);
  p.change('[data-field=elapsedMs]', '29.5');
  p.change('[data-field=notes]', 'test');
  p.change('[data-field=rpe]', '8');
  p.click('.js-confirm-round');
  p.click('.js-edit-round');
  p.change('[data-field=weight]', '20 kg');
  p.change('[data-field=performedLift]', 'Browser Squat');
  p.click('.js-confirm-round');
  clock.now += 150000;
  p.click('.js-manual-round');
  p.change('[data-field=elapsedMs]', '45');
  p.change('details:nth-of-type(2) [data-field=left]', '12');
  p.change('details:nth-of-type(3) [data-field=status]', 'skipped');
  p.click('.js-confirm-round');
  const [first, second] = p.draft().medleys[0].rounds;
  assert.equal(first.elapsedMs, 29500);
  assert.equal(first.exercises[0].splitMs, 10000);
  assert.equal(first.exercises[0].weight, '20 kg');
  assert.equal(first.exercises[0].performedLift, 'Browser Squat');
  assert.equal(second.restBeforeMs, 111000);
  assert.equal(second.exercises[1].status, 'partial');
  assert.equal(second.exercises[2].value, 0);
  assert.equal(second.complete, false);
  assert.match(p.$('.medley').textContent, /1\/2 complete/);
  assert.equal(p.$('.js-session-next-block').disabled, false);
  let saved;
  p.w.fetch = async (url, options) => {
    if (url === '/save-planned-workout-block') {
      saved = JSON.parse(options.body.get('sessionResultsJson'));
      return response({error: 'test failure'}, 400);
    }
    return response('ok');
  };
  p.click('.js-session-next-block');
  await until(() => saved);
  assert.deepEqual(saved[0].medley.rounds, [first, second]);
});

test('time cap and a shortened side score only actual work', t => {
  const p = page(t, 'medley', {before(w) {
    const host = w.document.querySelector('.medley');
    const config = JSON.parse(host.dataset.course);
    config.plan.medley.scoring = 'max_work';
    config.plan.medley.timeLimitSeconds = 90;
    config.lifts.push(...config.plan.exercises.map(e => e.name));
    host.dataset.course = JSON.stringify(config);
  }});
  p.click('.js-manual-round');
  p.change('[data-field=elapsedMs]', '92', 'input');
  assert.match(p.$('.medley').textContent, /Over time/);
  p.click('.js-confirm-round');
  p.click('.js-manual-round');
  p.change('[data-field=elapsedMs]', '90');
  p.change('details:nth-of-type(2) [data-field=right]', '25');
  p.change('details:nth-of-type(3) [data-field=status]', 'skipped');
  p.click('.js-confirm-round');
  assert.match(p.$('.medley').textContent, /1.75 stations/);
  assert.match(p.$('.medley').textContent, /0\/2 complete/);
});

test('author, reorder, duplicate and preview a ladder', async t => {
  const p = page(t, 'import-workout');
  const editor = p.$('.medley-editor');
  editor.open = true;
  await until(() => editor.querySelector('article'));
  const click = text => [...editor.querySelectorAll('button')].find(b => b.textContent === text && !b.disabled).click();
  p.change('[data-key=rounds]', '2');
  click('Edit each round');
  click('Move down');
  click('Duplicate');
  click('Remove');
  click('Add exercise');
  click('Duplicate medley');
  p.change('[data-key=metricType]', 'reps_lr');
  for (const control of editor.querySelectorAll('input:required,select:required')) {
    if (!control.value) {
      control.value = control.tagName === 'SELECT' ? 'Browser Squat' : '4';
      control.dispatchEvent(new p.w.Event('change', {bubbles: true}));
    }
  }
  p.$('.planned-import-form').addEventListener('submit', event => event.preventDefault());
  click('Preview new workout');
  const file = JSON.parse(p.$('.js-planned-workout-json').value);
  assert.equal(file.schemaVersion, 9);
  assert.equal(file.weeks[0].days[0].blocks.length, 2);
  assert.equal(file.weeks[0].days[0].blocks[1].exercises[0].plannedSets[0].repsLeft, 4);
});
