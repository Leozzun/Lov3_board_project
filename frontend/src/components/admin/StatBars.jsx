import { useState } from 'react'

// 눈금 최댓값: 1·2·5 × 10^n 중 가장 작은 것 (0만 있으면 1)
export function niceMax(n) {
  if (n <= 1) return 1
  const base = 10 ** Math.floor(Math.log10(n))
  return [1, 2, 5, 10].map(k => k * base).find(v => v >= n)
}

/**
 * 막대 차트 (지표 탭, U8). 라이브러리 없이 CSS만
 * - rows: [{ key, label(축 글자), name(말풍선·표 글자), values: [숫자…], extra?: [[이름, 글자]…] }], series: [{ name, tone: 'dark'|'light' }]
 * - 마우스를 올리면 그 칸의 값을 말풍선으로, 같은 값은 "표로 보기"에서 키보드·화면 읽기로도 볼 수 있음
 * - max: 나란히 비교하는 차트끼리 같은 눈금을 쓸 때
 */
export default function StatBars({ title, note, rows, series, max, labelEvery = 1 }) {
  const [on, setOn] = useState(null)
  const top = niceMax(max ?? Math.max(0, ...rows.flatMap(r => r.values)))
  const empty = rows.every(r => r.values.every(v => v === 0))
  const extras = rows[0]?.extra || []
  return (
    <section className="ui-card sm st-chart" aria-label={title}>
      <header className="st-chart-head">
        <h3>{title}</h3>
        {series.length > 1 && (
          <ul className="st-legend" aria-label="범례">
            {series.map(s => <li key={s.name}><i className={`st-key ${s.tone}`} aria-hidden="true" />{s.name}</li>)}
          </ul>
        )}
      </header>
      {note && <p className="ui-meta st-note">{note}</p>}
      <div className="st-plot" aria-hidden="true" onMouseLeave={() => setOn(null)}>
        <span className="st-tick top">{top.toLocaleString()}</span>
        <span className="st-tick zero">0</span>
        {empty && <p className="ui-meta st-empty">아직 기록이 없어요</p>}
        {rows.map((r, i) => (
          <div key={r.key} className={`st-col${on === i ? ' on' : ''}`} onMouseEnter={() => setOn(i)}>
            <div className="st-bars">
              {r.values.map((v, k) => <i key={series[k].name} className={`st-bar ${series[k].tone}`} style={{ height: `${(v / top) * 100}%`, minHeight: v > 0 ? '2px' : 0 }} />)}
            </div>
            <span className="st-label">{(rows.length - 1 - i) % labelEvery === 0 ? r.label : ''}</span>
            {on === i && (
              <div className={`st-tip${i > rows.length / 2 ? ' left' : ''}`}>
                <p>{r.name}</p>
                {r.values.map((v, k) => <p key={series[k].name}><b>{v.toLocaleString()}</b> {series[k].name}</p>)}
                {(r.extra || []).map(([n, v]) => <p key={n}><b>{v}</b> {n}</p>)}
              </div>
            )}
          </div>
        ))}
      </div>
      <details className="st-table">
        <summary>표로 보기</summary>
        <div className="st-scroll">
          <table>
            <caption className="sr-only">{title}</caption>
            <thead><tr><th scope="col">기간</th>{series.map(s => <th key={s.name} scope="col">{s.name}</th>)}{extras.map(([n]) => <th key={n} scope="col">{n}</th>)}</tr></thead>
            <tbody>
              {[...rows].reverse().map(r => (
                <tr key={r.key}><th scope="row">{r.name}</th>{r.values.map((v, k) => <td key={series[k].name}>{v.toLocaleString()}</td>)}{(r.extra || []).map(([n, v]) => <td key={n}>{v}</td>)}</tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </section>
  )
}
