import { BrowserRouter, Routes, Route, Navigate, useLocation } from 'react-router-dom'
import { AuthProvider, useAuth } from './contexts/AuthContext'
import Navbar from './components/Navbar'
import Home from './pages/Home'
import Login from './pages/Login'
import Register from './pages/Register'
import Places from './pages/Places'
import Boards from './pages/Boards'
import BoardDetail from './pages/BoardDetail'
import MyPage from './pages/MyPage'
import Admin from './pages/Admin'
import BirthDate from './pages/BirthDate'

function PrivateRoute({ children }) {
  const { member } = useAuth()
  return member ? children : <Navigate to="/login" replace />
}

function AdminRoute({ children }) {
  const { isAdmin } = useAuth()
  return isAdmin ? children : <Navigate to="/" replace />
}

// 생년월일을 입력하지 않은 기존 회원은 입력 화면 외에는 갈 수 없음 (서버도 쓰기 요청을 403으로 막음)
function BirthDateGate({ children }) {
  const { member } = useAuth()
  const location = useLocation()
  if (member?.birthDateRequired && location.pathname !== '/birth-date') {
    return <Navigate to="/birth-date" replace />
  }
  return children
}

function AppRoutes() {
  return (
    <BirthDateGate>
      <Navbar />
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
        <Route path="/places" element={<Places />} />
        <Route path="/boards" element={<Boards />} />
        <Route path="/boards/:boardId" element={<BoardDetail />} />
        <Route path="/mypage" element={<PrivateRoute><MyPage /></PrivateRoute>} />
        <Route path="/admin" element={<AdminRoute><Admin /></AdminRoute>} />
        <Route path="/birth-date" element={<PrivateRoute><BirthDate /></PrivateRoute>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BirthDateGate>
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
