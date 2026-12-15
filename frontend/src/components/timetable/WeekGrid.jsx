import { DAYS, colorOf, toMinutes } from '../../utils/timetable'

const ROW = 28        // 30분 칸 높이(px)

/**
 * 주간 시간표 표 (U4-1, 모바일 먼저)
 * - 열: 월~금, 토·일은 그 요일에 과목이 있을 때만
 * - 행: 30분 칸, 기본 09:00~18:00, 더 이른·늦은 과목이 있으면 그 시각까지 늘어남
 * - 겹치는 과목은 같은 요일 안에서 나란히(반씩) + ⚠
 * - 칸 (2026-12-15): 과목 파스텔 색(colorIndex) + 1px 옅은 테두리, highlight(오늘 지금·다음 수업 하나)만 검은 칸
 */
export default function WeekGrid({ courses, onSelect, highlight }) {
  const slots = courses.flatMap(c => c.times.map((t, i) => ({ course: c, key: `${c.courseId}-${i}`, day: t.dayOfWeek, start: toMinutes(t.startTime), end: toMinutes(t.endTime) })))
  const days = [1, 2, 3, 4, 5, ...[6, 7].filter(d => slots.some(s => s.day === d))]
  const startHour = Math.min(9, ...slots.map(s => Math.floor(s.start / 60)))
  const endHour = Math.max(18, ...slots.map(s => Math.ceil(s.end / 60)))
  const hours = Array.from({ length: endHour - startHour }, (_, i) => startHour + i)
  const height = (endHour - startHour) * 2 * ROW
  const top = (min) => ((min - startHour * 60) / 30) * ROW

  return (
    <div className="tt-grid" role="table" aria-label="주간 시간표"
      style={{ gridTemplateColumns: `32px repeat(${days.length}, 1fr)` }}>
      <div role="row" style={{ display: 'contents' }}>
        <div className="tt-head" aria-hidden="true" />
        {days.map(d => <div key={d} role="columnheader" className="tt-head">{DAYS[d - 1]}</div>)}
      </div>
      <div className="tt-hours" style={{ height }} aria-hidden="true">
        {hours.map(h => <span key={h} style={{ top: (h - startHour) * 2 * ROW }}>{String(h).padStart(2, '0')}</span>)}
      </div>
      {days.map(d => (
        <div key={d} className="tt-day" style={{ height, backgroundSize: `100% ${ROW * 2}px` }}>
          {lanes(slots.filter(s => s.day === d)).map(({ slot, lane, laneCount }) => {
            const warn = slot.course.overlapWith?.length > 0
            const color = colorOf(slot.course.colorIndex)
            const hl = !!highlight && highlight.day === d && highlight.courseId === slot.course.courseId && toMinutes(highlight.startTime) === slot.start
            return (
              <button key={slot.key} type="button" className={hl ? 'tt-block highlight' : 'tt-block'} data-highlight={hl ? 'true' : undefined} onClick={() => onSelect(slot.course)}
                style={{
                  top: top(slot.start), height: Math.max(top(slot.end) - top(slot.start) - 2, 18),
                  left: `calc(${(lane / laneCount) * 100}% + 1px)`, width: `calc(${100 / laneCount}% - 2px)`,
                  ...(hl ? {} : { background: color.bg, color: color.fg }),
                }}
                aria-label={`${slot.course.name} ${DAYS[d - 1]} ${Math.floor(slot.start / 60)}시${slot.start % 60 ? ` ${slot.start % 60}분` : ''}${warn ? ', 다른 과목과 시간이 겹침' : ''}${hl ? ', 지금·다음 수업' : ''}`}>
                <strong>{warn && '⚠ '}{slot.course.name}</strong>
                {slot.course.room && <span>{slot.course.room}</span>}
              </button>
            )
          })}
        </div>
      ))}
    </div>
  )
}

// 같은 요일에서 겹치는 칸끼리 나란히 놓을 자리 정하기 (겹치는 묶음마다 칸 수 계산)
export function lanes(daySlots) {
  const sorted = [...daySlots].sort((a, b) => a.start - b.start || a.end - b.end)
  const result = []
  let cluster = []
  let clusterEnd = -1
  const flush = () => {
    const laneEnds = []
    const placed = cluster.map(slot => {
      let lane = laneEnds.findIndex(end => end <= slot.start)
      if (lane < 0) { lane = laneEnds.length; laneEnds.push(slot.end) } else laneEnds[lane] = slot.end
      return { slot, lane }
    })
    placed.forEach(p => result.push({ ...p, laneCount: laneEnds.length }))
    cluster = []
  }
  for (const slot of sorted) {
    if (cluster.length && slot.start >= clusterEnd) flush()
    cluster.push(slot)
    clusterEnd = Math.max(clusterEnd, slot.end)
  }
  if (cluster.length) flush()
  return result
}
