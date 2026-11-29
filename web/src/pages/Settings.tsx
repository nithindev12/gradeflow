import { useEffect, useRef, useState } from 'react'
import { ApiError, useApi } from '../api'
import { PageHeader, useSettings } from '../Layout'
import type { ImportResult, Message, Settings as SettingsData, SettingsInput } from '../types'
import { Button, Card, ConfirmDialog, Field, Icon, useToast } from '../ui'

const MAX_SUBJECTS = 10

function toInput(s: SettingsData): SettingsInput {
  return {
    institutionName: s.institutionName,
    className: s.className,
    academicYear: s.academicYear,
    subjects: s.subjects.map((x) => ({ id: x.id, name: x.name, credits: String(x.credits), maxMarks: String(x.maxMarks) })),
    gradeBands: s.gradeBands.map((b) => ({ label: b.label, minPercentage: String(b.minPercentage), gradePoint: String(b.gradePoint) })),
    failLabel: s.failLabel,
  }
}

type Pending =
  | { kind: 'save'; impact: string[] }
  | { kind: 'defaults' }
  | { kind: 'sample' }
  | { kind: 'deleteAll' }
  | { kind: 'import' }

export function Settings() {
  const settings = useSettings()
  const api = useApi()
  const toast = useToast()
  const [form, setForm] = useState<SettingsInput | null>(null)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [busy, setBusy] = useState(false)
  const [pending, setPending] = useState<Pending | null>(null)
  const [files, setFiles] = useState<{ students: File | null; settings: File | null }>({ students: null, settings: null })
  const studentsInput = useRef<HTMLInputElement>(null)
  const settingsInput = useRef<HTMLInputElement>(null)

  useEffect(() => {
    if (settings.data) setForm(toInput(settings.data))
  }, [settings.data])

  if (!form || !settings.data) return null
  const dirty = JSON.stringify(form) !== JSON.stringify(toInput(settings.data))
  const totalCredits = form.subjects.reduce((sum, s) => sum + (Number.parseInt(s.credits, 10) || 0), 0)

  function update(patch: Partial<SettingsInput>) {
    setForm((f) => (f ? { ...f, ...patch } : f))
  }
  function updateSubject(i: number, patch: Partial<SettingsInput['subjects'][number]>) {
    update({ subjects: form!.subjects.map((s, j) => (j === i ? { ...s, ...patch } : s)) })
  }
  function moveSubject(i: number, by: number) {
    const list = [...form!.subjects]
    const [item] = list.splice(i, 1)
    list.splice(i + by, 0, item)
    update({ subjects: list })
  }
  function updateBand(i: number, patch: Partial<SettingsInput['gradeBands'][number]>) {
    update({ gradeBands: form!.gradeBands.map((b, j) => (j === i ? { ...b, ...patch } : b)) })
  }

  function fail(e: unknown) {
    if (e instanceof ApiError) {
      setErrors(e.fieldErrors)
      toast('error', e.message)
    } else {
      toast('error', String(e))
    }
  }

  async function requestSave() {
    setBusy(true)
    try {
      const { impact } = await api.post<{ impact: string[] }>('/api/settings/impact', form)
      setErrors({})
      if (impact.length) setPending({ kind: 'save', impact })
      else await save()
    } catch (e) {
      fail(e)
    } finally {
      setBusy(false)
    }
  }

  async function save() {
    setBusy(true)
    try {
      await api.put<SettingsData>('/api/settings', form)
      toast('success', 'Settings saved. Every result has been recalculated.')
      setPending(null)
      setErrors({})
      settings.reload()
    } catch (e) {
      setPending(null)
      fail(e)
    } finally {
      setBusy(false)
    }
  }

  async function runPending() {
    if (!pending) return
    if (pending.kind === 'save') return save()
    setBusy(true)
    try {
      let message: string
      if (pending.kind === 'defaults') {
        await api.post<SettingsData>('/api/settings/restore-defaults')
        message = 'Default settings restored.'
      } else if (pending.kind === 'sample') {
        message = (await api.post<Message>('/api/data/sample?replace=true')).message
      } else if (pending.kind === 'deleteAll') {
        message = (await api.del<Message>('/api/data/students')).message
      } else {
        const body = new FormData()
        if (files.students) body.append('students', files.students)
        if (files.settings) body.append('settings', files.settings)
        message = (await api.upload<ImportResult>('/api/data/import', body)).message
        setFiles({ students: null, settings: null })
        if (studentsInput.current) studentsInput.current.value = ''
        if (settingsInput.current) settingsInput.current.value = ''
      }
      toast('success', message)
      setPending(null)
      settings.reload()
    } catch (e) {
      setPending(null)
      fail(e)
    } finally {
      setBusy(false)
    }
  }

  async function download(path: string, name: string) {
    try {
      await api.download(path, name)
    } catch (e) {
      fail(e)
    }
  }

  return (
    <div className="page">
      <PageHeader title="Settings" subtitle="Institution, subjects with credits, grading scale and your data" />

      <Card title="Institution" subtitle="Shown on every marksheet">
        <div className="form-grid form-grid-3">
          <Field label="Institution name" error={errors.institutionName} htmlFor="inst">
            <input id="inst" value={form.institutionName} onChange={(e) => update({ institutionName: e.target.value })} />
          </Field>
          <Field label="Class / semester" error={errors.className} htmlFor="cls">
            <input id="cls" value={form.className} onChange={(e) => update({ className: e.target.value })} />
          </Field>
          <Field label="Academic year" error={errors.academicYear} htmlFor="year" hint="e.g. 2026-2027">
            <input id="year" value={form.academicYear} onChange={(e) => update({ academicYear: e.target.value })} />
          </Field>
        </div>
      </Card>

      <Card title="Subjects" subtitle={`${form.subjects.length} subjects · ${totalCredits} credits. Changing subjects never deletes marks.`}
        actions={<Button icon="plus" disabled={form.subjects.length >= MAX_SUBJECTS}
          onClick={() => update({ subjects: [...form.subjects, { id: null, name: '', credits: '3', maxMarks: '100' }] })}>
          Add subject</Button>}>
        {errors.subjects && <p className="field-error block">{errors.subjects}</p>}
        <div className="table-wrap">
          <table className="table edit-table">
            <thead><tr><th>#</th><th>Subject name</th><th>Credits</th><th>Max marks</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {form.subjects.map((s, i) => (
                <tr key={i}>
                  <td className="muted">{i + 1}</td>
                  <td>
                    <input value={s.name} aria-label={`Subject ${i + 1} name`} placeholder="Subject name"
                      aria-invalid={!!errors[`subjects.${i}.name`]} onChange={(e) => updateSubject(i, { name: e.target.value })} />
                    {errors[`subjects.${i}.name`] && <p className="field-error">{errors[`subjects.${i}.name`]}</p>}
                  </td>
                  <td className="narrow">
                    <input inputMode="numeric" value={s.credits} aria-label={`Subject ${i + 1} credits`}
                      aria-invalid={!!errors[`subjects.${i}.credits`]} onChange={(e) => updateSubject(i, { credits: e.target.value })} />
                    {errors[`subjects.${i}.credits`] && <p className="field-error">{errors[`subjects.${i}.credits`]}</p>}
                  </td>
                  <td className="narrow">
                    <input inputMode="numeric" value={s.maxMarks} aria-label={`Subject ${i + 1} maximum marks`}
                      aria-invalid={!!errors[`subjects.${i}.maxMarks`]} onChange={(e) => updateSubject(i, { maxMarks: e.target.value })} />
                    {errors[`subjects.${i}.maxMarks`] && <p className="field-error">{errors[`subjects.${i}.maxMarks`]}</p>}
                  </td>
                  <td className="row-actions">
                    <button className="icon-btn" disabled={i === 0} onClick={() => moveSubject(i, -1)} aria-label="Move up"><Icon name="arrowUp" size={16} /></button>
                    <button className="icon-btn" disabled={i === form.subjects.length - 1} onClick={() => moveSubject(i, 1)} aria-label="Move down"><Icon name="arrowDown" size={16} /></button>
                    <button className="icon-btn danger" onClick={() => update({ subjects: form.subjects.filter((_, j) => j !== i) })}
                      aria-label={`Remove subject ${i + 1}`}><Icon name="trash" size={16} /></button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>

      <Card title="Grading scale" subtitle="Highest grade first. A mark at or above a grade's minimum percentage earns that grade."
        actions={<Button icon="plus" onClick={() => update({ gradeBands: [...form.gradeBands, { label: '', minPercentage: '', gradePoint: '' }] })}>Add grade</Button>}>
        {errors.grades && <p className="field-error block">{errors.grades}</p>}
        <div className="table-wrap">
          <table className="table edit-table">
            <thead><tr><th>Grade</th><th>Minimum %</th><th>Grade point</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {form.gradeBands.map((b, i) => (
                <tr key={i}>
                  {(['label', 'minPercentage', 'gradePoint'] as const).map((part) => (
                    <td key={part} className="narrow">
                      <input value={b[part]} inputMode={part === 'label' ? 'text' : 'decimal'}
                        aria-label={`Grade ${i + 1} ${part}`} aria-invalid={!!errors[`grades.${i}.${part}`]}
                        onChange={(e) => updateBand(i, { [part]: e.target.value })} />
                      {errors[`grades.${i}.${part}`] && <p className="field-error">{errors[`grades.${i}.${part}`]}</p>}
                    </td>
                  ))}
                  <td className="row-actions">
                    <button className="icon-btn danger" onClick={() => update({ gradeBands: form.gradeBands.filter((_, j) => j !== i) })}
                      aria-label={`Remove grade ${i + 1}`}><Icon name="trash" size={16} /></button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <div className="form-grid form-grid-3">
          <Field label="Fail grade" error={errors.failLabel} htmlFor="fail" hint="Below the lowest minimum; grade point 0">
            <input id="fail" value={form.failLabel} onChange={(e) => update({ failLabel: e.target.value })} />
          </Field>
        </div>
      </Card>

      <div className="save-bar">
        <span className="muted">{dirty ? 'You have unsaved changes.' : 'All changes saved.'}</span>
        <Button onClick={() => { setForm(toInput(settings.data!)); setErrors({}) }} disabled={!dirty || busy}>Discard changes</Button>
        <Button onClick={() => setPending({ kind: 'defaults' })} disabled={busy}>Restore defaults</Button>
        <Button variant="primary" icon="check" onClick={requestSave} busy={busy && !pending} disabled={!dirty}>Save settings</Button>
      </div>

      <Card title="Data" subtitle="Your records are stored in the online database. Only you can see them when signed in.">
        <div className="data-actions">
          <div className="data-action">
            <div className="data-icon"><Icon name="upload" size={20} /></div>
            <div className="data-text">
              <h3>Import from the desktop app</h3>
              <p>
                Choose the files from the desktop app's data folder. On Windows that is <code>%APPDATA%\GradeFlow</code>
                {' '}(paste it into File Explorer's address bar). Current records are backed up, then replaced. Roll numbers are kept.
              </p>
              <div className="file-row">
                <label className="file-pick">
                  <input ref={studentsInput} type="file" accept=".json,application/json"
                    onChange={(e) => setFiles((f) => ({ ...f, students: e.target.files?.[0] ?? null }))} />
                  <span>students.json</span>
                  <em>{files.students?.name ?? 'Not chosen'}</em>
                </label>
                <label className="file-pick">
                  <input ref={settingsInput} type="file" accept=".json,application/json"
                    onChange={(e) => setFiles((f) => ({ ...f, settings: e.target.files?.[0] ?? null }))} />
                  <span>settings.json</span>
                  <em>{files.settings?.name ?? 'Not chosen'}</em>
                </label>
                <Button variant="primary" icon="upload" disabled={!files.students && !files.settings}
                  onClick={() => setPending({ kind: 'import' })}>Import</Button>
              </div>
              {(errors.studentsFile || errors.settingsFile || errors.files) && (
                <p className="field-error">{errors.studentsFile ?? errors.settingsFile ?? errors.files}</p>
              )}
            </div>
          </div>
          <div className="data-action">
            <div className="data-icon"><Icon name="download" size={20} /></div>
            <div className="data-text">
              <h3>Download my data</h3>
              <p>Files in the desktop app's format, to keep as a backup or to open in the desktop app (put them in its data folder).</p>
              <div className="file-row">
                <Button icon="download" onClick={() => download('/api/data/export/students.json', 'students.json')}>students.json</Button>
                <Button icon="download" onClick={() => download('/api/data/export/settings.json', 'settings.json')}>settings.json</Button>
              </div>
            </div>
          </div>
          <div className="data-action">
            <div className="data-icon"><Icon name="sparkles" size={20} /></div>
            <div className="data-text">
              <h3>Sample class</h3>
              <p>Replace all records with a demonstration class. Current records are backed up first.</p>
              <div className="file-row"><Button onClick={() => setPending({ kind: 'sample' })}>Load sample data</Button></div>
            </div>
          </div>
          <div className="data-action">
            <div className="data-icon danger"><Icon name="trash" size={20} /></div>
            <div className="data-text">
              <h3>Delete all students</h3>
              <p>Removes every student record. Settings are kept, an online backup is saved first, and roll numbers keep counting up.</p>
              <div className="file-row"><Button variant="danger" onClick={() => setPending({ kind: 'deleteAll' })}>Delete all students</Button></div>
            </div>
          </div>
        </div>
      </Card>

      {pending && (
        <ConfirmDialog busy={busy} onCancel={() => setPending(null)} onConfirm={runPending}
          danger={pending.kind === 'deleteAll'}
          title={{ save: 'Save settings?', defaults: 'Restore default settings?', sample: 'Load sample data?',
            deleteAll: 'Delete all students?', import: 'Import from the desktop app?' }[pending.kind]}
          confirmLabel={{ save: 'Save settings', defaults: 'Restore defaults', sample: 'Replace with sample data',
            deleteAll: 'Delete all', import: 'Import' }[pending.kind]}>
          {pending.kind === 'save' && (
            <>
              <p>Saving these settings affects existing records:</p>
              <ul className="impact">{pending.impact.map((line) => <li key={line}>{line}</li>)}</ul>
            </>
          )}
          {pending.kind === 'defaults' && (
            <p>Institution, class, subjects and grading scale go back to the defaults (SEM 3 A, 7 subjects, 21 credits). Student records are not changed.</p>
          )}
          {pending.kind === 'sample' && <p>All current student records are replaced by the sample class. A backup of the current records is saved first.</p>}
          {pending.kind === 'deleteAll' && <p>Every student record and all marks will be deleted. A backup is saved first. This cannot be undone from the website.</p>}
          {pending.kind === 'import' && (
            <p>
              {files.students ? 'All current student records are replaced by the students in the file (a backup is saved first). ' : ''}
              {files.settings ? 'Settings are replaced by the imported settings.' : ''}
            </p>
          )}
        </ConfirmDialog>
      )}
    </div>
  )
}
