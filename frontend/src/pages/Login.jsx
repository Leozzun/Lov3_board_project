import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../contexts/AuthContext'

export default function Login() {
  const [form, setForm] = useState({ username: '', password: '' })
  // 다른 화면에서 401로 로그아웃되어 온 경우 그 이유를 한 번 보여줌 (예: 이용 정지)
  const [error, setError] = useState(() => {
    try {
      const message = sessionStorage.getItem('authMessage')
      sessionStorage.removeItem('authMessage')
      return message || ''
    } catch {
      return ''
    }
  })
  const [loading, setLoading] = useState(false)
  const { login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  // 로그인이 필요한 화면에서 넘어왔으면 로그인 후 그 주소로 (App의 PrivateRoute가 state.from에 담음)
  const from = typeof location.state?.from === 'string' && location.state.from.startsWith('/') ? location.state.from : '/'

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      await login(form.username, form.password)
      navigate(from, { replace: true })
    } catch (err) {
      setError(err.response?.data?.message || '아이디 또는 비밀번호가 올바르지 않습니다.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="auth-layout" style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', minHeight: '100vh' }}>
      {/* Left panel — dark */}
      <div className="auth-layout-left ui-card-dark" style={{
        display: 'flex',
        flexDirection: 'column',
        justifyContent: 'space-between',
        padding: '48px',
      }}>
        <span aria-hidden="true" />   {/* 로고는 위쪽 헤더에 있음 */}
        <div>
          <p style={{ fontSize: 'var(--fs-13)', fontWeight: 'var(--fw-strong)', letterSpacing: '3px', opacity: 0.6, marginBottom: '16px' }}>
            UNIV3
          </p>
          <h1 style={{ fontSize: 'clamp(32px, 3.6vw, 44px)', fontWeight: 'var(--fw-title)', color: 'var(--c-white)', letterSpacing: '-1px', lineHeight: 1.15 }}>
            다시 만나서<br />반가워요
          </h1>
        </div>
        <p style={{ fontSize: 'var(--fs-12)', color: 'rgba(255,255,255,0.5)', letterSpacing: '0.5px' }}>
          © 2026 UNIV3
        </p>
      </div>

      {/* Right panel — form */}
      <div className="auth-layout-right" style={{
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: '0',
      }}>
        <div className="ui-card auth-card">
          <h2 style={{ fontSize: 'var(--fs-22)', fontWeight: 'var(--fw-title)', letterSpacing: '-0.4px', marginBottom: '6px' }}>로그인</h2>
          <p className="ui-meta" style={{ fontSize: 'var(--fs-14)', marginBottom: '28px' }}>
            계정이 없으신가요?{' '}
            <Link to="/register" style={{ color: 'var(--c-text)', fontWeight: 'var(--fw-strong)', textDecoration: 'underline', textUnderlineOffset: '3px' }}>회원가입</Link>
          </p>

          <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '18px' }}>
            <div className="form-group">
              <label htmlFor="login-id">아이디</label>
              <input
                id="login-id"
                type="text"
                autoComplete="username"
                placeholder="아이디 입력"
                value={form.username}
                onChange={e => setForm(p => ({ ...p, username: e.target.value }))}
                required
              />
            </div>
            <div className="form-group">
              <label htmlFor="login-pwd">비밀번호</label>
              <input
                id="login-pwd"
                type="password"
                autoComplete="current-password"
                placeholder="비밀번호 입력"
                value={form.password}
                onChange={e => setForm(p => ({ ...p, password: e.target.value }))}
                required
              />
            </div>

            {error && (
              <p role="alert" className="ui-error">{error}</p>
            )}

            <button type="submit" className="ui-btn primary lg" disabled={loading} style={{ marginTop: '6px' }}>
              {loading ? '로그인 중...' : '로그인'}
            </button>
          </form>
        </div>
      </div>
    </div>
  )
}
