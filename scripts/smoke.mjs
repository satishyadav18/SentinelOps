import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { setTimeout as sleep } from 'node:timers/promises'

const env = new Map((await readFile(process.env.SMOKE_ENV_FILE || new URL('../.env', import.meta.url), 'utf8'))
  .split(/\r?\n/).filter(line => line.includes('=')).map(line => {
    const split = line.indexOf('=')
    return [line.slice(0, split), line.slice(split + 1)]
  }))
const base = process.env.SMOKE_BASE_URL || 'http://127.0.0.1:4173'
const admin = env.get('ADMIN_TOKEN')
const viewer = env.get('VIEWER_TOKEN')
assert.ok(admin && viewer, 'Run scripts/Initialize-Access.ps1 first')

async function request(path, status, {method = 'GET', body, token = admin} = {}) {
  const response = await fetch(base + path, {
    method, headers: { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' },
    body: JSON.stringify(body), signal: AbortSignal.timeout(45000),
  })
  assert.equal(response.status, status, method + ' ' + path)
  if (status === 204 || status === 401 || status === 403) return
  return response.json()
}
let path
try {
  const dashboard = await fetch(base)
  assert.match(await dashboard.text(), /<title>SentinelOps<\/title>/)
  assert.equal((await request('/actuator/health', 200)).status, 'UP')
  await request('/api/incidents', 401, { token: 'invalid' })
  const title = 'Smoke test downstream timeout ' + crypto.randomUUID()
  const incident = await request('/api/incidents', 201, {
    method: 'POST', body: {title, serviceName: 'smoke-local', severity: 'CRITICAL'},
  })
  path = '/api/incidents/' + incident.id
  await request(path, 403, { method: 'DELETE', token: viewer })
  const deadline = Date.now() + 65_000
  let jobs = []
  while (Date.now() < deadline) {
    jobs = await request(path + '/investigations', 200)
    if (jobs.some(item => item.state === 'COMPLETED')) break
    await sleep(1000)
  }
  const auto = jobs.find(item => item.state === 'COMPLETED')
  assert.ok(auto, 'Expected a completed Kafka-triggered investigation')
  assert.equal(auto.findings.mode, 'local-rules')
  assert.equal(auto.findings.retrieval, 'local')
  const manual = await request(path + '/investigations', 200, {
    method: 'POST', body: {logs: '504 gateway timeout\nconnection refused'},
  })
  assert.equal(manual.state, 'COMPLETED')
  assert.ok(manual.findings.evidence.some(signal => signal.signal === 'connection'))
  await request(path + '/status', 409, {method: 'PATCH', body: {status: 'CLOSED'}})
  for (const status of ['INVESTIGATING', 'RESOLVED', 'CLOSED']) {
    await request(path + '/status', 200, {method: 'PATCH', body: {status}})
  }
  assert.equal((await request(path + '/history', 200, {token: viewer})).length, 4)
  const matches = await request('/api/incidents?severity=CRITICAL&status=CLOSED&title=' + encodeURIComponent(title), 200)
  assert.equal(matches.totalElements, 1)
  console.log('Dashboard, health, access control, Kafka, analysis, Qdrant retrieval, history and search passed.')
} finally {
  if (path) {
    await request(path, 204, {method: 'DELETE'})
    await request(path, 404)
  }
}
