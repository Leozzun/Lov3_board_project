// dev 전용 "이 계정으로 보기" 저장 규칙 (U5-2). storage = localStorage (테스트에서는 가짜)
// - 관리자 토큰은 처음 바꿀 때 한 번만 devAdminToken에 보관 → 테스트 계정끼리 바꿔도 관리자 토큰은 그대로
// - token과 member는 항상 같은 계정으로 함께 바꿈
export function switchToTestAccount(storage, { token, member }) {
  if (!token || !member) throw new Error('토큰과 회원 정보가 필요해요')
  if (!storage.getItem('devAdminToken')) {
    storage.setItem('devAdminToken', storage.getItem('token'))
    storage.setItem('devAdminMember', storage.getItem('member'))
  }
  storage.setItem('token', token)
  storage.setItem('member', JSON.stringify(member))
}

export function backToAdmin(storage) {
  const token = storage.getItem('devAdminToken')
  if (!token) return false
  storage.setItem('token', token)
  storage.setItem('member', storage.getItem('devAdminMember'))
  storage.removeItem('devAdminToken')
  storage.removeItem('devAdminMember')
  return true
}

export const isViewingAsTestAccount = (storage) => !!storage.getItem('devAdminToken')

const STATUS = { WAITING: '짝 찾는 중', MATCHED: '매칭됨', CANCELED: '취소', EXPIRED: '만료' }

// 계정 한 줄: "테스트1234 · 컴소과 남 · 짝 찾는 중" / "· 매칭됨 #3" / "· 신청 없음"
export function testAccountLabel(m) {
  const who = [m.department, m.gender === 'MALE' ? '남' : m.gender === 'FEMALE' ? '여' : ''].filter(Boolean).join(' ')
  const st = !m.applicationStatus ? '신청 없음'
    : m.applicationStatus === 'MATCHED' && m.matchId ? `매칭됨 #${m.matchId}` : STATUS[m.applicationStatus] || m.applicationStatus
  return `${m.name} · ${who} · ${st}`
}
