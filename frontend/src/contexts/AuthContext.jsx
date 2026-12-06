import { createContext, useContext, useState, useCallback } from 'react'
import { login as loginApi } from '../api/axios'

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
    setMember(null)
  }, [])

  // 로그인 정보 일부 갱신 (예: 생년월일 입력 후 birthDateRequired 해제)
  const updateMember = useCallback((changes) => {
    setMember(prev => {
      const next = { ...prev, ...changes }
      localStorage.setItem('member', JSON.stringify(next))
      return next
    })
  }, [])

  const isAdmin = member?.role === 'ROLE_ADMIN'

  return (
    <AuthContext.Provider value={{ member, login, logout, updateMember, isAdmin }}>
      {children}
    </AuthContext.Provider>
  )
}

export const useAuth = () => useContext(AuthContext)
