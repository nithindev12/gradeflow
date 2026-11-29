import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ApiError, useApi, useData } from '../api'
import { PageHeader } from '../Layout'
import type { Marksheet, StudentList } from '../types'
import { displayDate } from '../format'
import { Button, Card, EmptyState, ErrorState, Icon, Spinner, StatusBadge, useToast } from '../ui'

export function Marksheets() {
  const params = useParams()
  const navigate = useNavigate()
  const list = useData<StudentList>('/api/students')
  const [query, setQuery] = useState('')
  const selected = params.roll ? Number(params.roll) : list.data?.students[0]?.rollNumber ?? null
  const marksheet = useData<Marksheet>(selected !== null ? `/api/marksheets/${selected}` : null)
  const api = useApi()
  const toast = useToast()
  const [busy, setBusy] = useState<'one' | 'all' | null>(null)

  const students = useMemo(() => {
    const q = query.trim().toLowerCase()
    return (list.data?.students ?? []).filter((s) => !q || s.name.toLowerCase().includes(q) || String(s.rollNumber) === q)
  }, [list.data, query])

  useEffect(() => {
    if (!params.roll && selected !== null) navigate(`/marksheets/${selected}`, { replace: true })
  }, [params.roll, selected, navigate])

  async function download(kind: 'one' | 'all') {
    setBusy(kind)
    try {
      if (kind === 'one' && selected !== null) {
        await api.download(`/api/marksheets/${selected}/pdf`, `marksheet-roll-${selected}.pdf`)
      } else {
        await api.download('/api/marksheets/pdf', 'marksheets.pdf')
      }
    } catch (e) {
      toast('error', e instanceof ApiError ? e.message : String(e))
    } finally {
      setBusy(null)
    }
  }

  return (
    <div className="page">
      <PageHeader title="Marksheets" subtitle="Preview, print and download semester grade reports"
        actions={<Button icon="download" busy={busy === 'all'} disabled={!list.data?.total}
          onClick={() => download('all')}>All marksheets (PDF)</Button>} />
      {list.error && !list.data ? <ErrorState error={list.error} onRetry={list.reload} /> : !list.data ? <Spinner /> :
        list.data.total === 0 ? (
          <Card><EmptyState icon="marksheet">No students yet. <Link to="/students/new">Add a student</Link> to create a marksheet.</EmptyState></Card>
        ) : (
          <div className="marksheet-layout">
            <Card className="student-picker">
              <div className="search">
                <Icon name="search" size={16} />
                <input type="search" placeholder="Find a student" value={query} onChange={(e) => setQuery(e.target.value)}
                  aria-label="Find a student" />
              </div>
              <ul className="picker-list">
                {students.map((s) => (
                  <li key={s.rollNumber}>
                    <Link to={`/marksheets/${s.rollNumber}`} className={s.rollNumber === selected ? 'active' : ''}>
                      <span className="picker-roll">{s.rollNumber}</span>
                      <span className="picker-name">{s.name}</span>
                      <span className="picker-sgpa">{s.sgpa ?? '—'}</span>
                    </Link>
                  </li>
                ))}
                {students.length === 0 && <li className="muted small picker-empty">No match</li>}
              </ul>
            </Card>
            <div className="marksheet-pane">
              {marksheet.error ? <ErrorState error={marksheet.error} onRetry={marksheet.reload} /> :
                !marksheet.data ? <Spinner /> : (
                  <>
                    <div className="marksheet-actions">
                      <Link className="btn btn-ghost" to={`/students/${marksheet.data.rollNumber}/edit`}>
                        <Icon name="edit" size={16} /><span>Edit marks</span>
                      </Link>
                      <Button icon="print" onClick={() => window.print()}>Print</Button>
                      <Button variant="primary" icon="download" busy={busy === 'one'} onClick={() => download('one')}>
                        Download PDF
                      </Button>
                    </div>
                    <MarksheetPaper sheet={marksheet.data} />
                  </>
                )}
            </div>
          </div>
        )}
    </div>
  )
}

export function MarksheetPaper({ sheet }: { sheet: Marksheet }) {
  const r = sheet.result
  return (
    <article className="paper" aria-label={`Marksheet of ${sheet.name}`}>
      <header className="paper-head">
        <div className="paper-mark"><Icon name="cap" size={26} /></div>
        <div>
          <h2>{sheet.institutionName}</h2>
          <p>Semester Grade Report · {sheet.className} · Academic year {sheet.academicYear}</p>
        </div>
      </header>
      <dl className="paper-student">
        <div><dt>Student name</dt><dd>{sheet.name}</dd></div>
        <div><dt>Roll number</dt><dd>{sheet.rollNumber}</dd></div>
        <div><dt>Date of birth</dt><dd>{displayDate(sheet.dateOfBirth)}</dd></div>
        <div><dt>Issued on</dt><dd>{displayDate(sheet.issueDate)}</dd></div>
      </dl>
      <table className="paper-table">
        <thead>
          <tr>
            <th>#</th><th>Subject</th><th className="num">Credits</th><th className="num">Max</th>
            <th className="num">Marks</th><th>Grade</th><th className="num">Grade point</th><th className="num">Credit points</th>
          </tr>
        </thead>
        <tbody>
          {r.subjects.map((s, i) => (
            <tr key={s.subjectId}>
              <td>{i + 1}</td>
              <td>{s.subjectName}</td>
              <td className="num">{s.credits}</td>
              <td className="num">{s.maxMarks}</td>
              <td className="num">{s.marks ?? '—'}</td>
              <td>{s.grade ? <span className={`grade ${s.status === 'FAIL' ? 'grade-fail' : ''}`}>{s.grade}</span> : 'Pending'}</td>
              <td className="num">{s.gradePoint ?? '—'}</td>
              <td className="num">{s.weighted ?? '—'}</td>
            </tr>
          ))}
        </tbody>
        <tfoot>
          <tr>
            <td colSpan={2}>Total</td>
            <td className="num">{r.totalCredits}</td>
            <td className="num">{r.maxTotalMarks}</td>
            <td className="num">{r.totalMarks}</td>
            <td></td><td></td>
            <td className="num">{r.weightedGradePoints}</td>
          </tr>
        </tfoot>
      </table>
      <div className="paper-summary">
        <div><span>SGPA</span><strong>{r.sgpa ?? 'Pending'}</strong></div>
        <div><span>Percentage</span><strong>{r.percentageDisplay}</strong></div>
        <div><span>Result</span><StatusBadge status={r.status} label={r.statusLabel} /></div>
      </div>
      <p className="paper-outcome">{r.outcome}</p>
      {sheet.remarks && <p className="paper-remarks"><strong>Remarks:</strong> {sheet.remarks}</p>}
      <footer className="paper-foot">
        <div className="paper-scale">
          <strong>Grading scale</strong>
          <span>{sheet.scale.join(' · ')}</span>
          <span>SGPA = Σ(credits × grade point) ÷ Σ credits</span>
        </div>
        <div className="paper-sign">Class teacher</div>
      </footer>
    </article>
  )
}
