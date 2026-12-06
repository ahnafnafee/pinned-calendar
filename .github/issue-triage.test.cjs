const assert = require('node:assert/strict')
const { test } = require('node:test')
const { handle, planMaintenance } = require('./issue-triage.cjs')

const now = Date.parse('2026-07-01T00:00:00Z')
const oldIssue = {
  number: 42, state: 'open', labels: [], user: { type: 'User' },
  title: 'Bug: reminders stop after a restart', updated_at: '2026-04-01T00:00:00Z',
}

test('older open issues receive category labels and stale in one update', () => {
  assert.deepEqual(planMaintenance(oldIssue, now), ['bug', 'area: reminders', 'stale'])
  for (const exempt of [
    { assignees: [{ login: 'maintainer' }] },
    { milestone: { title: 'next' } },
    { labels: [{ name: 'keep-open' }] },
    { title: 'Security issue in reminders' },
    { updated_at: '2026-06-30T00:00:00Z' },
  ]) {
    assert.ok(!planMaintenance({ ...oldIssue, ...exempt }, now).includes('stale'))
  }
  assert.deepEqual(planMaintenance({ ...oldIssue, pull_request: {} }, now), [])
  assert.deepEqual(planMaintenance({ ...oldIssue, state: 'closed' }, now), [])
})

test('bulk maintenance previews without writes and refreshes candidates before applying labels', async () => {
  const writes = []
  const github = {
    paginate: {
      async *iterator(_method, params) {
        assert.equal(params.state, 'open')
        assert.equal(params.direction, 'asc')
        yield { data: [oldIssue] }
      },
    },
    rest: { issues: {
      get: async () => ({ data: { ...oldIssue, updated_at: new Date().toISOString() } }),
      getLabel: async () => ({}),
      addLabels: async ({ labels }) => { writes.push(labels) },
    } },
  }
  const args = {
    github,
    context: {
      repo: { owner: 'example', repo: 'pinned-calendar' }, eventName: 'workflow_dispatch',
      payload: { inputs: { issue_number: '0', dry_run: 'true' } },
    },
    core: { info() {} },
  }
  await handle(args)
  assert.deepEqual(writes, [])
  args.context.payload.inputs.dry_run = 'false'
  await handle(args)
  assert.deepEqual(writes, [['bug', 'area: reminders']])
})

test('a human issue comment clears stale without posting or adding labels', async () => {
  const removals = []
  const args = {
    github: { rest: { issues: {
      get: async () => ({ data: { ...oldIssue, labels: [{ name: 'stale' }] } }),
      removeLabel: async ({ name }) => { removals.push(name) },
    } } },
    context: {
      repo: { owner: 'example', repo: 'pinned-calendar' }, eventName: 'issue_comment',
      payload: { issue: { number: 42 }, comment: { user: { type: 'Bot' } } },
    },
  }
  await handle(args)
  assert.deepEqual(removals, [])
  args.context.payload.comment.user.type = 'User'
  await handle(args)
  assert.deepEqual(removals, ['stale'])
})

test('a bug report without version, device or steps asks for each of them once', () => {
  const { planIssue } = require('./issue-triage.cjs')
  const plan = planIssue({ ...oldIssue, title: 'Bug: notification text is dark in dark mode', body: 'The text is hard to read.' })
  assert.deepEqual(plan.labels, ['bug', 'area: pinned notification', 'area: appearance'])
  assert.equal(plan.requests.length, 3)
  const complete = planIssue({
    ...oldIssue,
    body: [
      '### App version', '4.1.1', '', '### Phone and Android version', 'Pixel 8, Android 16', '',
      '### What happened', 'Text is dark', '', '### Steps to reproduce', '1. Turn on dark mode',
    ].join('\n'),
  })
  assert.deepEqual(complete.requests, [])
})
