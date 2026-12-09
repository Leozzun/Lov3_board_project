// dev 전용: "이 계정으로 보기" 중일 때 맨 위 띠. 누르면 관리자 계정으로 돌아감 (U5-2)
export default function DevSwitchBanner() {
  if (!localStorage.getItem('devAdminToken')) return null
  let name = ''
  try { name = JSON.parse(localStorage.getItem('member') || '{}').name || '' } catch { /* 무시 */ }
  const back = () => {
    localStorage.setItem('token', localStorage.getItem('devAdminToken'))
    localStorage.setItem('member', localStorage.getItem('devAdminMember'))
    localStorage.removeItem('devAdminToken')
    localStorage.removeItem('devAdminMember')
    window.location.href = '/admin'
  }
  return (
    <div role="status" style={{ position: 'sticky', top: 0, zIndex: 1000, background: '#8a3b0a', color: '#fff', fontSize: '12px', padding: '6px 12px', display: 'flex', alignItems: 'center', gap: '8px' }}>
      <span style={{ flex: 1 }}>dev: 테스트 계정 {name}(으)로 보는 중</span>
      <button type="button" onClick={back} style={{ background: '#fff', color: '#8a3b0a', border: 0, fontSize: '12px', fontWeight: 700, padding: '4px 10px', cursor: 'pointer' }}>관리자로 돌아가기</button>
    </div>
  )
}
