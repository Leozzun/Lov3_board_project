import { BrowserRouter, Routes, Route, Navigate, useLocation } from 'react-router-dom'
import { AuthProvider, useAuth } from './contexts/AuthContext'
import Navbar from './components/Navbar'
import Home from './pages/Home'
import Login from './pages/Login'
import Register from './pages/Register'
import Boards from './pages/Boards'
import BoardDetail from './pages/BoardDetail'
import MyPage from './pages/MyPage'
import ComingSoon from './pages/ComingSoon'
import Admin from './pages/Admin'
import Onboarding from './pages/Onboarding'

function PrivateRoute({ children }) {
  const { member } = useAuth()
  return member ? children : <Navigate to="/login" replace />
}

function AdminRoute({ children }) {
  const { isAdmin } = useAuth()
  return isAdmin ? children : <Navigate to="/" replace />
}

// 온보딩 필수 단계(생년월일·성별)가 남은 회원은 온보딩 화면 외에는 갈 수 없음
// (서버는 생년월일 미입력만 쓰기 요청을 403으로 막고, 성별은 과팅 같은 기능에서 확인)
function OnboardingGate({ children }) {
  const { member } = useAuth()
  const location = useLocation()
  if (member?.onboardingSteps?.length > 0 && location.pathname !== '/onboarding') {
    return <Navigate to="/onboarding" replace />
  }
  return children
}

function AppRoutes() {
  return (
    <OnboardingGate>
      <Navbar />
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
        <Route path="/timetable" element={<ComingSoon title="시간표" description="학기별 시간표와 학점 계산기를 준비하고 있어요. 직접 입력, 글 붙여넣기, 시간표 사진으로 넣을 수 있게 만들 거예요." />} />
        <Route path="/boards" element={<Boards />} />
        <Route path="/boards/:boardId" element={<BoardDetail />} />
        <Route path="/meetings" element={<ComingSoon title="과팅·학팅" description="빈 시간이 맞는 다른 과·다른 학교 사람들과 만나는 과팅·학팅을 준비하고 있어요. 학교 인증을 하면 참여할 수 있어요." />} />
        <Route path="/settings" element={<PrivateRoute><MyPage /></PrivateRoute>} />
        <Route path="/mypage" element={<Navigate to="/settings" replace />} />
        <Route path="/places/*" element={<Navigate to="/" replace />} />
        <Route path="/admin" element={<AdminRoute><Admin /></AdminRoute>} />
        <Route path="/onboarding" element={<PrivateRoute><Onboarding /></PrivateRoute>} />
        <Route path="/birth-date" element={<Navigate to="/onboarding" replace />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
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
