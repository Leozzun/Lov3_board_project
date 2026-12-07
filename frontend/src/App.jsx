import { BrowserRouter, Routes, Route, Navigate, useLocation } from 'react-router-dom'
import { AuthProvider, useAuth } from './contexts/AuthContext'
import Navbar from './components/Navbar'
import Home from './pages/Home'
import Login from './pages/Login'
import Register from './pages/Register'
import Places from './pages/Places'
import PlaceDetail from './pages/PlaceDetail'
import Boards from './pages/Boards'
import BoardDetail from './pages/BoardDetail'
import MyPage from './pages/MyPage'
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

// 온보딩 필수 단계(생년월일·성별·활동 지역)가 남은 회원은 온보딩 화면 외에는 갈 수 없음
// (서버는 생년월일 미입력만 쓰기 요청을 403으로 막고, 성별·지역은 기능별로 확인)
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
        <Route path="/places" element={<Places />} />
        <Route path="/places/:placeId" element={<PlaceDetail />} />
        <Route path="/boards" element={<Boards />} />
        <Route path="/boards/:boardId" element={<BoardDetail />} />
        <Route path="/mypage" element={<PrivateRoute><MyPage /></PrivateRoute>} />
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
