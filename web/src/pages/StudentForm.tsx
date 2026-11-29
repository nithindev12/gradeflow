import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ApiError, useApi, useData } from '../api'
import { PageHeader, useSettings } from '../Layout'
import type { Result, StudentDetail, StudentInput } from '../types'
import { percent } from '../format'
import { Button, Card, ErrorState, Field, Spinner, StatusBadge, useToast } from '../ui'

const EMPTY: StudentInput = { name: '', dateOfBirth: '', remarks: '', marks: {} }

export function StudentForm() {
  const params = useParams()
  const roll = params.roll ? Number(params.roll) : null
  const editing = roll !== null
  const existing = useData<StudentDetail>(editing ? `/api/students/${roll}` : null)
  const nextRoll = useData<{ nextRollNumber: number }>(editing ? null : '/api/students?q=%23none')
  const { data: settings } = useSettings()
  const api = useApi()
  const toast = useToast()
  const navigate = useNavigate()

  const [form, setForm] = useState<StudentInput>(EMPTY)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [saving, setSaving] = useState<'save' | 'again' | null>(null)
  const [preview, setPreview] = useState<Result | null>(null)
  const nameInput = useRef<HTMLInputElement>(null)

  // Fill the form when editing
  useEffect(() => {
    if (existing.data) {
      const d = existing.data
      setForm({
        name: d.name,
        dateOfBirth: d.dateOfBirth,
        remarks: d.remarks ?? '',
        marks: Object.fromEntries(Object.entries(d.marks).map(([k, v]) => [k, String(v)])),
      })
    } else if (!editing) {
      setForm(EMPTY)
    }
    setErrors({})
  }, [existing.data, editing])

  // Live result while typing (calculated by the server with the same rules as the saved result)
  useEffect(() => {
    const timer = setTimeout(() => {
      api.post<Result>('/api/students/preview', { marks: form.marks }).then(setPreview).catch(() => {})
    }, 300)
    return () => clearTimeout(timer)
  }, [api, form.marks])

  function set<K extends keyof StudentInput>(key: K, value: StudentInput[K]) {
    setForm((f) => ({ ...f, [key]: value }))
    setErrors((e) => {
      const { [key as string]: _removed, ...rest } = e
      return rest
    })
  }

  function setMark(subjectId: string, value: string) {
    setForm((f) => ({ ...f, marks: { ...f.marks, [subjectId]: value } }))
    setErrors((e) => {
      const { [`marks.${subjectId}`]: _removed, ...rest } = e
      return rest
    })
  }

  async function submit(event: FormEvent, again = false) {
    event.preventDefault()
    setSaving(again ? 'again' : 'save')
    try {
      const saved = editing
        ? await api.put<StudentDetail>(`/api/students/${roll}`, form)
        : await api.post<StudentDetail>('/api/students', form)
      toast('success', `${editing ? 'Saved changes to' : 'Added'} ${saved.name} (Roll ${saved.rollNumber}).`)
      if (again) {
        setForm(EMPTY)
        setErrors({})
        nextRoll.reload()
        nameInput.current?.focus()
      } else {
        navigate('/students')
      }
    } catch (e) {
      if (e instanceof ApiError) {
        setErrors(e.fieldErrors)
        toast('error', e.message)
      } else {
        toast('error', String(e))
      }
    } finally {
      setSaving(null)
    }
  }

  if (!settings) return null
  if (editing && existing.error) {
    return <div className="page"><ErrorState error={existing.error} onRetry={existing.reload} /></div>
  }
  if (editing && !existing.data) return <div className="page"><Spinner /></div>

  const today = new Date().toISOString().slice(0, 10)
  const rollLabel = editing ? `Roll ${roll}` : nextRoll.data ? `Roll ${nextRoll.data.nextRollNumber} (assigned on save)` : ''

  return (
    <div className="page">
      <PageHeader title={editing ? 'Edit Student' : 'Add Student'}
        subtitle={editing ? `Update ${existing.data?.name}'s details and marks` : 'Record a new student and their semester marks'} />
      <form className="form-layout" onSubmit={(e) => submit(e)} noValidate>
        <div className="form-main">
          <Card title="Student details" subtitle={rollLabel}>
            <div className="form-grid">
              <Field label="Full name" error={errors.name} htmlFor="name">
                <input id="name" ref={nameInput} value={form.name} autoFocus={!editing} maxLength={80}
                  onChange={(e) => set('name', e.target.value)} aria-invalid={!!errors.name} />
              </Field>
              <Field label="Date of birth" error={errors.dateOfBirth} htmlFor="dob">
                <input id="dob" type="date" value={form.dateOfBirth} min="1900-01-01" max={today}
                  onChange={(e) => set('dateOfBirth', e.target.value)} aria-invalid={!!errors.dateOfBirth} />
              </Field>
              <Field label="Remarks (optional)" error={errors.remarks} htmlFor="remarks">
                <textarea id="remarks" rows={2} value={form.remarks} maxLength={300}
                  onChange={(e) => set('remarks', e.target.value)} />
              </Field>
            </div>
          </Card>
          <Card title="Marks" subtitle="Leave a mark blank if it is not available yet: the record stays Incomplete, never zero.">
            <div className="marks-grid">
              {settings.subjects.map((subject) => {
                const error = errors[`marks.${subject.id}`]
                return (
                  <Field key={subject.id} label={subject.name} error={error} htmlFor={`m-${subject.id}`}
                    hint={`Out of ${subject.maxMarks} · ${subject.credits} credit${subject.credits === 1 ? '' : 's'}`}>
                    <input id={`m-${subject.id}`} inputMode="numeric" value={form.marks[subject.id] ?? ''}
                      placeholder="Not entered" onChange={(e) => setMark(subject.id, e.target.value)}
                      aria-invalid={!!error} />
                  </Field>
                )
              })}
            </div>
          </Card>
          <div className="form-actions">
            <Link to="/students" className="btn btn-ghost">Cancel</Link>
            {!editing && (
              <Button type="button" busy={saving === 'again'} disabled={saving !== null}
                onClick={(e) => submit(e, true)}>Save and add another</Button>
            )}
            <Button type="submit" variant="primary" icon="check" busy={saving === 'save'} disabled={saving !== null}>
              {editing ? 'Save changes' : 'Save student'}
            </Button>
          </div>
        </div>
        <aside className="form-side">
          <Card title="Result preview" subtitle="Updates as you type">
            {!preview ? <Spinner label="Calculating…" /> : (
              <>
                <div className="preview-head">
                  <div>
                    <div className="stat-label">SGPA</div>
                    <div className="preview-sgpa">{preview.sgpa ?? 'Pending'}</div>
                  </div>
                  <StatusBadge status={preview.status} />
                </div>
                <dl className="preview-facts">
                  <div><dt>Total</dt><dd>{preview.totalMarks} / {preview.maxTotalMarks}</dd></div>
                  <div><dt>Percentage</dt><dd>{percent(preview.percentage)}</dd></div>
                  <div><dt>Marks entered</dt><dd>{preview.completedSubjects} of {preview.subjectCount}</dd></div>
                  <div><dt>Credits</dt><dd>{preview.totalCredits}</dd></div>
                </dl>
                <table className="table table-compact">
                  <thead><tr><th>Subject</th><th>Grade</th><th className="num">GP</th></tr></thead>
                  <tbody>
                    {preview.subjects.map((s) => (
                      <tr key={s.subjectId}>
                        <td title={s.subjectName}>{s.shortName}</td>
                        <td>{s.grade ? <span className={`grade ${s.status === 'FAIL' ? 'grade-fail' : ''}`}>{s.grade}</span>
                          : <span className="muted">—</span>}</td>
                        <td className="num">{s.gradePoint ?? '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                {preview.reasons.length > 0 && <p className="muted small">{preview.reasons.join(' ')}</p>}
              </>
            )}
          </Card>
        </aside>
      </form>
    </div>
  )
}
