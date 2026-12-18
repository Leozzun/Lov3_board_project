import { useEffect, useState } from 'react'
import { getMySchool, updateMyInfo, getCatalogSetting, updateCatalogSetting } from '../../api/axios'
import ProfileSection, { Field, EditActions } from './ProfileSection'
import SchoolVerificationForm from '../school/SchoolVerificationForm'
import { CatalogSwitch } from '../timetable/CatalogNotice'
import DepartmentInput from '../school/DepartmentInput'

/**
 * 프로필 탭 학교 인증 카드 (U2)
 * - 인증 전: 학교 인증 폼 (가입 메일이 학교 메일이면 "이 메일로 학교 인증")
 * - 인증 후: 학교·인증일·학과(톱니로 수정), 내 과목을 과목 목록에 쓰지 않기(U4-6, 못 불러오면 안 보임), "학교 메일 다시 인증 / 학교 변경" (다른 학교는 30일에 한 번)
 */
export default function SchoolCard({ info, onInfoChange, showToast }) {
  const [school, setSchool] = useState(null)
  const [changing, setChanging] = useState(false)
  const [editing, setEditing] = useState(false)
  const [department, setDepartment] = useState({ name: '', departmentId: null })
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  const [catalog, setCatalog] = useState(null)       // { noticeSeen, excluded }
  const [savingCatalog, setSavingCatalog] = useState(false)

  const load = () => getMySchool().then(r => setSchool(r.data)).catch(() => {})
  useEffect(() => { load() }, [])
  useEffect(() => { if (school?.schoolId) getCatalogSetting().then(r => setCatalog(r.data)).catch(() => {}) }, [school?.schoolId])

  const saveExcluded = async (excluded) => {
    setSavingCatalog(true)
    try {
      setCatalog((await updateCatalogSetting(excluded)).data)
      showToast(excluded ? '내 과목을 과목 목록에 쓰지 않아요' : '내 과목을 과목 목록에 써요')
    } catch (err) {
      showToast(err.response?.data?.message || '바꾸지 못했어요. 다시 시도해 주세요.')
    } finally {
      setSavingCatalog(false)
    }
  }

  const handleVerified = (data) => {
    setSchool(data)
    setChanging(false)
    onInfoChange({ schoolId: data.schoolId, schoolName: data.schoolName, schoolVerified: true })
    showToast(`${data.schoolName} 인증을 마쳤어요`)
  }

  const handleSaveDepartment = async (e) => {
    e.preventDefault()
    setSaving(true)
    setError('')
    try {
      const res = await updateMyInfo({ department: department.name, departmentId: department.departmentId })
      onInfoChange({ department: res.data.department, departmentId: res.data.departmentId })
      setEditing(false)
      showToast('학과를 저장했습니다')
    } catch (err) {
      setError(err.response?.data?.message || '저장에 실패했습니다')
    } finally {
      setSaving(false)
    }
  }

  if (!school) {
    return <ProfileSection title="학교 인증" note="나만 볼 수 있어요" view={<p style={{ fontSize: '13px', color: 'var(--c-sub2)' }}>불러오는 중</p>} />
  }

  // 인증 전
  if (!school.schoolId) {
    return (
      <ProfileSection title="학교 인증" note="인증하면 글쓰기·우리 학교 게시판·과팅이 열려요"
        view={<SchoolVerificationForm school={school} onVerified={handleVerified} />} />
    )
  }

  const verifiedDate = school.verifiedDate?.slice(0, 10)
  return (
    <ProfileSection title="학교 인증" note="가입 메일은 로그인 계정 확인·안내 메일에만 쓰고 다른 회원에게 보이지 않아요. 인증에 쓴 메일은 해시로만 남겨요"
      editing={editing} onEdit={changing ? undefined : () => { setDepartment({ name: info.department || '', departmentId: info.departmentId ?? null }); setError(''); setEditing(true) }}
      view={<>
        <Field label="학교" value={`${school.schoolName} ✓`} />
        <Field label="인증일" value={verifiedDate} />
        <Field label="학과" value={info.department} />
        {catalog && <CatalogSwitch excluded={catalog.excluded} onChange={saveExcluded} busy={savingCatalog} />}
        {changing ? (
          <div style={{ marginTop: '20px' }}>
            <p style={{ fontSize: '12px', color: 'var(--c-sub2)', lineHeight: 1.7, marginBottom: '12px' }}>
              같은 학교의 다른 메일로는 언제든 다시 인증할 수 있어요.
              {school.nextChangeDate
                ? <> 다른 학교로는 <b>{school.nextChangeDate}</b>부터 바꿀 수 있어요 (30일에 한 번).</>
                : <> 다른 학교로 바꾸면 30일 동안 다시 바꿀 수 없어요. 이전 학교 게시판 글은 남아요.</>}
            </p>
            <SchoolVerificationForm school={school} onVerified={handleVerified} />
            <button type="button" onClick={() => setChanging(false)}
              className="ui-btn quiet sm" style={{ marginTop: '12px' }}>
              취소
            </button>
          </div>
        ) : (
          <div style={{ marginTop: '16px' }}>
            <button type="button" onClick={() => setChanging(true)} className="ui-btn soft sm">
              학교 메일 다시 인증 · 학교 변경
            </button>
            {school.nextChangeDate && (
              <p style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', marginTop: '6px' }}>다른 학교로는 {school.nextChangeDate}부터 바꿀 수 있어요.</p>
            )}
          </div>
        )}
      </>}
      edit={
        <form onSubmit={handleSaveDepartment}>
          <div className="form-group">
            <label htmlFor="school-department">학과 <span style={{ fontWeight: 400, color: 'var(--c-sub2)' }}>(선택, 비우면 삭제)</span></label>
            <div style={{ marginTop: '6px' }}>
              <DepartmentInput id="school-department" value={department} onChange={setDepartment} />
            </div>
            <p style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', textAlign: 'right', marginTop: '4px' }}>{department.name.length}/50</p>
          </div>
          <p style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>과팅에서 같은 과 사람과 매칭되지 않게 하고, 우리 과 과목 목록에 쓰여요.</p>
          <EditActions saving={saving} error={error} onCancel={() => setEditing(false)} />
        </form>
      }
    />
  )
}
