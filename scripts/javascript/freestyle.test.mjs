import test from 'node:test';
import assert from 'node:assert/strict';
import { page, response, until } from './dom.mjs';

const pick = '.js-session-performed-lift';
const last = '.session-exercise:last-child ';
const finish = '.js-session-next-block';
const lift = 'Browser Squat';

function restore(w, draft) {
  const key = w.document.querySelector('form').dataset.draftKey;
  w.localStorage.setItem(key, JSON.stringify(draft));
}

test('a blank block waits for a choice, then displays library guidance, loading and warm-ups', async t => {
  const p = page(t, 'freestyle');
  assert.equal(p.draft(), null);
  assert.ok(p.$(finish).disabled);
  p.change(pick, lift);
  assert.equal(p.$('.js-freestyle-entry').classList.contains('is-hidden'), false);
  assert.match(p.$('.session-lift-note').textContent, /Isolated browser fixture/);
  assert.match(p.$('.session-history').textContent, /185 lb/);
  p.click('.js-warmup-calculate');
  assert.match(p.$('.js-warmup-result').textContent, /positive rep count/);
  p.change('[name=weightValue]', '225', 'input');
  p.change('[name=metricValue]', '5');
  p.change('.js-session-warmup-bar', '35');
  assert.match(p.$('.js-session-plates-result').textContent, /Exact: 225 lb.*35 lb bar/);
  let request;
  p.w.fetch = async url => {
    request = url;
    return response({ sets: [{load: 135, reps: 5}], finalGapSatisfied: true });
  };
  p.click('.js-warmup-calculate');
  await until(() => !p.$('.js-warmup-calculate').disabled);
  assert.equal(request, '/freestyle-warmups?weight=225&reps=5&bar=35');
  assert.match(p.$('.js-warmup-result').textContent, /135 lb × 5/);
  p.change('[name=weightValue]', '235', 'input');
  assert.equal(p.$('.js-warmup-result').textContent, '');
});

test('multiple cards keep independent modes, survive reload, and submit in one request', async t => {
  const p = page(t, 'freestyle');
  p.change(pick, lift);
  p.change('[name=sessionDate]', '2026-12-01');
  p.change('[name=weightValue]', '205');
  p.change('[name=metricValue]', '6');
  p.change('[name=setCount]', '2');
  p.change('.js-session-bar', '40');
  p.click('.js-add-exercise');
  assert.ok(p.$(finish).disabled);
  p.change(last + pick, lift);
  p.change(last + '[data-control-name=metricType][value=time]', true);
  p.change(last + '[name=metricValue]', '30');
  p.click(last + '.js-add-set');
  assert.equal(p.$('[value=reps]').checked, true);
  const draft = p.draft();
  assert.equal(draft.exercises.length, 2);
  const q = page(t, 'freestyle', { before: w => restore(w, draft) });
  assert.equal(q.$('.js-session-bar').value, '40');
  assert.equal(q.$('[name=sessionDate]').value, '2026-12-01');
  assert.equal(q.all('.js-set-list li').length, 1);
  const requests = [];
  q.w.fetch = async (url, options) => {
    if (url.startsWith('/health')) {return response();}
    requests.push({ url, body: options.body });
    return response('<h1>Workout Saved</h1>');
  };
  q.click(finish);
  q.click(finish);
  await until(() => q.$('h1').textContent === 'Workout Saved');
  assert.equal(requests.length, 1);
  assert.match(requests[0].url, /\/save-freestyle-workout$/);
  const body = requests[0].body;
  assert.equal(body.get('submissionId'), draft.sessionId + ':finish');
  assert.equal(body.get('sessionDate'), '2026-12-01');
  const results = JSON.parse(body.get('sessionResultsJson'));
  assert.equal(results[0].sets.length, 2);
  assert.equal(results[0].sets[0].weight, '205 lb');
  assert.equal(results[1].sets[0].metricType, 'time');
  assert.equal(results[1].sets[0].metricValue, '30');
  assert.equal(q.w.localStorage.length, 0);
});

test('changing to matching sets requires confirmation before clearing individual work', t => {
  const p = page(t, 'freestyle');
  p.change(pick, lift);
  p.change('[name=metricValue]', '3');
  p.click('[data-control-name=setEntryMode][value=individual]');
  p.click(finish);
  assert.match(p.$('.js-session-sync-status').textContent, /Add a set/);
  p.click('.js-add-set');
  p.w.confirm = () => false;
  p.click('[data-control-name=setEntryMode][value=multiple]');
  assert.equal(p.draft().exercises[0].widget.setEntryMode, 'individual');
  assert.equal(p.draft().exercises[0].widget.detailedSets.length, 1);
  p.w.confirm = () => true;
  p.click('[data-control-name=setEntryMode][value=multiple]');
  assert.equal(p.draft().exercises[0].widget.setEntryMode, 'multiple');
  assert.equal(p.draft().exercises[0].widget.detailedSets.length, 0);
});

test('resume list, removal, validation and unavailable exercise recovery protect draft work', t => {
  const p = page(t, 'freestyle');
  p.change(pick, lift);
  p.click(finish);
  assert.match(p.$('.js-session-sync-status').textContent, /Reps/);
  p.change('[name=metricValue]', '8');
  p.click('.js-add-exercise');
  p.click(last + '.js-remove-exercise');
  assert.equal(p.all(pick).length, 1);
  const draft = p.draft();
  const key = p.$('form').dataset.draftKey;
  const list = page(t, 'resume-panel', { before: w => w.localStorage.setItem(key, JSON.stringify(draft)) });
  assert.equal(list.$('.planned-session-resume a').getAttribute('href'), '/freestyle-workout');
  draft.exercises[0].performedLift = 'Unavailable lift';
  const q = page(t, 'freestyle', { before: w => restore(w, draft) });
  assert.equal(q.$(pick).value, '');
  assert.equal(q.draft().exercises[0].performedLift, 'Unavailable lift');
  assert.ok(q.$(finish).disabled);
  q.change(pick, lift);
  assert.equal(q.$('[name=metricValue]').value, '8');
  q.click('.js-remove-exercise');
  assert.equal(q.draft(), null);
  assert.equal(q.$(pick).value, '');
});
