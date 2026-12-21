import { StrictMode, useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { createRoot } from 'react-dom/client'
import './style.css'

const statuses = ['OPEN', 'INVESTIGATING', 'RESOLVED', 'CLOSED'] as const
const severities = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'] as const
type Status = typeof statuses[number]
type Incident = { id: string; title: string; description: string | null; status: Status; severity: string; serviceName: string; updatedAt: string }
type Page = { content: Incident[]; page: number; totalPages: number; totalElements: number }
type Change = { previousStatus: Status | null; newStatus: Status; changedAt: string }
type Findings = { mode: string; uncertainty: string; evidence: { signal: string; occurrences: number }[]; hypotheses: string[]; actions: string[]; similar: { id: string; similarity: number }[] }
type Investigation = { id: string; state: string; createdAt: string; findings: Findings | null }

async function api<T>(token: string, path: string, method = 'GET', body?: object, signal?: AbortSignal): Promise<T> {
  const response = await fetch('/api/incidents' + path, {
    method, signal, headers: { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (!response.ok) {
    const problem = await response.json().catch(() => ({}))
    const detail = Object.values(problem.fieldErrors ?? {}).join('. ')
    throw new Error(detail || problem.message || ({401: 'Enter a valid access token.', 403: 'This action requires an admin token.', 503: 'The investigation service is unavailable.'}[response.status as 401 | 403 | 503]) || 'Request failed (' + response.status + ')')
  }
  return response.json()
}

function App() {
  const [token, setToken] = useState('')
  const [query, setQuery] = useState({ title: '', status: '', severity: '', sort: 'createdAt,desc' })
  const [page, setPage] = useState(0)
  const [records, setRecords] = useState<Page>()
  const [totals, setTotals] = useState<number[]>()
  const [selected, setSelected] = useState<Incident>()
  const [changes, setChanges] = useState<Change[]>([])
  const [investigations, setInvestigations] = useState<Investigation[]>([])
  const [create, setCreate] = useState(false)
  const [revision, setRevision] = useState(0)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const id = selected?.id

  useEffect(() => {
    if (!token) return
    const controller = new AbortController()
    const [sortBy, sortDir] = query.sort.split(',')
    const params = new URLSearchParams({ page: String(page), size: '10', sortBy, sortDir })
    for (const key of ['title', 'status', 'severity'] as const) {
      if (query[key]) params.set(key, query[key])
    }
    api<Page>(token, '?' + params, 'GET', undefined, controller.signal)
      .then(setRecords)
      .catch(e => { if (!controller.signal.aborted) { setRecords(undefined); setError(e.message) } })
    return () => controller.abort()
  }, [token, query, page, revision])

  useEffect(() => {
    if (!token) return
    const controller = new AbortController()
    Promise.all(['', '&status=OPEN', '&severity=CRITICAL', '&status=RESOLVED'].map(filter =>
      api<Page>(token, '?size=1' + filter, 'GET', undefined, controller.signal)
    )).then(pages => setTotals(pages.map(item => item.totalElements)))
      .catch(() => { if (!controller.signal.aborted) setTotals(undefined) })
    return () => controller.abort()
  }, [token, revision])

  useEffect(() => {
    if (!token || !id) return
    const controller = new AbortController()
    Promise.all([
      api<Change[]>(token, '/' + id + '/history', 'GET', undefined, controller.signal),
      api<Investigation[]>(token, '/' + id + '/investigations', 'GET', undefined, controller.signal),
    ]).then(([history, results]) => { setChanges(history); setInvestigations(results) })
      .catch(e => { if (!controller.signal.aborted) setError(e.message) })
    return () => controller.abort()
  }, [token, id, revision])

  async function act(task: () => Promise<void>) {
    setError('')
    setBusy(true)
    try { await task(); setRevision(n => n + 1) }
    catch (e) { setError(e instanceof Error ? e.message : String(e)); setRevision(n => n + 1) }
    finally { setBusy(false) }
  }
  function update(key: keyof typeof query, value: string) {
    setQuery(q => ({ ...q, [key]: value }))
    setPage(0)
  }
  function newIncident(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const fields = Object.fromEntries(new FormData(event.currentTarget))
    void act(async () => {
      setSelected(await api<Incident>(token, '', 'POST', fields))
      setChanges([])
      setInvestigations([])
      setPage(0)
      setCreate(false)
    })
  }

  if (!token) return <main className="sign-in"><div className="identity"><i /> SENTINELOPS</div><h1>Incident workspace</h1>
    <form onSubmit={e => { e.preventDefault(); setError(''); setToken(String(new FormData(e.currentTarget).get('token')).trim()) }}>
      <label>Access token<input name="token" type="password" required autoComplete="off" placeholder="Enter your local admin or viewer token" /></label>
      <button className="primary">Open workspace</button>
    </form>
  </main>

  const next = selected && statuses[statuses.indexOf(selected.status) + 1]
  return <>
    <header className="top"><div className="identity"><i /> SENTINELOPS</div><button disabled={busy} onClick={() => {
      setToken(''); setSelected(undefined); setRecords(undefined); setTotals(undefined); setChanges([]); setInvestigations([]); setCreate(false); setError('')
    }}>Sign out</button></header>
    <main>
      <div className="heading"><div><h1>Incident workspace</h1><p>{records ? records.totalElements + ' matching incidents' : 'Live incident register'}</p></div>
        <button className="primary" disabled={busy} onClick={() => { setCreate(!create); setError('') }}>{create ? 'Cancel' : 'New incident'}</button></div>
      {error && <div role="alert" className="error">{error}</div>}
      {totals && <dl className="summary" aria-label="Incident totals">{['Total', 'Open', 'Critical', 'Resolved'].map((label, i) =>
        <div key={label}><dt>{label}</dt><dd>{totals[i]}</dd></div>
      )}</dl>}
      {create && <form className="panel create" onSubmit={newIncident}>
        <h2>Report an incident</h2>
        <div className="form-grid"><label>Title<input name="title" required maxLength={200} /></label>
          <label>Service<input name="serviceName" required maxLength={255} /></label>
          <label>Severity<select name="severity">{severities.map(value => <option key={value}>{value}</option>)}</select></label>
        </div>
        <label>Description<textarea name="description" maxLength={5000} rows={3} /></label><button className="primary" disabled={busy}>Create incident</button>
      </form>}
      <div className="workspace">
        <section className="panel">
          <div className="filters">
            <input aria-label="Search titles" placeholder="Search incident titles" value={query.title} onChange={e => update('title', e.target.value)} />
            <select aria-label="Filter by status" value={query.status} onChange={e => update('status', e.target.value)}><option value="">All statuses</option>{statuses.map(s => <option key={s}>{s}</option>)}</select>
            <select aria-label="Filter by severity" value={query.severity} onChange={e => update('severity', e.target.value)}><option value="">All severities</option>{severities.map(s => <option key={s}>{s}</option>)}</select>
            <select aria-label="Sort incidents" value={query.sort} onChange={e => update('sort', e.target.value)}><option value="createdAt,desc">Newest first</option><option value="createdAt,asc">Oldest first</option><option value="updatedAt,desc">Last updated</option><option value="title,asc">Title A–Z</option></select>
          </div>
          <div className="table-wrap"><table><thead><tr><th>Incident</th><th>Severity</th><th>Status</th></tr></thead>
            <tbody>{records?.content.map(row => <tr key={row.id} className={id === row.id ? 'active' : ''}>
              <td><button className="incident-link" disabled={busy} onClick={() => {
                setError(''); setSelected(row); setChanges([]); setInvestigations([]); setRevision(n => n + 1)
              }}>{row.title}</button><small>{row.serviceName}</small></td>
              <td><span className={'severity ' + row.severity.toLowerCase()}>{row.severity}</span></td><td>{row.status}</td>
            </tr>)}</tbody></table></div>
          {records?.content.length === 0 && <p className="empty">No incidents match these filters.</p>}
          <div className="pages"><button disabled={page === 0} onClick={() => setPage(n => n - 1)}>Previous</button>
            <span>Page {page + 1}{records && records.totalPages > 0 ? ' of ' + records.totalPages : ''}</span>
            <button disabled={!records || page + 1 >= records.totalPages} onClick={() => setPage(n => n + 1)}>Next</button></div>
        </section>
        {selected && <aside className="panel detail">
          <div className="detail-top"><span className={'severity ' + selected.severity.toLowerCase()}>{selected.severity}</span><button aria-label="Close incident details" disabled={busy} onClick={() => setSelected(undefined)}>Close</button></div>
          <p className="service">{selected.serviceName} · {selected.status}</p><h2>{selected.title}</h2>
          {selected.description && <p>{selected.description}</p>}
          {next && <button className="primary" disabled={busy} onClick={() => void act(async () => {
            setSelected(await api<Incident>(token, '/' + selected.id + '/status', 'PATCH', { status: next }))
          })}>Move to {next.toLowerCase()}</button>}
          <h3>Status history</h3>
          {changes.length ? <ol className="timeline">{changes.map((change, index) => <li key={index}><strong>{change.previousStatus ? change.previousStatus + ' → ' : ''}{change.newStatus}</strong><small>{new Date(change.changedAt).toLocaleString()}</small></li>)}</ol>
            : <p>No recorded changes.</p>}
          <h3>Investigations</h3>
          <form onSubmit={event => { event.preventDefault(); const logs = new FormData(event.currentTarget).get('logs'); void act(async () => {
            await api<Investigation>(token, '/' + selected.id + '/investigations', 'POST', { logs })
          }) }}>
            <label>Log excerpt<textarea name="logs" maxLength={16000} rows={3} placeholder="Paste a short excerpt for local analysis" /></label>
            <button className="primary" disabled={busy}>{busy ? 'Working…' : 'Run investigation'}</button>
          </form>
          {investigations.map(item => <details key={item.id}>
            <summary>{item.state} · {new Date(item.createdAt).toLocaleString()}</summary>
            {item.findings && <>
              <p>{item.findings.uncertainty}</p>
              <h4>Evidence</h4><ul>{item.findings.evidence.map(e => <li key={e.signal}>{e.signal.replaceAll('_', ' ')} ({e.occurrences})</li>)}</ul>
              <h4>Possible causes</h4><ul>{item.findings.hypotheses.map(h => <li key={h}>{h}</li>)}</ul>
              <h4>Suggested checks</h4><ul>{item.findings.actions.map(a => <li key={a}>{a}</li>)}</ul>
              {item.findings.similar.length > 0 && <><h4>Similar incident IDs</h4><ul>{item.findings.similar.map(m => <li key={m.id}>{m.id}</li>)}</ul></>}
            </>}
          </details>)}
        </aside>}
      </div>
    </main>
  </>
}

createRoot(document.getElementById('root')!).render(<StrictMode><App /></StrictMode>)
