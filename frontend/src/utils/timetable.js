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

// 서버와 같은 겹침 규칙: 같은 요일 [시작, 끝)이 겹치면 겹침 (저장 전에 미리 경고)
export function overlapsOthers(times, courses, selfId) {
  return courses.some(c => c.courseId !== selfId && c.times.some(o => times.some(t =>
    t.dayOfWeek && t.startTime && t.endTime && Number(t.dayOfWeek) === o.dayOfWeek
    && toMinutes(t.startTime) < toMinutes(o.endTime) && toMinutes(o.startTime) < toMinutes(t.endTime))))
}

// "월 1-2, 수 3" + 1교시 시작·수업 길이·쉬는 시간 → 시간대 (U4-4 "교시 → 시각" 도우미, 2026-12-10 쉬는 시간 추가)
// n교시 시작 = 1교시 시작 + (n-1)×(수업+쉬는 시간), 이어진 교시는 마지막 교시 끝(시작+수업 길이)까지 한 칸
export function periodsToTimes(periods, firstStart, classMinutes, breakMinutes = 0) {
  const base = toMinutes(firstStart)
  const len = Number(classMinutes)
  const gap = Number(breakMinutes) || 0
  if (!periods || Number.isNaN(base) || !(len > 0) || gap < 0) return []
  const startOf = (n) => base + (n - 1) * (len + gap)
  const pad = (n) => String(n).padStart(2, '0')
  const at = (m) => { const v = Math.min(m, 23 * 60 + 55); return `${pad(Math.floor(v / 60))}:${pad(v % 60)}` }
  const times = []
  for (const [, day, nums] of periods.matchAll(/([월화수목금토일])\s*\(?\s*([0-9][0-9,~\-\s]*)/g)) {
    const set = new Set()
    for (const part of nums.split(',')) {
      const [a, b] = part.split(/[-~]/).map(x => parseInt(x, 10))
      if (Number.isNaN(a)) continue
      const end = Number.isInteger(b) ? b : a          // "3"처럼 하나만 있으면 그 교시만
      for (let p = a; p <= end && p - a < 20; p++) set.add(p)
    }
    const sorted = [...set].sort((x, y) => x - y)
    let runStart = null
    sorted.forEach((p, i) => {
      if (runStart === null) runStart = p
      if (sorted[i + 1] !== p + 1) {
        times.push({ dayOfWeek: DAYS.indexOf(day) + 1, startTime: at(startOf(runStart)), endTime: at(startOf(p) + len) })
        runStart = null
      }
    })
  }
  return times.slice(0, 7)
}

