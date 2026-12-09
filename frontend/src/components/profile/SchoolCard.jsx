import { useEffect, useState } from 'react'
import { getMySchool, updateMyInfo } from '../../api/axios'
import ProfileSection, { Field, EditActions } from './ProfileSection'
import SchoolVerificationForm from '../school/SchoolVerificationForm'

/**
 * 프로필 탭 학교 인증 카드 (U2)
 * - 인증 전: 학교 인증 폼 (가입 메일이 학교 메일이면 "이 메일로 학교 인증")
 * - 인증 후: 학교·인증일·학과(톱니로 수정), "학교 메일 다시 인증 / 학교 변경" (다른 학교는 30일에 한 번)
 */
export default function SchoolCard({ info, onInfoChange, showToast }) {
  const [school, setSchool] = useState(null)
  const [changing, setChanging] = useState(false)
  const [editing, setEditing] = useState(false)
  const [department, setDepartment] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  const load = () => getMySchool().then(r => setSchool(r.data)).catch(() => {})
  useEffect(() => { load() }, [])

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
      const res = await updateMyInfo({ department })
      onInfoChange({ department: res.data.department })
      setEditing(false)
      showToast('학과를 저장했습니다')
    } catch (err) {
      setError(err.response?.data?.message || '저장에 실패했습니다')
    } finally {
      setSaving(false)
    }
  }

  if (!school) {
    return <ProfileSection title="학교 인증" note="나만 볼 수 있어요" view={<p style={{ fontSize: '13px', color: '#a0a0a0' }}>불러오는 중</p>} />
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
    <ProfileSection title="학교 인증" note="학교 메일 주소는 저장하지 않아요"
      editing={editing} onEdit={changing ? undefined : () => { setDepartment(info.department || ''); setError(''); setEditing(true) }}
      view={<>
        <Field label="학교" value={`${school.schoolName} ✓`} />
        <Field label="인증일" value={verifiedDate} />
        <Field label="학과" value={info.department} />
        {changing ? (
          <div style={{ marginTop: '20px' }}>
            <p style={{ fontSize: '12px', color: '#5a5a5a', lineHeight: 1.7, marginBottom: '12px' }}>
              같은 학교의 다른 메일로는 언제든 다시 인증할 수 있어요.
              {school.nextChangeDate
                ? <> 다른 학교로는 <b>{school.nextChangeDate}</b>부터 바꿀 수 있어요 (30일에 한 번).</>
                : <> 다른 학교로 바꾸면 30일 동안 다시 바꿀 수 없어요. 이전 학교 게시판 글은 남아요.</>}
            </p>
            <SchoolVerificationForm school={school} onVerified={handleVerified} />
            <button type="button" onClick={() => setChanging(false)}
              style={{ background: 'none', border: 'none', padding: 0, marginTop: '12px', fontSize: '12px', color: '#a0a0a0', textDecoration: 'underline', cursor: 'pointer' }}>
              취소
            </button>
          </div>
        ) : (
          <div style={{ marginTop: '16px' }}>
            <button type="button" onClick={() => setChanging(true)} className="btn btn-outline-dark" style={{ fontSize: '12px', padding: '8px 16px' }}>
              학교 메일 다시 인증 · 학교 변경
            </button>
            {school.nextChangeDate && (
              <p style={{ fontSize: '11px', color: '#a0a0a0', marginTop: '6px' }}>다른 학교로는 {school.nextChangeDate}부터 바꿀 수 있어요.</p>
            )}
          </div>
        )}
      </>}
      edit={
        <form onSubmit={handleSaveDepartment}>
          <div className="form-group">
            <label>학과 <span style={{ fontWeight: 400, color: '#a0a0a0' }}>(선택, 비우면 삭제)</span></label>
            <input value={department} onChange={e => setDepartment(e.target.value)} maxLength={30} placeholder="예: 컴퓨터공학과" style={{ marginTop: '6px' }} />
            <p style={{ fontSize: '11px', color: '#a0a0a0', textAlign: 'right', marginTop: '4px' }}>{department.length}/30</p>
          </div>
          <p style={{ fontSize: '12px', color: '#a0a0a0' }}>과팅에서 같은 과 사람과 매칭되지 않게 할 때 써요.</p>
          <EditActions saving={saving} error={error} onCancel={() => setEditing(false)} />
        </form>
      }
    />
  )
}
