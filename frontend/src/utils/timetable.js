// 시간표 화면 공용 값 (U4-1)

export const TERMS = [
  { key: 'SPRING', label: '1학기' },
  { key: 'SUMMER', label: '여름 계절' },
  { key: 'FALL', label: '2학기' },
  { key: 'WINTER', label: '겨울 계절' },
]
export const termLabel = (term) => TERMS.find(t => t.key === term)?.label || term
export const semesterLabel = (year, term) => `${year} ${termLabel(term)}`

// 요일 1=월 ~ 7=일 (서버와 같음)
export const DAYS = ['월', '화', '수', '목', '금', '토', '일']
export const dayLabel = (day) => DAYS[day - 1]

// 과목 색 10가지 (서버 colorIndex 0~9). 글자는 진한 색이라 배경과 대비가 충분함
export const PALETTE = [
  { bg: '#ffe3e3', fg: '#8a1c1c' }, { bg: '#ffedd5', fg: '#8a3b0a' }, { bg: '#fef3c7', fg: '#7a5200' },
  { bg: '#dcfce7', fg: '#14532d' }, { bg: '#d1fae5', fg: '#064e3b' }, { bg: '#cffafe', fg: '#155e75' },
  { bg: '#dbeafe', fg: '#1e3a8a' }, { bg: '#e0e7ff', fg: '#312e81' }, { bg: '#f3e8ff', fg: '#581c87' },
  { bg: '#fce7f3', fg: '#831843' },
]
export const colorOf = (index) => PALETTE[((index % PALETTE.length) + PALETTE.length) % PALETTE.length]

// "09:30" 또는 "09:30:00" → 570 (분)
export const toMinutes = (time) => {
  const [h, m] = String(time).split(':').map(Number)
  return h * 60 + m
}
export const hhmm = (time) => String(time).slice(0, 5)

// 150 → "2시간 30분"
export const durationLabel = (minutes) => {
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  return [h ? `${h}시간` : '', m ? `${m}분` : ''].filter(Boolean).join(' ')
}

// 서버와 같은 겹침 규칙: 같은 요일 [시작, 끝)이 겹치면 겹침 (저장 전에 미리 경고)
export function overlapsOthers(times, courses, selfId) {
  return courses.some(c => c.courseId !== selfId && c.times.some(o => times.some(t =>
    t.dayOfWeek && t.startTime && t.endTime && Number(t.dayOfWeek) === o.dayOfWeek
    && toMinutes(t.startTime) < toMinutes(o.endTime) && toMinutes(o.startTime) < toMinutes(t.endTime))))
}
