import { createContext, useContext, useState, useCallback, useEffect } from 'react'
import { login as loginApi, getMyInfo } from '../api/axios'
import { clearAdminView } from '../utils/adminView'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [member, setMember] = useState(() => {
    const saved = localStorage.getItem('member')
    return saved ? JSON.parse(saved) : null
  })

  const login = useCallback(async (username, password) => {
    const { token, member: memberData } = await loginApi(username, password)
    localStorage.setItem('token', token)
    localStorage.setItem('member', JSON.stringify(memberData))
    setMember(memberData)
    return memberData
  }, [])

  const logout = useCallback(() => {
    localStorage.removeItem('token')
    localStorage.removeItem('member')
    localStorage.removeItem('devAdminToken')     // dev "이 계정으로 보기" 정리 (U5-2)
    localStorage.removeItem('devAdminMember')
    clearAdminView()                             // 관리자 "볼 학교" (2026-12-16)
    setMember(null)
  }, [])

  // 로그인 정보 일부 갱신 (예: 온보딩 단계 저장 후 onboardingSteps·name)
  const updateMember = useCallback((changes) => {
    setMember(prev => {
      const next = { ...prev, ...changes }
      localStorage.setItem('member', JSON.stringify(next))
      return next
    })
  }, [])

  // U2 전에 로그인해서 저장된 로그인 정보에는 학교 인증 여부가 없음 → 한 번 받아서 채움
  const needsSchool = member != null && member.schoolVerified === undefined
  useEffect(() => {
    if (!needsSchool) return
    getMyInfo().then(r => updateMember({ schoolVerified: r.data.schoolVerified, schoolName: r.data.schoolName })).catch(() => {})
  }, [needsSchool, updateMember])

  const isAdmin = member?.role === 'ROLE_ADMIN'

  return (
    <AuthContext.Provider value={{ member, login, logout, updateMember, isAdmin }}>
      {children}
    </AuthContext.Provider>
  )
}

export const useAuth = () => useContext(AuthContext)
