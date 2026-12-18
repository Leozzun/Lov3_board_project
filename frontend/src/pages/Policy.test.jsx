import { describe, test, expect, afterEach } from 'vitest'
import { render, screen, cleanup } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { readFileSync } from 'node:fs'
import { Terms, Privacy, EFFECTIVE_DATE, CONTACT_EMAIL } from './Policy'

// U8: 개인정보처리방침·약관 — 보호책임자·문의·시행일, 보관 기간 값(RetentionServiceImpl과 같음), 법률 검토 아님, 사실과 다른 옛 문장 없음
const show = (Page) => render(<MemoryRouter><Page /></MemoryRouter>)
const text = () => document.body.textContent

describe('개인정보처리방침·약관', () => {
  afterEach(cleanup)

  test('공통: 법률 검토 아님 표시, 시행일, 문의 메일 링크. "전문은 준비 중" 문구는 없음', () => {
    for (const Page of [Privacy, Terms]) {
      show(Page)
      expect(text()).toContain('법률 검토를 거친 문서가 아니에요')
      expect(text()).toContain(`시행일: ${EFFECTIVE_DATE}`)
      expect(screen.getByRole('link', { name: CONTACT_EMAIL }).getAttribute('href')).toBe(`mailto:${CONTACT_EMAIL}`)
      expect(text()).not.toContain('전문은 준비 중')
      cleanup()
    }
  })

  test('방침: 보호책임자, 실명 글에 보이는 항목(사진 최대 6장·다른 학교 회원), 국외 이전 보유 기간', () => {
    show(Privacy)
    expect(text()).toContain('보호책임자: 홍준화(운영자)')
    expect(text()).toContain('가입 메일과 다른 메일로 인증하면 그 메일은 원문을 저장하지 않고 해시만 남겨요')
    expect(text()).toContain('프로필 사진(최대 6장 전부)')
    expect(text()).toContain('전체 게시판 글은 다른 학교 회원을 포함한 모든 회원에게 보여요')
    expect(text()).toContain('서비스와 AWS 모두 입력과 결과를 저장하지 않고, 모델 학습에 쓰지 않아요(AWS Bedrock 정책)')
    expect(text()).toContain('발송 계정 보낸메일함 사본은 발송 다음 날 휴지통으로 옮기고, 휴지통에서 30일 뒤 완전히 지워져요')
  })

  test('방침: 보관 기간 값', () => {
    show(Privacy)
    for (const line of [
      '약관 동의 기록: 탈퇴 1년 뒤 삭제',
      '이용 정지 이유: 탈퇴 1년 뒤 삭제',
      '모임 시각에서 1년 뒤 삭제',
      '해시만 1년 보관한 뒤 삭제',
      '인증 코드 기록(메일 주소·요청 IP): 만든 지 24시간 뒤 삭제',
      'AI 사용 횟수: 30일 뒤 삭제',
      '서비스 통계는 개인을 알 수 없는 날짜별 건수만 보관해요',
      '신고: 처리를 마친 뒤 1년이 지나면 삭제',
      '익명 작성자 확인 기록: 1년 뒤 삭제',
      '우리 학교 추가 요청: 처리한 뒤 90일이 지나면 삭제',
      '최대 14일 보관한 뒤 삭제',
      '서버 백업을 30일 보관한 뒤 삭제',
      '30일 보관한 뒤 완전히 지워요',
      '탈퇴하면 남의 글에 단 익명 댓글의 번호는 누군지 알 수 없는 탈퇴 회원 번호로만 남아요',
    ]) expect(text()).toContain(line)
  })

  test('방침: 과목 목록(U4-6) — 쓰는 곳, 보이는 정보, 빠지는 때. 학과 안내 문구도 같은 내용', () => {
    show(Privacy)
    expect(text()).toContain('내 시간표와 성적은 다른 회원에게 보이지 않아요')
    expect(text()).toContain('안내에서 확인(또는 쓰지 않기)을 누른 시각과 쓰지 않기 설정')
    expect(text()).toContain("프로필의 학교 인증 칸에서 '내 과목을 과목 목록에 쓰지 않기'")
    expect(text()).not.toContain('시간표 화면에서 \'내 과목')
    expect(text()).toContain('2명 이상이 넣었을 때 회원 정보 없이 같은 학교·과의 과목 목록에 쓰여요')
    expect(text()).toContain('쓰지 않기를 켜거나 과목을 지우거나 탈퇴하면 바로 빠져요')
    for (const file of ['../components/profile/SchoolCard.jsx']) expect(readFileSync(new URL(file, import.meta.url), 'utf8')).toContain('우리 과 과목 목록에 쓰여요')
  })

  test('사실과 다른 옛 문장이 없음', () => {
    show(Privacy)
    expect(text()).not.toContain('시간표·학점: 본인만 봐요')
    expect(text()).not.toContain('탈퇴하면 개인정보는 바로 삭제')
    expect(text()).not.toContain('남의 글에서 받은 익명 번호')
    cleanup()
    show(Terms)
    expect(text()).not.toContain('탈퇴하면 개인정보와 작성한 글·댓글이 모두 삭제')
  })

  test('약관: 만남 책임·공개 장소 문장, 정지 중 탈퇴 1년', () => {
    show(Terms)
    expect(text()).toContain('만남은 회원끼리 하는 일이고 서비스는 매칭과 안내만 해요')
    expect(text()).toContain('처음 만날 때는 공개된 장소(카페)에서 만나요')
    expect(text()).toContain('1년 동안 같은 메일로 다시 가입할 수 없어요')
  })

  test('학교 인증 화면: "학교 메일 주소는 저장하지 않아요"(가입 메일은 저장됨) 대신 실제 동작 문구', () => {
    for (const file of ['../components/profile/SchoolCard.jsx', '../components/school/SchoolVerificationForm.jsx']) {
      const src = readFileSync(new URL(file, import.meta.url), 'utf8')
      expect(src).not.toContain('학교 메일 주소는 저장하지 않')
      expect(src).toContain('해시로만 남겨')
      expect(src).toContain('다른 회원에게 보이지 않아요')
    }
  })
})
