import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { enterBirthDate } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'

const SUSPENDED_MESSAGE = '이용이 정지된 계정이에요. 관리자에게 문의해 주세요.'

// "2008-03-05" → "2008년 3월 5일"
function toKoreanDate(value) {
  const [year, month, day] = value.split('-').map(Number)
  return `${year}년 ${month}월 ${day}일`
}

// 기존 회원 생년월일 입력 (한 번만). 입력 전에는 다른 화면으로 갈 수 없음
export default function BirthDate() {
  const { member, updateMember, logout } = useAuth()
  const navigate = useNavigate()
  const [birthDate, setBirthDate] = useState('')
  const [error, setError] = useState('')
  const [suspended, setSuspended] = useState(false)
  const [saving, setSaving] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!birthDate) { setError('생년월일을 입력해 주세요.'); return }
    // 확인창에는 날짜와 "바꿀 수 없음"만 안내 (나이·정지 조건은 알려주지 않음)
    if (!window.confirm(`생년월일을 ${toKoreanDate(birthDate)}로 저장할까요?\n저장 후에는 바꿀 수 없어요.`)) return
    setError('')
    setSaving(true)
    try {
      const res = await enterBirthDate(birthDate)
      if (res.data.status === 'SUSPENDED') {
        // 만 19세 미만: 이용 정지 → 안내 화면을 먼저 보여주고 "확인"을 누를 때 로그아웃
        // (바로 로그아웃하면 이 화면의 PrivateRoute가 곧장 /login으로 보내 안내가 보이지 않음)
        setSuspended(true)
        return
      }
      updateMember({ birthDateRequired: false })
      navigate('/')
    } catch (err) {
      setError(err.response?.data?.message || '저장에 실패했어요.')
    } finally {
      setSaving(false)
    }
  }

  // 로그아웃 후 로그인 화면에서도 정지 안내를 한 번 더 보여줌 (이 화면에서 새로고침해도 서버가 401 + 같은 안내를 줌)
  const handleSuspendedConfirm = () => {
    try {
      sessionStorage.setItem('authMessage', SUSPENDED_MESSAGE)
    } catch { /* 저장 불가 환경이면 안내 없이 이동 */ }
    logout()
    navigate('/login')
  }

  if (suspended) {
    return (
      <div className="page" style={{ maxWidth: '420px', margin: '0 auto', padding: '160px 24px' }}>
        <h2 style={{ fontSize: '22px', fontWeight: '700', marginBottom: '16px' }}>이용이 정지됐어요</h2>
        <p style={{ fontSize: '14px', color: '#5a5a5a', lineHeight: 1.7, marginBottom: '32px' }}>
          LOV3는 만 19세 이상만 이용할 수 있어요.<br />
          만 19세 미만이라 이용이 정지됐어요. 관리자에게 문의해 주세요.
        </p>
        <button onClick={handleSuspendedConfirm} className="btn btn-dark" style={{ fontSize: '12px' }}>확인</button>
      </div>
    )
  }

  return (
    <div className="page" style={{ maxWidth: '420px', margin: '0 auto', padding: '160px 24px' }}>
      <h2 style={{ fontSize: '22px', fontWeight: '700', marginBottom: '12px' }}>생년월일을 입력해 주세요</h2>
      <p style={{ fontSize: '14px', color: '#5a5a5a', lineHeight: 1.7, marginBottom: '40px' }}>
        {member?.name}님, LOV3는 만 19세 이상만 이용할 수 있어요.<br />
        서비스를 계속 이용하려면 생년월일을 입력해 주세요. <b>저장 후에는 바꿀 수 없어요.</b>
      </p>
      <form onSubmit={handleSubmit} noValidate style={{ display: 'flex', flexDirection: 'column', gap: '24px' }}>
        <div className="form-group">
          <label>생년월일</label>
          <input type="date" value={birthDate} onChange={e => setBirthDate(e.target.value)} min="1900-01-01" />
        </div>
        {error && <p role="alert" style={{ fontSize: '13px', color: '#c8102e' }}>{error}</p>}
        <div style={{ display: 'flex', gap: '12px' }}>
          <button type="submit" className="btn btn-dark" disabled={saving} style={{ fontSize: '12px' }}>
            {saving ? '저장 중...' : '저장'}
          </button>
          <button type="button" onClick={() => { logout(); navigate('/') }} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>
            로그아웃
          </button>
        </div>
      </form>
    </div>
  )
}
