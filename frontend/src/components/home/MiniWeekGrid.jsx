import { DAYS, colorOf } from '../../utils/timetable'
import { compressHours } from '../../utils/home'
import { lanes } from '../timetable/WeekGrid'

/**
 * 홈 PC용 압축 주간 시간표 (U6 시안). 시간표 화면의 WeekGrid와 별개 (그쪽은 그대로)
 * - 1시간 24px 고정, 사이 빈 시간 2시간 이상은 "⋯" 띠로 접음 (utils/home compressHours)
 * - 열: 월~금 + 수업 있는 주말, 오늘 요일 헤더 굵게
 * - 칸(2026-12-15): 과목 파스텔 색(colorIndex, 시간표 탭과 같음) + 1px 옅은 테두리, 오늘의 지금(없으면 다음) 수업 하나만 검은 칸. 16px보다 낮은 칸은 글자 없이
 * - 누르는 버튼 없음 (카드의 "시간표 보기"로 이동). 화면 읽기는 칸마다 이름·요일·시각
 */
export default function MiniWeekGrid({ weekCourses, todayDow, highlight }) {
  const g = compressHours(weekCourses)
  if (g.slots.length === 0) return null
  const days = [1, 2, 3, 4, 5, ...[6, 7].filter(d => g.slots.some(s => s.day === d))]
  const isHighlight = (slot) => highlight && slot.day === todayDow && slot.course.courseId === highlight.courseId && slot.startTime === highlight.startTime
  return (
    <div className="mini-grid" data-testid="mini-week-grid" style={{ gridTemplateColumns: `30px repeat(${days.length}, minmax(0, 1fr))` }}>
      <div aria-hidden="true" />
      {days.map(d => <div key={d} className={d === todayDow ? 'mini-grid-head today' : 'mini-grid-head'} aria-hidden="true">{DAYS[d - 1]}</div>)}
      <div className="mini-grid-hours" style={{ height: g.height }} aria-hidden="true">
        {g.segments.map(s => s.type === 'gap'
          ? <span key={`g${s.from}`} className="mini-grid-gap" style={{ top: s.y }}>⋯</span>
          : Array.from({ length: s.to - s.from }, (_, i) => <span key={s.from + i} style={{ top: s.y + i * 24 }}>{String(s.from + i).padStart(2, '0')}</span>))}
      </div>
      {days.map(d => (
        <div key={d} className={d === todayDow ? 'mini-grid-day today' : 'mini-grid-day'} style={{ height: g.height }}>
          {lanes(g.slots.filter(s => s.day === d)).map(({ slot, lane, laneCount }) => {
            const top = g.y(slot.start)
            const height = Math.max(g.y(slot.end) - top - 1, 4)
            const hl = isHighlight(slot)
            return (
              <div key={slot.key} className={hl ? 'mini-block highlight' : 'mini-block'} data-highlight={hl ? 'true' : undefined}
                role="img" aria-label={`${slot.course.name} ${DAYS[d - 1]} ${Math.floor(slot.start / 60)}시${slot.start % 60 ? ` ${slot.start % 60}분` : ''}${hl ? ', 지금·다음 수업' : ''}`}
                style={{ ...(hl ? {} : { background: colorOf(slot.course.colorIndex).bg, color: colorOf(slot.course.colorIndex).fg }), top, height, left: `calc(${(lane / laneCount) * 100}%)`, width: `calc(${100 / laneCount}% - 1px)`, padding: height < 16 ? 0 : undefined }}>
                {height >= 16 && slot.course.name}
              </div>
            )
          })}
        </div>
      ))}
    </div>
  )
}
