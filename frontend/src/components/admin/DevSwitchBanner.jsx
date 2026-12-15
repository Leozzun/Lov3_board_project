import { useEffect, useState } from 'react'
import { devListTestMembersAsAdmin, devTestMemberTokenAsAdmin } from '../../api/axios'
import { backToAdmin, isViewingAsTestAccount, switchToTestAccount, testAccountLabel } from '../../utils/devSwitch'

// dev 전용: "이 계정으로 보기" 중일 때 맨 위 띠 (U5-2)
// - 드롭다운으로 다른 테스트 계정으로 바로 바꿈(보관한 관리자 토큰으로 목록·토큰을 받음), 계정마다 지금 신청 상태
// - "관리자로 돌아가기"는 관리자 계정으로
export default function DevSwitchBanner() {
  const viewing = isViewingAsTestAccount(localStorage)
  const [members, setMembers] = useState([])
  const [busy, setBusy] = useState(false)
  let current = {}
  try { current = JSON.parse(localStorage.getItem('member') || '{}') } catch { /* 무시 */ }

  useEffect(() => {
    if (!viewing) return
    devListTestMembersAsAdmin(localStorage.getItem('devAdminToken')).then(r => setMembers(r.data)).catch(() => setMembers([]))
  }, [viewing])

  if (!viewing) return null

  const change = async (memberNo) => {
    if (!memberNo || Number(memberNo) === current.memberNo) return
    setBusy(true)
    try {
      const { data } = await devTestMemberTokenAsAdmin(localStorage.getItem('devAdminToken'), memberNo)
      switchToTestAccount(localStorage, data)
      window.location.href = '/meetings'          // 새로 불러와서 이전 계정 화면이 남지 않게
    } catch {
      setBusy(false)
    }
  }
  const back = () => {
    backToAdmin(localStorage)
    window.location.href = '/admin'
  }
  const me = members.find(m => m.memberNo === current.memberNo)

  return (
    <div role="status" style={{ position: 'sticky', top: 0, zIndex: 1000, background: 'var(--c-text)', color: 'var(--c-white)', fontSize: '12px', padding: '6px 12px', display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap' }}>
      <span>dev: 테스트 계정으로 보는 중</span>
      <label className="sr-only" htmlFor="dev-switch">테스트 계정 바꾸기</label>
      <select id="dev-switch" value={current.memberNo || ''} disabled={busy} onChange={e => change(e.target.value)}
        style={{ flex: '1 1 220px', minWidth: 0, fontSize: '12px', padding: '3px 4px', color: 'var(--c-text)' }}>
        {!me && <option value={current.memberNo || ''}>{current.name}</option>}
        {members.map(m => <option key={m.memberNo} value={m.memberNo}>{testAccountLabel(m)}</option>)}
      </select>
      <button type="button" onClick={back} style={{ background: 'var(--c-white)', color: 'var(--c-text)', border: 0, fontSize: '12px', fontWeight: 700, padding: '4px 10px', cursor: 'pointer' }}>관리자로 돌아가기</button>
    </div>
  )
}
