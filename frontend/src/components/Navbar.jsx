import { Link, NavLink, useNavigate } from 'react-router-dom'
import { useAuth } from '../contexts/AuthContext'
import { useState } from 'react'

// 사용자 메뉴 (UNIV3). 탭을 추가하려면 여기에 한 줄
const TABS = [
  { to: '/', label: '홈', end: true },
  { to: '/timetable', label: '시간표' },
  { to: '/boards', label: '게시판' },
  { to: '/meetings', label: '과팅·학팅' },
  { to: '/mypage', label: '마이페이지' },
]

/**
 * 메뉴 (2026-12-09 결정)
 * - 넓은 화면: 위쪽 가로 바에 로고 + 메뉴 + 로그인/로그아웃
 * - 768px 이하: 위쪽은 로고 + 로그인/로그아웃만, 메뉴는 화면 아래 고정 탭
 * - 관리자에게만 "관리자" 탭
 * - 비로그인: 메뉴·하단 탭 없이 로고 + 로그인·가입만 (시작 페이지)
 */
export default function Navbar() {
  const { member, logout, isAdmin } = useAuth()
  const navigate = useNavigate()
  const [toast, setToast] = useState('')

  const tabs = isAdmin ? [...TABS, { to: '/admin', label: '관리자' }] : TABS

  const handleLogout = () => {
    logout()
    navigate('/')
    setToast('로그아웃 되었습니다')
    setTimeout(() => setToast(''), 3000)
  }

  const topLink = ({ isActive }) => ({
    fontSize: '14px', fontWeight: isActive ? 700 : 500, color: '#0a0a0a',
    opacity: isActive ? 1 : 0.55, padding: '8px 0',
    borderBottom: isActive ? '2px solid #0a0a0a' : '2px solid transparent',
  })

  return (
    <>
      <nav aria-label="상단 메뉴" style={{
        position: 'fixed', top: 0, left: 0, right: 0, zIndex: 100, height: '64px',
        display: 'flex', alignItems: 'center',
        background: 'rgba(255,255,255,0.97)', borderBottom: '1px solid #e8e8e8', backdropFilter: 'blur(12px)',
      }}>
        <div className="container" style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', width: '100%', gap: '24px' }}>
          <Link to="/" style={{ fontSize: '20px', fontWeight: '800', letterSpacing: '4px', color: '#0a0a0a' }}>
            UNIV3
          </Link>

          {/* 넓은 화면: 메뉴 (로그인했을 때만) */}
          {member && (
            <div className="nav-top-menu" style={{ display: 'flex', alignItems: 'center', gap: '28px', flex: 1, justifyContent: 'center' }}>
              {tabs.map(t => <NavLink key={t.to} to={t.to} end={t.end} style={topLink}>{t.label}</NavLink>)}
            </div>
          )}

          <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
            {member ? (
              <button onClick={handleLogout} className="btn btn-outline-dark" style={{ padding: '8px 16px', fontSize: '12px' }}>
                로그아웃
              </button>
            ) : (
              <>
                <Link to="/login" style={{ fontSize: '13px', fontWeight: 600, opacity: 0.7 }}>로그인</Link>
                <Link to="/register" className="btn btn-dark" style={{ padding: '8px 16px', fontSize: '12px' }}>회원가입</Link>
              </>
            )}
          </div>
        </div>
      </nav>

      {/* 768px 이하: 아래 고정 탭 (로그인했을 때만) */}
      {member && (
        <nav aria-label="하단 메뉴" className="nav-bottom" style={{ gridTemplateColumns: `repeat(${tabs.length}, 1fr)` }}>
          {tabs.map(t => (
            <NavLink key={t.to} to={t.to} end={t.end} className={({ isActive }) => isActive ? 'nav-bottom-tab active' : 'nav-bottom-tab'}>
              {t.label}
            </NavLink>
          ))}
        </nav>
      )}
      {toast && <div className="toast">{toast}</div>}
    </>
  )
}
