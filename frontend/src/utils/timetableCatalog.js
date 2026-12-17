// 우리 과 시간표·과목 목록 화면 문구 (U4-6, SPEC 7-6). 화면과 테스트가 같은 값을 씀
import { DAYS, TERMS, hhmm } from './timetable.js'

// 목록은 이번 학기부터만 (서버 SemesterCalendar.isBefore와 같은 순서)
export function hasCatalog(year, term, currentYear, currentTerm) {
  const order = (t) => TERMS.findIndex(x => x.key === t)
  return year !== currentYear ? year > currentYear : order(term) >= order(currentTerm)
}

// 덮어쓰기 전에 지워지는 것 (숫자는 서버 미리보기의 replace)
export const replaceLine = ({ courses, grades }) =>
  (grades > 0 ? `지금 ${courses}과목과 성적 ${grades}개가 지워져요` : `지금 ${courses}과목이 지워져요`)

// 이름 비교: 공백을 빼고 대소문자·전각 무시 (서버 TimetableShareHash.normalize와 같음)
export const nameKey = (name) => name.normalize('NFKC').replace(/[\s\p{Z}\p{Cc}\p{Cf}]+/gu, '').toLowerCase()
export const timesText = (times) => (times.length ? times.map(t => `${DAYS[t.dayOfWeek - 1]} ${hhmm(t.startTime)}~${hhmm(t.endTime)}`).join(', ') : '시간 없음')
// 교수 · 강의실 · 학점 (모르는 값은 뺌)
export const courseInfo = (c) => [c.professor, c.room, c.credit != null && `${Number(c.credit)}학점`].filter(Boolean).join(' · ')
export const CREDIT_UNKNOWN = '학점을 몰라 3학점으로 넣었어요, 확인해 주세요'
