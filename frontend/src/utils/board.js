// 게시판 이름·신고 사유 (UNIV3 U3, SPEC 8·13). 서버 값 → 화면 글자

export const SCOPES = [
  { key: 'SCHOOL', label: '우리 학교' },
  { key: 'ALL', label: '전체' },
]

// 우리 학교: 자유·비밀·정보·과팅 후기 / 전체: 자유만
export const BOARD_TYPES = [
  { key: 'FREE', label: '자유' },
  { key: 'SECRET', label: '비밀' },
  { key: 'INFO', label: '정보' },
  { key: 'MEETING_REVIEW', label: '과팅 후기' },
]

export const boardTypesOf = (scope) => (scope === 'ALL' ? BOARD_TYPES.slice(0, 1) : BOARD_TYPES)

export const boardTypeLabel = (key) => BOARD_TYPES.find(t => t.key === key)?.label || '자유'

export const boardLabel = (scope, boardType) =>
  scope === 'ALL' ? '전체 게시판' : `우리 학교 ${boardTypeLabel(boardType)} 게시판`

// 노쇼는 과팅이 생기는 U5에서
export const REPORT_REASONS = [
  { key: 'CONTACT', label: '연락처 유도' },
  { key: 'ABUSE', label: '욕설·혐오' },
  { key: 'SEXUAL', label: '성희롱' },
  { key: 'IMPERSONATION', label: '사칭·가짜 프로필' },
  { key: 'MONEY', label: '금전 요구' },
  { key: 'ETC', label: '기타' },
]

// 목록에 없는 값(서버에 새 사유가 생겨도)은 영어 그대로 말고 "기타"로
export const reportReasonLabel = (key) => REPORT_REASONS.find(r => r.key === key)?.label || '기타'

// 글·댓글 작성자 표시: 익명이면 "익명1"·"글쓴이"(댓글) / "익명"(글), 실명이면 닉네임
export const writerName = (item) => {
  if (item.anonymous) return item.writerLabel || '익명'
  if (item.member?.withdrawn) return '탈퇴한 회원'
  return item.member?.name || '—'
}

export const shortDate = (value) => {
  if (!value) return ''
  const d = new Date(value)
  const today = new Date()
  if (d.toDateString() === today.toDateString()) return value.slice(11, 16)
  return value.slice(0, 10).replaceAll('-', '.').slice(2)
}

export const errorMessage = (err, fallback) => err.response?.data?.message || fallback

// 실명/익명 안내 (U8): 실명 글은 로그인 회원에게 사진·자기소개 등 프로필이 보임 (개인정보처리방침 2장과 같은 내용)
export const ANONYMOUS_HINT = '실명으로 쓰면 사진·자기소개 등 프로필이 보여요. 익명은 안 보여요'
