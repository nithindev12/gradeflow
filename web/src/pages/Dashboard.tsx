import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { useApi, useData, ApiError } from '../api'
import { ColumnChart } from '../charts'
import { PageHeader, useSettings } from '../Layout'
import type { Dashboard as DashboardData, Message } from '../types'
import { number, percent, plural, relativeTime } from '../format'
import { Button, Card, EmptyState, ErrorState, Icon, Spinner, StatTile, useToast } from '../ui'

export function Dashboard() {
  const { data, error, loading, reload } = useData<DashboardData>('/api/dashboard')
  const api = useApi()
  const toast = useToast()
  const navigate = useNavigate()
  const { data: settings } = useSettings()
  const [loadingSample, setLoadingSample] = useState(false)

  async function loadSample() {
    setLoadingSample(true)
    try {
      const result = await api.post<Message>('/api/data/sample')
      toast('success', result.message)
      reload()
    } catch (e) {
      toast('error', e instanceof ApiError ? e.message : String(e))
    } finally {
      setLoadingSample(false)
    }
  }

  return (
    <div className="page">
      <PageHeader title="Dashboard" subtitle="Live overview of the class, calculated from the saved records" />
      {error && !data ? <ErrorState error={error} onRetry={reload} /> : !data ? <Spinner /> : (
        <>
          {data.totalStudents === 0 ? (
            <section className="hero">
              <div>
                <h2>Welcome to GradeFlow</h2>
                <p>
                  No student records yet. Add your first student, load a demonstration class of {data.sampleSize}{' '}
                  students to explore, or import the records from the desktop app in Settings.
                </p>
              </div>
              <div className="hero-actions">
                <Button variant="primary" icon="addStudent" onClick={() => navigate('/students/new')}>Add student</Button>
                <Button icon="sparkles" busy={loadingSample} onClick={loadSample}>Load sample class</Button>
              </div>
            </section>
          ) : null}

          <div className="stats">
            <StatTile label="Total students" value={data.totalStudents} icon="students" tone="blue"
              caption={`Next roll number: ${data.nextRollNumber}`} />
            <StatTile label="Class average %" value={percent(data.classAveragePercentage)} icon="percent" tone="teal"
              caption={data.completeCount ? `Mean of ${plural(data.completeCount, 'complete record')}` : 'No complete records yet'} />
            <StatTile label="Class average SGPA" value={data.classAverageSgpa ?? '—'} icon="trendingUp" tone="violet"
              caption={data.completeCount ? `Mean of ${plural(data.completeCount, 'complete record')}` : 'No complete records yet'} />
            <StatTile label="Highest SGPA" value={data.highestSgpa?.sgpa ?? '—'} icon="award" tone="amber"
              caption={data.highestSgpa ? data.highestSgpa.names.join(', ') : 'No complete records yet'} />
            <StatTile label="Lowest SGPA" value={data.lowestSgpa?.sgpa ?? '—'} icon="analytics" tone="cyan"
              caption={data.lowestSgpa ? data.lowestSgpa.names.join(', ') : 'No complete records yet'} />
            <StatTile label="Total credits" value={data.totalCredits} icon="credits" tone="indigo"
              caption={`${plural(data.subjectCount, 'subject')} this semester`} />
            <StatTile label="Complete records" value={data.completeCount} icon="checkCircle" tone="green"
              caption={data.totalStudents === 0 ? 'No students yet'
                : `${data.passedCount} passed · ${data.failedCount} failed (${data.passPercentage.toFixed(0)}% pass)`} />
            <StatTile label="Incomplete records" value={data.incompleteCount} icon="clock" tone="orange"
              caption={data.totalStudents === 0 ? 'No students yet'
                : data.incompleteCount === 0 ? 'Every record has all marks' : 'SGPA is Pending until all marks are in'} />
          </div>

          <div className="grid-2">
            <Card title="Grade distribution" subtitle="Letter grades across all entered subject marks">
              <ColumnChart valueName="Subject grades" emptyMessage="Add students to see the grade distribution."
                data={data.gradeDistribution.map((g) => ({ label: g.label, value: g.count }))} />
            </Card>
            <Card title="Subject-wise average"
              subtitle={data.uniformMaxMarks
                ? `Average marks out of ${settings?.subjects[0]?.maxMarks ?? 100}`
                : "Average as a percentage of each subject's maximum"}>
              <ColumnChart
                valueName={data.uniformMaxMarks ? 'Average marks' : 'Average %'}
                emptyMessage="Add students to see subject averages."
                fixedMax={data.uniformMaxMarks ? settings?.subjects[0]?.maxMarks : 100}
                format={(v) => number(v)}
                data={data.subjectAverages.filter((s) => s.averageMarks !== null).map((s) => ({
                  label: s.shortName,
                  fullLabel: s.name,
                  value: (data.uniformMaxMarks ? s.averageMarks : s.averagePercentage) ?? 0,
                  note: `${plural(s.studentsWithMarks, 'student')} with marks`,
                }))} />
            </Card>
          </div>

          <div className="grid-2">
            <Card title="SGPA leaderboard" subtitle="Top complete records. Equal SGPAs share a rank; incomplete records are not ranked."
              actions={<Link className="link-btn" to="/analytics"><Icon name="analytics" size={15} />Analytics</Link>}>
              {data.leaderboard.length === 0 ? (
                <EmptyState icon="award">Complete records appear here once all marks are entered.</EmptyState>
              ) : (
                <ol className="ranking">
                  {data.leaderboard.map((r) => (
                    <li key={r.rollNumber}>
                      <span className={`rank rank-${Math.min(r.rank, 4)}`}>{r.rank}</span>
                      <Link to={`/marksheets/${r.rollNumber}`} className="ranking-name">
                        {r.name}<span className="muted"> · Roll {r.rollNumber}</span>
                      </Link>
                      <span className="ranking-value">{r.sgpa}</span>
                    </li>
                  ))}
                </ol>
              )}
            </Card>
            <Card title="Recent activity" subtitle="The latest changes and exports">
              {data.activity.length === 0 ? (
                <EmptyState icon="clock">Changes you make will be listed here.</EmptyState>
              ) : (
                <ul className="activity">
                  {data.activity.map((a, i) => (
                    <li key={i}>
                      <span className={`activity-dot type-${a.type.toLowerCase()}`} aria-hidden="true" />
                      <span className="activity-text">{a.message}</span>
                      <time className="muted" dateTime={a.timestamp} title={new Date(a.timestamp).toLocaleString()}>
                        {relativeTime(a.timestamp)}
                      </time>
                    </li>
                  ))}
                </ul>
              )}
            </Card>
          </div>
          {loading && <div className="refreshing" aria-hidden="true" />}
        </>
      )}
    </div>
  )
}
