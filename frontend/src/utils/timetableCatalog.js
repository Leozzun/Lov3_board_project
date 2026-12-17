// 우리 과 시간표·과목 목록 화면 문구 (U4-6, SPEC 7-6). 화면과 테스트가 같은 값을 씀
import { TERMS } from './timetable.js'

// 목록은 이번 학기부터만 (서버 SemesterCalendar.isBefore와 같은 순서)
export function hasCatalog(year, term, currentYear, currentTerm) {
  const order = (t) => TERMS.findIndex(x => x.key === t)
  return year !== currentYear ? year > currentYear : order(term) >= order(currentTerm)
}

// 덮어쓰기 전에 지워지는 것 (숫자는 서버 미리보기의 replace)
export const replaceLine = ({ courses, grades }) =>
  (grades > 0 ? `지금 ${courses}과목과 성적 ${grades}개가 지워져요` : `지금 ${courses}과목이 지워져요`)
