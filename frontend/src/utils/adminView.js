import { useCallback, useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { adminGetSchools } from '../api/axios'

/**
 * 관리자 "볼 학교" (2026-12-16): 홈·게시판·미팅에서 같은 학교를 이어서 봄
 * - 저장: localStorage adminViewSchoolId (로그아웃 때 AuthContext가 지움)
 * - 주소의 ?schoolId가 있으면 그게 먼저 (저장값도 그걸로 바꿈)
 * - 없는 학교·사용 안 하는 학교는 서버가 "안 고름"으로 처리 → 화면은 고르기 전 상태
 */
const KEY = 'adminViewSchoolId'
const EVENT = 'adminviewschool'

const toId = (v) => { const n = Number(v); return Number.isInteger(n) && n > 0 ? n : null }

export const readAdminViewSchoolId = () => toId(localStorage.getItem(KEY))

export function saveAdminViewSchoolId(id) {
  if (id) localStorage.setItem(KEY, String(id))
  else localStorage.removeItem(KEY)
  window.dispatchEvent(new Event(EVENT))
}

let schoolsPromise = null
export function clearAdminView() {
  localStorage.removeItem(KEY)
  schoolsPromise = null
}

// 사용 중인 학교 목록 (한 번만 불러서 홈·위쪽 바·게시판이 같이 씀)
export function loadAdminSchools() {
  if (!schoolsPromise) {
    schoolsPromise = adminGetSchools()
      .then(r => r.data.filter(s => s.active).map(s => ({ schoolId: s.schoolId, schoolName: s.schoolName })))
      .catch(e => { schoolsPromise = null; throw e })
  }
  return schoolsPromise
}

// [볼 학교 id(없으면 null), 바꾸기]. enabled가 false(관리자 아님)면 항상 null
export function useAdminViewSchool(enabled) {
  const [searchParams, setSearchParams] = useSearchParams()
  const urlId = enabled ? toId(searchParams.get('schoolId')) : null
  const [stored, setStored] = useState(() => (enabled ? readAdminViewSchoolId() : null))

  useEffect(() => {
    if (!enabled) return undefined
    const on = () => setStored(readAdminViewSchoolId())
    on()
    window.addEventListener(EVENT, on)
    window.addEventListener('storage', on)
    return () => { window.removeEventListener(EVENT, on); window.removeEventListener('storage', on) }
  }, [enabled])

  useEffect(() => { if (urlId) saveAdminViewSchoolId(urlId) }, [urlId])   // 주소가 먼저

  const change = useCallback((id) => {
    saveAdminViewSchoolId(id)
    if (searchParams.has('schoolId')) {
      const next = new URLSearchParams(searchParams)
      if (id) next.set('schoolId', String(id)); else next.delete('schoolId')
      setSearchParams(next, { replace: true })
    }
  }, [searchParams, setSearchParams])

  return [enabled ? (urlId || stored) : null, change]
}

export function useAdminSchools(enabled) {
  const [schools, setSchools] = useState([])
  useEffect(() => {
    if (!enabled) return undefined
    let alive = true
    loadAdminSchools().then(list => { if (alive) setSchools(list) }).catch(() => {})
    return () => { alive = false }
  }, [enabled])
  return schools
}
