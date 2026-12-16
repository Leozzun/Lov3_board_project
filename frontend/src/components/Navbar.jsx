import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../contexts/AuthContext'
import Icon from './Icon'
import Toast, { useToast, usePassedToast } from './ui/Toast'
import AdminSchoolSelect from './AdminSchoolSelect'

// 사용자 메뉴 (UNIV3). 탭을 추가하려면 여기에 한 줄. label: 하단 탭·위쪽 메뉴, topLabel: 넓은 화면 위쪽 메뉴만 다르게 쓸 때
const TABS = [
  { to: '/', label: '홈', icon: 'home', end: true },
  { to: '/timetable', label: '시간표', icon: 'timetable' },
  { to: '/boards', label: '게시판', icon: 'board' },
  { to: '/meetings', label: '미팅', icon: 'meeting' },
  { to: '/mypage', label: '프로필', icon: 'my' },
]
const ADMIN_TAB = { to: '/admin', label: '관리자', icon: 'admin' }

// 모바일 상단 바 (2026-12-15 시안): 탭 첫 화면은 학교 이름 + 검색·프로필(root), 상세는 뒤로 가기 + 제목
// back: 뒤로 가기 버튼과 돌아갈 곳(앞 화면 기록이 없을 때)
const TAB_ROOTS = ['/', '/timetable', '/boards', '/meetings', '/mypage', '/admin']
function screenOf(pathname) {
  if (TAB_ROOTS.includes(pathname)) return { root: true }
  if (/^\/boards\/\d+/.test(pathname)) return { title: '게시글', back: '/boards' }
  if (/^\/meetings\/matches\/\d+/.test(pathname)) return { title: '매칭 결과', back: '/meetings' }
  const titles = {
    '/timetable': { title: '시간표' }, '/boards': { title: '게시판' }, '/meetings': { title: '미팅' },
    '/mypage': { title: '프로필' }, '/admin': { title: '관리자' }, '/onboarding': { title: '시작하기' },
    '/terms': { title: '이용약관', back: '/' }, '/privacy': { title: '개인정보처리방침', back: '/' },
  }
  return titles[pathname] || { title: null }
}

/**
 * 메뉴 (2026-12-09 화면 개편)
 * - 넓은 화면(769px 이상, U6 홈 시안): 한 줄 = UNIV3 / 메뉴 / 검색칸(우리 학교 게시판 검색으로) / 프로필 원형 아이콘. 학교 이름은 홈 제목에
 *   로그아웃은 프로필 화면(MyPage)에만. 로그아웃 후 토스트는 이동할 때 넘긴 state.toast를 여기서 보여줌 (Navbar는 화면이 바뀌어도 남아 있음)
 * - 모바일(768px 이하, 로그인): 앱처럼 위쪽은 화면 제목(필요하면 뒤로 가기), 아래는 아이콘 + 작은 글자 탭. 아이폰 홈 바·노치는 safe-area만큼 띄움
 *   로그아웃은 프로필 화면에 있음
 * - 관리자에게만 "관리자" 탭
 * - 비로그인: 메뉴·하단 탭 없이 로고 + 로그인·가입만 (시작 페이지)
 */
