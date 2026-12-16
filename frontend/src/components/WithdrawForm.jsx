import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { withdrawMyAccount } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import { useConfirm } from './ui/ConfirmDialog'

/**
 * 작게 접힌 "회원 탈퇴" (비밀번호 확인). 온보딩·학교 인증 전 계정 화면 공용
 * 서버는 온보딩 중·학교 인증 전이어도 탈퇴 요청은 허용 (JWTFilter)
 */
const linkButton = { background: 'none', border: 'none', padding: '8px 0', fontSize: 'var(--fs-13)', color: 'var(--c-sub2)', textDecoration: 'underline', cursor: 'pointer' }

export default function WithdrawForm({ label = '회원 탈퇴' }) {
  const [confirmEl, confirm] = useConfirm()
  const { logout } = useAuth()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const [pwd, setPwd] = useState('')
  const [error, setError] = useState('')

  const handleWithdraw = async () => {
    if (!pwd) { setError('비밀번호를 입력해 주세요.'); return }
    if (!(await confirm({ title: '정말 탈퇴할까요?', message: '개인정보와 작성한 글·댓글이 삭제되고 되돌릴 수 없어요. 일부 기록은 개인정보처리방침에 적힌 기간 동안 남아요.', confirmLabel: '탈퇴하기', danger: true }))) return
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
      {confirmEl}
      <button type="button" onClick={() => { setOpen(o => !o); setPwd(''); setError('') }} aria-expanded={open} style={linkButton}>
        {label}
      </button>
      {open && (
        <div className="ui-warn" style={{ marginTop: '12px', flexBasis: '100%' }}>
          <p style={{ fontSize: 'var(--fs-14)', color: 'var(--c-sub1)', lineHeight: 1.7, marginBottom: '12px' }}>
            탈퇴하면 개인정보와 작성한 글·댓글이 바로 삭제돼요. 답글이 달린 댓글은 내용 없이 자리만 남고,
            미팅 기록 등 일부 기록은 정해진 기간 보관한 뒤 지워요(<Link to="/privacy">개인정보처리방침</Link> 5항). 되돌릴 수 없어요.
          </p>
          <div className="form-group">
            <label htmlFor="withdraw-pwd">비밀번호 확인</label>
            <input id="withdraw-pwd" type="password" value={pwd} onChange={e => setPwd(e.target.value)} placeholder="현재 비밀번호" autoComplete="current-password" />
          </div>
          {error && <p role="alert" className="ui-error" style={{ marginTop: '8px' }}>{error}</p>}
          <button type="button" onClick={handleWithdraw} className="ui-btn danger" style={{ marginTop: '12px' }}>
            탈퇴하기
          </button>
        </div>
      )}
    </>
  )
}
