import { test } from 'node:test'
import assert from 'node:assert/strict'
import { switchToTestAccount, backToAdmin, isViewingAsTestAccount, testAccountLabel } from './devSwitch.js'

function fakeStorage(init = {}) {
  const map = new Map(Object.entries(init))
  return { getItem: k => (map.has(k) ? map.get(k) : null), setItem: (k, v) => map.set(k, String(v)), removeItem: k => map.delete(k), map }
}
const member = (no) => ({ memberNo: no, name: `테스트${no}` })

// 2026-12-10 로컬 확인: 관리자 → A → 관리자 → B → 바로 C, 매번 token과 member가 같은 계정이어야 함
test('관리자와 테스트 계정 사이를 오가도 token과 member는 항상 같은 계정', () => {
  const s = fakeStorage({ token: 'ADMIN', member: JSON.stringify(member(1)) })
  switchToTestAccount(s, { token: 'A', member: member(10) })
  assert.equal(s.getItem('token'), 'A')
  assert.equal(JSON.parse(s.getItem('member')).memberNo, 10)
  assert.equal(isViewingAsTestAccount(s), true)

  assert.equal(backToAdmin(s), true)
  assert.equal(s.getItem('token'), 'ADMIN')
  assert.equal(JSON.parse(s.getItem('member')).memberNo, 1)
  assert.equal(isViewingAsTestAccount(s), false)

  switchToTestAccount(s, { token: 'B', member: member(11) })
  assert.equal(s.getItem('token'), 'B')
  // 띠 드롭다운: 테스트 계정끼리 바로 바꿔도 관리자 토큰은 그대로
  switchToTestAccount(s, { token: 'C', member: member(12) })
  assert.equal(s.getItem('token'), 'C')
  assert.equal(JSON.parse(s.getItem('member')).memberNo, 12)
  assert.equal(s.getItem('devAdminToken'), 'ADMIN')
  backToAdmin(s)
  assert.equal(s.getItem('token'), 'ADMIN')
})

test('관리자로 보고 있을 때 돌아가기는 아무것도 안 바꿈', () => {
  const s = fakeStorage({ token: 'ADMIN', member: '{}' })
  assert.equal(backToAdmin(s), false)
  assert.equal(s.getItem('token'), 'ADMIN')
})

test('계정 한 줄 표시', () => {
  assert.equal(testAccountLabel({ name: '테스트1', department: '컴소과', gender: 'MALE' }), '테스트1 · 컴소과 남 · 신청 없음')
  assert.equal(testAccountLabel({ name: '테스트2', department: '경영과', gender: 'FEMALE', applicationStatus: 'WAITING' }), '테스트2 · 경영과 여 · 짝 찾는 중')
  assert.equal(testAccountLabel({ name: '테스트3', gender: 'FEMALE', applicationStatus: 'MATCHED', matchId: 3 }), '테스트3 · 여 · 매칭됨 #3')
})
