import { BrowserRouter, Routes, Route, Navigate, useLocation } from 'react-router-dom'
import { AuthProvider, useAuth } from './contexts/AuthContext'
import Navbar from './components/Navbar'
import Home from './pages/Home'
import Login from './pages/Login'
import Register from './pages/Register'
import Boards from './pages/Boards'
import BoardDetail from './pages/BoardDetail'
import MyPage from './pages/MyPage'
import Landing from './pages/Landing'
import { Terms, Privacy } from './pages/Policy'
import Admin from './pages/Admin'
import Onboarding from './pages/Onboarding'
import Meetings from './pages/Meetings'
import MeetingMatch from './pages/MeetingMatch'
import DevSwitchBanner from './components/admin/DevSwitchBanner'
import MatchGuide from './components/meeting/MatchGuide'
import Timetable from './pages/Timetable'
import SchoolRequired from './pages/SchoolRequired'

// 로그인 필요: 비로그인이면 로그인 화면으로, 로그인하면 원래 가려던 주소로 돌아옴 (Login이 state.from 사용)
function PrivateRoute({ children }) {
  const { member } = useAuth()
  const location = useLocation()
  return member ? children : <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
}

// 홈: 비로그인은 시작 페이지, 로그인은 홈 (U1 임시 홈, U6에서 진짜 홈)
function HomeOrLanding() {
  const { member } = useAuth()
  return member ? <Home /> : <Landing />
}

function AdminRoute({ children }) {
  const { isAdmin } = useAuth()
  return isAdmin ? children : <Navigate to="/" replace />
}

// 온보딩 필수 단계(닉네임·성별)가 남은 회원은 온보딩 화면 외에는 갈 수 없음
// (서버는 닉네임 미입력만 쓰기 요청을 403으로 막고, 성별은 과팅 같은 기능에서 확인)
function OnboardingGate({ children }) {
  const { member } = useAuth()
  const location = useLocation()
  if (member?.onboardingSteps?.length > 0 && location.pathname !== '/onboarding') {
    return <Navigate to="/onboarding" replace />
  }
  return children
}

// 학교 인증 전 계정(학교 메일로만 가입하기 전에 만든 계정, 관리자 제외)은 학교 인증 화면만 (서버도 다른 API는 403)
// 온보딩 필수 단계가 남았으면 그것부터 (OnboardingGate)
function SchoolGate({ children }) {
  const { member, isAdmin } = useAuth()
  const location = useLocation()
  const onboarding = member?.onboardingSteps?.length > 0
  if (member && !isAdmin && member.schoolVerified === false && !onboarding && !['/terms', '/privacy'].includes(location.pathname)) {
    return <SchoolRequired />
  }
  return children
}

function AppRoutes() {
  return (
    <OnboardingGate>
      <SchoolGate>
        <Navbar />
        <DevSwitchBanner />
        <MatchGuide />
        <Routes>
          <Route path="/" element={<HomeOrLanding />} />
          <Route path="/terms" element={<Terms />} />
          <Route path="/privacy" element={<Privacy />} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="/timetable" element={<PrivateRoute><Timetable /></PrivateRoute>} />
          <Route path="/boards" element={<PrivateRoute><Boards /></PrivateRoute>} />
          <Route path="/boards/:boardId" element={<PrivateRoute><BoardDetail /></PrivateRoute>} />
          <Route path="/meetings" element={<PrivateRoute><Meetings /></PrivateRoute>} />
          <Route path="/meetings/matches/:matchId" element={<PrivateRoute><MeetingMatch /></PrivateRoute>} />
          <Route path="/mypage" element={<PrivateRoute><MyPage /></PrivateRoute>} />
          <Route path="/settings" element={<Navigate to="/mypage" replace />} />
          <Route path="/places/*" element={<Navigate to="/" replace />} />
          <Route path="/admin" element={<AdminRoute><Admin /></AdminRoute>} />
          <Route path="/onboarding" element={<PrivateRoute><Onboarding /></PrivateRoute>} />
          <Route path="/birth-date" element={<Navigate to="/onboarding" replace />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </SchoolGate>
    </OnboardingGate>
  )
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </AuthProvider>
  )
}
