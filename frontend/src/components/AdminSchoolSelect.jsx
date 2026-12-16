import { useAdminSchools, useAdminViewSchool } from '../utils/adminView'

// 관리자 "볼 학교" 드롭다운 (2026-12-16): 홈 제목(PC)·모바일 위쪽 바. 고르면 모든 화면이 같은 학교를 봄
export default function AdminSchoolSelect({ id, className, emptyLabel = '학교 고르기' }) {
  const [schoolId, setSchoolId] = useAdminViewSchool(true)
  const schools = useAdminSchools(true)
  const value = schoolId && schools.some(s => s.schoolId === schoolId) ? schoolId : ''
  return (
    <>
      <label htmlFor={id} className="sr-only">볼 학교</label>
      <select id={id} className={className} value={value} onChange={e => setSchoolId(e.target.value ? Number(e.target.value) : null)}>
        <option value="">{emptyLabel}</option>
        {schools.map(s => <option key={s.schoolId} value={s.schoolId}>{s.schoolName}</option>)}
      </select>
    </>
  )
}
