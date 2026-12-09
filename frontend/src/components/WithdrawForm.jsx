import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { withdrawMyAccount } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'

/**
 * 작게 접힌 "회원 탈퇴" (비밀번호 확인). 온보딩·학교 인증 전 계정 화면 공용
 * 서버는 온보딩 중·학교 인증 전이어도 탈퇴 요청은 허용 (JWTFilter)
 */
const linkButton = { background: 'none', border: 'none', padding: 0, fontSize: '12px', color: '#a0a0a0', textDecoration: 'underline', cursor: 'pointer' }

export default function WithdrawForm({ label = '회원 탈퇴' }) {
  const { logout } = useAuth()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const [pwd, setPwd] = useState('')
  const [error, setError] = useState('')

  const handleWithdraw = async () => {
    if (!pwd) { setError('비밀번호를 입력해 주세요.'); return }
    if (!window.confirm('정말 탈퇴하시겠어요? 되돌릴 수 없어요.')) return
    try {
      await withdrawMyAccount(pwd)
      logout()
      navigate('/')
    } catch (err) {
      setError(err.response?.data?.message || '탈퇴에 실패했어요.')
    }
  }

  return (
    <>
      <button type="button" onClick={() => { setOpen(o => !o); setPwd(''); setError('') }} aria-expanded={open} style={linkButton}>
        {label}
      </button>
      {open && (
        <div style={{ marginTop: '16px', flexBasis: '100%' }}>
          <p style={{ fontSize: '12px', color: '#5a5a5a', lineHeight: 1.7, marginBottom: '12px' }}>
            탈퇴하면 개인정보와 작성한 글·댓글이 모두 삭제돼요. 되돌릴 수 없어요.
          </p>
          <div className="form-group">
            <label htmlFor="withdraw-pwd">비밀번호 확인</label>
            <input id="withdraw-pwd" type="password" value={pwd} onChange={e => setPwd(e.target.value)} placeholder="현재 비밀번호" autoComplete="current-password" />
          </div>
          {error && <p role="alert" style={{ fontSize: '13px', color: '#c8102e', marginTop: '8px' }}>{error}</p>}
          <button type="button" onClick={handleWithdraw} className="btn btn-outline-dark"
            style={{ fontSize: '12px', color: '#c8102e', borderColor: '#c8102e', marginTop: '12px' }}>
            탈퇴하기
          </button>
        </div>
      )}
    </>
  )
}