export default function Navbar() {
  const { member, isAdmin } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [toast, showToast] = useToast()

  const tabs = isAdmin ? [...TABS, ADMIN_TAB] : TABS
  const screen = screenOf(location.pathname)

  // 다른 화면이 navigate(..., { state: { toast } })로 넘긴 안내 (예: 프로필 화면 로그아웃, 참여 취소 뒤 미팅 탭) → 3초 토스트 한 번
  usePassedToast(showToast)

  // 글 상세는 보던 목록(BoardDetail이 넣어 둔 state.from)으로, 그 밖에는 앱 안에서 넘어왔으면 진짜 뒤로, 아니면 정해진 화면으로
  const goBack = () => {
    const from = location.state?.from
    if (screen.back === '/boards' && typeof from === 'string' && from.startsWith('/boards')) navigate(from)
    else if (window.history.state?.idx > 0) navigate(-1)
    else navigate(screen.back)
  }

  const appBar = member && (screen.title || screen.root)   // 모바일에서 로고 대신 학교 이름 또는 화면 제목
  const searchTo = isAdmin ? '/boards?scope=ALL' : '/boards?scope=SCHOOL'

  return (
    <>
      {/* 모바일 홈도 다른 탭과 같은 위쪽 바(학교 이름 + 검색·프로필, 2026-12-15 시안) */}
      <nav aria-label="상단 메뉴" className="nav-top ui-bar">
        <div className="container nav-top-inner">
          {/* 모바일 앱 바: 뒤로 가기 + 제목 */}
          {appBar && (
            <div className="nav-mobile-only nav-appbar-title">
              {screen.back && (
                <button type="button" onClick={goBack} className="nav-icon-btn" aria-label="뒤로 가기">
                  <Icon name="back" />
                </button>
              )}
              {/* 탭 첫 화면: 학교 이름만(앞 글자 배지 없음). 학교가 없는 관리자는 UNIV3 */}
              {isAdmin && location.pathname === '/'
                ? <><h1 className="sr-only">UNIV3</h1><AdminSchoolSelect id="nav-admin-school" className="nav-title-select" /></>   // 관리자 홈: 볼 학교 드롭다운 (2026-12-16)
                : <h1>{screen.root ? (member.schoolName || 'UNIV3') : screen.title}</h1>}
            </div>
          )}
          {member && screen.root && (
            <div className="nav-mobile-only nav-appbar-actions">
              <Link to={searchTo} state={{ search: true }} className="nav-icon-btn" aria-label="검색"><Icon name="search" size={22} /></Link>
              <Link to="/mypage" className="nav-icon-btn" aria-label="프로필"><Icon name="person" size={22} /></Link>
            </div>
          )}

          <Link to="/" className={appBar ? 'nav-logo nav-desktop-only' : 'nav-logo'}>UNIV3</Link>

          {/* 넓은 화면: 메뉴 (로그인했을 때만) */}
          {member && (
            <div className="nav-top-menu">
              {tabs.map(t => <NavLink key={t.to} to={t.to} end={t.end} className="nav-top-link">{t.topLabel || t.label}</NavLink>)}
            </div>
          )}

          <div className={member ? 'nav-desktop-only nav-top-actions' : 'nav-top-actions'}>
            {member ? (
              <>
                {/* 검색칸 모양 링크: 우리 학교 게시판 검색창으로 (관리자는 학교가 없어 전체 게시판) */}
                <Link to={searchTo} state={{ search: true }} className="nav-search" aria-label="게시판 검색">
                  <Icon name="search" size={18} /><span>검색</span>
                </Link>
                <Link to="/mypage" className="nav-avatar" aria-label="내 프로필"><Icon name="person" size={20} /></Link>
              </>
            ) : (
              <>
                <Link to="/login" className="btn btn-outline-dark nav-auth-btn">로그인</Link>
                <Link to="/register" className="btn btn-dark nav-auth-btn">회원가입</Link>
              </>
            )}
          </div>
        </div>
      </nav>

      {/* 768px 이하: 아래 고정 탭 (로그인했을 때만) */}
      {member && (
        <nav aria-label="하단 메뉴" className="nav-bottom ui-bar" style={{ gridTemplateColumns: `repeat(${tabs.length}, 1fr)` }}>
          {tabs.map(t => (
            <NavLink key={t.to} to={t.to} end={t.end} className={({ isActive }) => isActive ? 'nav-bottom-tab active' : 'nav-bottom-tab'}>
              <Icon name={t.icon} size={24} />
              <span>{t.label}</span>
            </NavLink>
          ))}
        </nav>
      )}
      <Toast message={toast} />
    </>
  )
}
