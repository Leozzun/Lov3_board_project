// 시간표 공유 화면 문구 (U4-6, SPEC 7-6). 화면과 테스트가 같은 값을 씀
import { TERMS } from './timetable.js'

// 동의 창: SPEC 7-6 문구 그대로
export const CONSENT = {
  title: '같은 학교·학과 사람들이 가져갈 수 있게 공유할까요?',
  message: '이름은 안 보이지만, 인원이 적으면 아는 사람이 짐작할 수 있어요. 알바 같은 개인 일정도 적혀 있으면 같이 보여요.',
  confirmLabel: '공유하기',
  cancelLabel: '안 할래요',
}

// 공유는 이번 학기부터만 (서버 SemesterCalendar.isBefore와 같은 순서)
export function isShareable(year, term, currentYear, currentTerm) {
  const order = (t) => TERMS.findIndex(x => x.key === t)
  return year !== currentYear ? year > currentYear : order(term) >= order(currentTerm)
}

// 이 학기 시간표가 목록에 나오는지, 안 나오면 왜인지 한 줄로. item: 공유 상태의 학기(과목이 없는 학기면 undefined)
export function shareLine(shared, item) {
  if (!shared) return '공유를 꺼 두어서 다른 사람에게 안 보여요'
  if (!item) return '과목을 넣으면 우리 과 목록에 나와요'
  if (item.listed) return '우리 과 목록에 나오고 있어요'
  switch (item.reason) {
    case 'OFF': return '공유를 꺼 두어서 다른 사람에게 안 보여요'
    case 'NO_SCHOOL': return '학교 인증을 하면 우리 과 목록에 나와요'
    case 'NO_DEPARTMENT': return '학과를 입력하면 우리 과 목록에 나와요'
    case 'FEW_COURSES': return '시간이 있는 과목이 3개 이상이면 우리 과 목록에 나와요'
    case 'CONTACT': return '과목 이름·교수·강의실에 연락처가 있어서 목록에 안 나와요. 지우면 나와요'
    case 'HIDDEN': return item.hiddenBy === 'ADMIN' ? '관리자가 숨겼어요' : '신고가 들어와 확인 중이에요'
    default: return '지금은 우리 과 목록에 안 나와요'
  }
}

// 덮어쓰기 전에 지워지는 것 (숫자는 서버 미리보기의 replace)
export const replaceLine = ({ courses, grades }) =>
  (grades > 0 ? `지금 ${courses}과목과 성적 ${grades}개가 지워져요` : `지금 ${courses}과목이 지워져요`)
