import { useState } from 'react'
import { EmptyState, Icon } from './ui'

/**
 * Charts drawn with plain HTML/CSS.
 *
 * Every chart here is a single series in one hue (so no legend box: the card title
 * names it), thin columns with a rounded top growing from one baseline, hairline
 * gridlines, a hover tooltip per column, a direct label only on the tallest column,
 * and a table view so no value depends on reading the chart.
 */

export interface ColumnDatum {
  label: string
  value: number
  /** Longer name shown in the tooltip and the table, e.g. a full subject name. */
  fullLabel?: string
  /** Extra tooltip line, e.g. "12 students with marks". */
  note?: string
}

/** A "nice" axis maximum and about four ticks: steps of 1, 2, (2.5,) 5 × 10^n; whole steps for counts. */
function niceScale(max: number, integers: boolean, fixedMax?: number): { top: number; ticks: number[] } {
  if (fixedMax !== undefined) {
    const step = fixedMax / 4
    return { top: fixedMax, ticks: [0, 1, 2, 3, 4].map((i) => i * step) }
  }
  if (max <= 0) return { top: 4, ticks: [0, 1, 2, 3, 4] }
  const rough = max / 4
  const magnitude = Math.pow(10, Math.floor(Math.log10(rough)))
  const multipliers = integers ? [1, 2, 5, 10] : [1, 2, 2.5, 5, 10]
  let step = multipliers.map((m) => m * magnitude).find((s) => s >= rough) ?? 10 * magnitude
  if (integers) step = Math.max(1, Math.round(step))
  const top = Math.ceil(max / step) * step
  const ticks: number[] = []
  for (let t = 0; t <= top + 1e-9; t += step) ticks.push(Number(t.toFixed(6)))
  return { top, ticks }
}

export function ColumnChart({ data, format = (v) => String(v), fixedMax, valueName, emptyMessage, height = 220 }: {
  data: ColumnDatum[]
  format?: (value: number) => string
  fixedMax?: number
  valueName: string
  emptyMessage: string
  height?: number
}) {
  const [showTable, setShowTable] = useState(false)
  const [hover, setHover] = useState<number | null>(null)
  const hasData = data.some((d) => d.value > 0)
  if (!hasData) return <EmptyState>{emptyMessage}</EmptyState>

  const max = Math.max(...data.map((d) => d.value))
  const { top, ticks } = niceScale(max, data.every((d) => Number.isInteger(d.value)), fixedMax)
  const peak = data.findIndex((d) => d.value === max)

  return (
    <div className="chart">
      <div className="chart-toolbar">
        <button className="link-btn" onClick={() => setShowTable((v) => !v)} aria-pressed={showTable}>
          <Icon name={showTable ? 'chart' : 'table'} size={14} />
          {showTable ? 'Show chart' : 'Show table'}
        </button>
      </div>
      {showTable ? (
        <table className="table table-compact">
          <thead><tr><th>Category</th><th className="num">{valueName}</th></tr></thead>
          <tbody>
            {data.map((d) => (
              <tr key={d.label}><td>{d.fullLabel ?? d.label}</td><td className="num">{format(d.value)}</td></tr>
            ))}
          </tbody>
        </table>
      ) : (
        <div className="columns" style={{ height }}>
          <div className="columns-grid" aria-hidden="true">
            {ticks.slice().reverse().map((t) => (
              <div key={t} className="grid-line"><span className="tick">{format(t)}</span></div>
            ))}
          </div>
          <div className="columns-plot" role="img"
            aria-label={`${valueName}: ` + data.map((d) => `${d.fullLabel ?? d.label} ${format(d.value)}`).join(', ')}>
            {data.map((d, i) => (
              <div key={d.label} className="column-slot" onMouseEnter={() => setHover(i)}
                onMouseLeave={() => setHover(null)} onFocus={() => setHover(i)} onBlur={() => setHover(null)}
                tabIndex={0}>
                <div className="column-track">
                  <div className={`column-bar ${d.value > 0 ? 'nonzero' : ''} ${hover !== null && hover !== i ? 'dim' : ''}`}
                    style={{ height: `${(d.value / top) * 100}%` }}>
                    {i === peak && hover === null && <span className="column-value">{format(d.value)}</span>}
                  </div>
                  {hover === i && (
                    <div className="tooltip" style={{ bottom: `calc(${(d.value / top) * 100}% + 8px)` }}>
                      <strong>{d.fullLabel ?? d.label}</strong>
                      <span>{valueName}: {format(d.value)}</span>
                      {d.note && <span className="muted">{d.note}</span>}
                    </div>
                  )}
                </div>
                <div className="column-label" title={d.fullLabel ?? d.label}>{d.label}</div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  )
}

export interface Segment {
  label: string
  count: number
  tone: 'good' | 'critical' | 'warning'
}

/** One whole split into parts (e.g. Pass / Fail / Incomplete), with a legend that names every part. */
export function SegmentedBar({ segments, emptyMessage }: { segments: Segment[]; emptyMessage: string }) {
  const total = segments.reduce((sum, s) => sum + s.count, 0)
  if (total === 0) return <EmptyState>{emptyMessage}</EmptyState>
  return (
    <div className="segmented">
      <div className="segmented-bar" role="img"
        aria-label={segments.map((s) => `${s.label}: ${s.count}`).join(', ')}>
        {segments.filter((s) => s.count > 0).map((s) => (
          <div key={s.label} className={`segment tone-${s.tone}`} style={{ flexGrow: s.count }}
            title={`${s.label}: ${s.count} (${((s.count * 100) / total).toFixed(1)}%)`} />
        ))}
      </div>
      <ul className="segmented-legend">
        {segments.map((s) => (
          <li key={s.label}>
            <span className={`swatch tone-${s.tone}`} aria-hidden="true" />
            <span className="legend-label">{s.label}</span>
            <span className="legend-value">{s.count}</span>
            <span className="muted">{((s.count * 100) / total).toFixed(0)}%</span>
          </li>
        ))}
      </ul>
    </div>
  )
}
