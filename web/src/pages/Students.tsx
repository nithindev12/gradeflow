import { useMemo, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { ApiError, useApi, useData } from '../api'
import { PageHeader } from '../Layout'
import type { Message, StudentList, StudentSummary } from '../types'
import { displayDate, percent } from '../format'
import { Button, Card, ConfirmDialog, EmptyState, ErrorState, Icon, Spinner, StatusBadge, useToast } from '../ui'

type SortKey = 'rollNumber' | 'name' | 'totalMarks' | 'percentage' | 'sgpa' | 'status'

/** Same rule as the desktop app: a number matches a roll number exactly (a leading # is allowed); text matches names. */
function matches(student: StudentSummary, query: string): boolean {
  const q = query.trim().toLowerCase()
  if (!q) return true
  const digits = q.startsWith('#') ? q.slice(1).trim() : q
  if (/^\d+$/.test(digits) && digits === String(student.rollNumber)) return true
  return student.name.toLowerCase().includes(q)
}

const STATUS_ORDER = { PASS: 0, FAIL: 1, INCOMPLETE: 2 }

function compare(a: StudentSummary, b: StudentSummary, key: SortKey): number {
  switch (key) {
    case 'name': return a.name.localeCompare(b.name)
    case 'totalMarks': return a.totalMarks - b.totalMarks
    case 'percentage': return (a.percentage ?? -1) - (b.percentage ?? -1)
    case 'sgpa': return (a.sgpaValue ?? -1) - (b.sgpaValue ?? -1)
    case 'status': return STATUS_ORDER[a.status] - STATUS_ORDER[b.status]
    default: return a.rollNumber - b.rollNumber
  }
}

export function Students() {
  const { data, error, reload } = useData<StudentList>('/api/students')
  const api = useApi()
  const toast = useToast()
  const navigate = useNavigate()
  const [query, setQuery] = useState('')
  const [sort, setSort] = useState<{ key: SortKey; asc: boolean }>({ key: 'rollNumber', asc: true })
  const [toDelete, setToDelete] = useState<StudentSummary | null>(null)
  const [deleting, setDeleting] = useState(false)
  const [exporting, setExporting] = useState(false)

  const rows = useMemo(() => {
    if (!data) return []
    const filtered = data.students.filter((s) => matches(s, query))
    return filtered.sort((a, b) => {
      // Pending SGPA / percentage always sort last, whatever the direction
      if (sort.key === 'sgpa' && (a.sgpaValue === null) !== (b.sgpaValue === null)) return a.sgpaValue === null ? 1 : -1
      if (sort.key === 'percentage' && (a.percentage === null) !== (b.percentage === null)) return a.percentage === null ? 1 : -1
      const result = compare(a, b, sort.key) || a.rollNumber - b.rollNumber
      return sort.asc ? result : -result
    })
  }, [data, query, sort])

  function sortBy(key: SortKey) {
    setSort((s) => (s.key === key ? { key, asc: !s.asc } : { key, asc: key === 'rollNumber' || key === 'name' }))
  }

  async function confirmDelete() {
    if (!toDelete) return
    setDeleting(true)
    try {
      const result = await api.del<Message>(`/api/students/${toDelete.rollNumber}`)
      toast('success', result.message)
      setToDelete(null)
      reload()
    } catch (e) {
      toast('error', e instanceof ApiError ? e.message : String(e))
    } finally {
      setDeleting(false)
    }
  }

  async function exportCsv() {
    setExporting(true)
    try {
      await api.download('/api/export/results.csv', 'results.csv')
    } catch (e) {
      toast('error', e instanceof ApiError ? e.message : String(e))
    } finally {
      setExporting(false)
    }
  }

  const header = (key: SortKey, label: string, numeric = false) => (
    <th className={numeric ? 'num' : ''} aria-sort={sort.key === key ? (sort.asc ? 'ascending' : 'descending') : 'none'}>
      <button className="sort-btn" onClick={() => sortBy(key)}>
        {label}
        {sort.key === key && <Icon name={sort.asc ? 'arrowUp' : 'arrowDown'} size={13} />}
      </button>
    </th>
  )

  return (
    <div className="page">
      <PageHeader title="Students" subtitle="Search, edit and remove student records"
        actions={<>
          <Button icon="download" onClick={exportCsv} busy={exporting} disabled={!data?.total}>Export CSV</Button>
          <Button variant="primary" icon="addStudent" onClick={() => navigate('/students/new')}>Add student</Button>
        </>} />
      {error && !data ? <ErrorState error={error} onRetry={reload} /> : !data ? <Spinner /> : (
        <Card>
          <div className="toolbar">
            <div className="search">
              <Icon name="search" size={17} />
              <input type="search" placeholder="Search by name or roll number" value={query}
                onChange={(e) => setQuery(e.target.value)} aria-label="Search students" />
            </div>
            <span className="muted">
              {query ? `${rows.length} of ${data.total} students` : `${data.total} students · next roll number ${data.nextRollNumber}`}
            </span>
          </div>
          {data.total === 0 ? (
            <EmptyState icon="students">
              No students yet. <Link to="/students/new">Add the first student</Link>, or load the sample class from the Dashboard.
            </EmptyState>
          ) : rows.length === 0 ? (
            <EmptyState icon="search">No student matches “{query}”.</EmptyState>
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    {header('rollNumber', 'Roll', true)}
                    {header('name', 'Name')}
                    <th>Date of birth</th>
                    {header('totalMarks', 'Total', true)}
                    {header('percentage', 'Percentage', true)}
                    {header('sgpa', 'SGPA', true)}
                    {header('status', 'Result')}
                    <th>Marks entered</th>
                    <th><span className="sr-only">Actions</span></th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((s) => (
                    <tr key={s.rollNumber}>
                      <td className="num">{s.rollNumber}</td>
                      <td><Link to={`/marksheets/${s.rollNumber}`} className="strong-link">{s.name}</Link></td>
                      <td>{displayDate(s.dateOfBirth)}</td>
                      <td className="num">{s.totalMarks} / {s.maxTotalMarks}</td>
                      <td className="num">{percent(s.percentage)}</td>
                      <td className="num strong">{s.sgpa ?? <span className="muted">Pending</span>}</td>
                      <td><StatusBadge status={s.status} /></td>
                      <td>{s.completedSubjects} of {s.subjectCount}</td>
                      <td className="row-actions">
                        <Link className="icon-btn" to={`/marksheets/${s.rollNumber}`} title="Marksheet" aria-label={`Marksheet of ${s.name}`}>
                          <Icon name="marksheet" size={17} />
                        </Link>
                        <Link className="icon-btn" to={`/students/${s.rollNumber}/edit`} title="Edit" aria-label={`Edit ${s.name}`}>
                          <Icon name="edit" size={17} />
                        </Link>
                        <button className="icon-btn danger" onClick={() => setToDelete(s)} title="Delete" aria-label={`Delete ${s.name}`}>
                          <Icon name="trash" size={17} />
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Card>
      )}
      {toDelete && (
        <ConfirmDialog title="Delete student?" confirmLabel="Delete" danger busy={deleting}
          onConfirm={confirmDelete} onCancel={() => setToDelete(null)}>
          <p>
            Delete <strong>{toDelete.name}</strong> (Roll {toDelete.rollNumber}) and all of their marks?
            This cannot be undone, and roll number {toDelete.rollNumber} will not be given to anyone else.
          </p>
        </ConfirmDialog>
      )}
    </div>
  )
}
