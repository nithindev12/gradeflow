import { Link } from 'react-router'
import { useData } from '../api'
import { ColumnChart, SegmentedBar } from '../charts'
import { PageHeader } from '../Layout'
import type { Analytics as AnalyticsData } from '../types'
import { number, percent, plural } from '../format'
import { Card, EmptyState, ErrorState, Spinner, StatTile } from '../ui'

export function Analytics() {
  const { data, error, reload } = useData<AnalyticsData>('/api/analytics')

  return (
    <div className="page">
      <PageHeader title="Analytics" subtitle="Class performance across results, SGPA bands, grades and subjects" />
      {error && !data ? <ErrorState error={error} onRetry={reload} /> : !data ? <Spinner /> : (
        <>
          <div className="stats stats-4">
            <StatTile label="Pass rate" value={data.completeCount ? `${data.passPercentage.toFixed(1)}%` : '—'} icon="checkCircle"
              tone="green" caption={data.completeCount ? `${data.passedCount} of ${plural(data.completeCount, 'complete record')}` : 'No complete records yet'} />
            <StatTile label="Class average SGPA" value={data.classAverageSgpa ?? '—'} icon="trendingUp" tone="violet"
              caption="Complete records only" />
            <StatTile label="Class average %" value={percent(data.classAveragePercentage)} icon="percent" tone="teal"
              caption="Complete records only" />
            <StatTile label="Awaiting marks" value={data.pending.length} icon="clock" tone="orange"
              caption={data.pending.length ? 'Not ranked until complete' : 'Every record is complete'} />
          </div>

          <div className="grid-2">
            <Card title="Overall results" subtitle={`${plural(data.totalStudents, 'student')}: complete records pass or fail; others are incomplete`}>
              <SegmentedBar emptyMessage="Add students to see results."
                segments={data.resultDistribution.map((c) => ({
                  label: c.label, count: c.count,
                  tone: c.label === 'Pass' ? 'good' : c.label === 'Fail' ? 'critical' : 'warning',
                }))} />
            </Card>
            <Card title="SGPA distribution" subtitle="Complete records per SGPA band">
              <ColumnChart valueName="Students" emptyMessage="Complete records appear here once all marks are entered."
                data={data.sgpaDistribution.map((b) => ({ label: b.label, value: b.count }))} height={180} />
            </Card>
          </div>

          <div className="grid-2">
            <Card title="Grade distribution" subtitle="Letter grades across all entered subject marks">
              <ColumnChart valueName="Subject grades" emptyMessage="Add marks to see the grade distribution."
                data={data.gradeDistribution.map((g) => ({ label: g.label, value: g.count }))} height={180} />
            </Card>
            <Card title="Subject averages" subtitle="Average as a percentage of each subject's maximum">
              <ColumnChart valueName="Average %" emptyMessage="Add marks to see subject averages." fixedMax={100}
                format={(v) => number(v)} height={180}
                data={data.subjects.filter((s) => s.averagePercentage !== null).map((s) => ({
                  label: s.shortName, fullLabel: s.name, value: s.averagePercentage ?? 0,
                  note: `${plural(s.studentsWithMarks, 'student')} with marks`,
                }))} />
            </Card>
          </div>

          <Card title="Subject statistics" subtitle="Over the students who have marks for each subject">
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Subject</th><th className="num">Credits</th><th className="num">Average</th>
                    <th className="num">Highest</th><th className="num">Lowest</th><th>Top scorer</th>
                    <th className="num">Passed</th><th className="num">Failed</th><th className="num">Pending</th>
                  </tr>
                </thead>
                <tbody>
                  {data.subjects.map((s) => (
                    <tr key={s.subjectId}>
                      <td>{s.name}</td>
                      <td className="num">{s.credits}</td>
                      <td className="num">{s.averageMarks === null ? '—' : `${number(s.averageMarks)} / ${s.maxMarks}`}</td>
                      <td className="num">{s.highestMarks ?? '—'}</td>
                      <td className="num">{s.lowestMarks ?? '—'}</td>
                      <td>{s.topScorers.length ? s.topScorers.join(', ') : '—'}</td>
                      <td className="num">{s.passedCount}</td>
                      <td className="num">{s.failedCount}</td>
                      <td className="num">{s.pendingCount}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>

          <div className="grid-2">
            <Card title="SGPA leaderboard" subtitle="Equal SGPAs share a rank (1, 1, 3). Incomplete records are not ranked.">
              {data.leaderboard.length === 0 ? <EmptyState icon="award">No complete records yet.</EmptyState> : (
                <div className="table-wrap scroll-y">
                  <table className="table table-compact">
                    <thead><tr><th className="num">Rank</th><th>Name</th><th className="num">Roll</th><th className="num">SGPA</th><th className="num">%</th></tr></thead>
                    <tbody>
                      {data.leaderboard.map((r) => (
                        <tr key={r.rollNumber}>
                          <td className="num">{r.rank}</td>
                          <td><Link to={`/marksheets/${r.rollNumber}`}>{r.name}</Link></td>
                          <td className="num">{r.rollNumber}</td>
                          <td className="num strong">{r.sgpa}</td>
                          <td className="num">{percent(r.percentage)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </Card>
            <Card title="Awaiting marks" subtitle="Records with at least one mark not entered yet">
              {data.pending.length === 0 ? <EmptyState icon="checkCircle">Every record has all of its marks.</EmptyState> : (
                <div className="table-wrap scroll-y">
                  <table className="table table-compact">
                    <thead><tr><th className="num">Roll</th><th>Name</th><th>Entered</th><th>Missing</th></tr></thead>
                    <tbody>
                      {data.pending.map((p) => (
                        <tr key={p.rollNumber}>
                          <td className="num">{p.rollNumber}</td>
                          <td><Link to={`/students/${p.rollNumber}/edit`}>{p.name}</Link></td>
                          <td>{p.completedSubjects} of {p.subjectCount}</td>
                          <td className="small">{p.pendingSubjects.join(', ')}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </Card>
          </div>
        </>
      )}
    </div>
  )
}
