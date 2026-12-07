import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { enterBirthDate, enterGender, updateMyRegions, withdrawMyAccount, getMyInfo, updateMyInfo, saveMyTags, saveMyPhotos } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import RegionSelector from '../components/RegionSelector'
import TagSelector from '../components/TagSelector'
import PhotoGrid from '../components/profile/PhotoGrid'

/**
 * 가입 후 온보딩
 * - 필수 단계: 서버가 알려준 남은 단계(member.onboardingSteps)만 순서대로 (생년월일 → 성별 → 활동 지역)
 *   필수 단계를 마치기 전에는 다른 화면으로 갈 수 없음 (App.jsx의 OnboardingGate)
 * - 선택 단계: 필수 단계 뒤에 "나중에 하기"와 함께 나옴 (한 줄 메시지 → 취향 태그 → 사진)
 */

const SUSPENDED_MESSAGE = '이용이 정지된 계정이에요. 관리자에게 문의해 주세요.'

// 선택 단계: { key, title, Component } — Component는 onDone()을 받아 저장 후 호출
// (아래 함수 선언은 호이스팅되므로 여기서 참조 가능)
const OPTIONAL_STEPS = [
  { key: 'HEADLINE', title: '한 줄 메시지를 적어 주세요', Component: HeadlineStep },
  { key: 'TAGS', title: '취향 태그를 골라 주세요', Component: TagsStep },
  { key: 'PHOTOS', title: '사진을 올려 주세요', Component: PhotosStep },
]

const STEP_TITLES = { BIRTH_DATE: '생년월일', GENDER: '성별', REGION: '활동 지역' }

// "2008-03-05" → "2008년 3월 5일"
function toKoreanDate(value) {
  const [year, month, day] = value.split('-').map(Number)
  return `${year}년 ${month}월 ${day}일`
}

const errorText = { fontSize: '13px', color: '#c8102e' }

// ---------- 필수 단계 ----------

function BirthDateStep({ onDone, onSuspended }) {
  const [birthDate, setBirthDate] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!birthDate) { setError('생년월일을 입력해 주세요.'); return }
    // 확인창에는 날짜와 "바꿀 수 없음"만 안내 (나이·정지 조건은 알려주지 않음)
    if (!window.confirm(`생년월일을 ${toKoreanDate(birthDate)}로 저장할까요?\n저장 후에는 바꿀 수 없어요.`)) return
    setError('')
    setSaving(true)
    try {
      const res = await enterBirthDate(birthDate)
      if (res.data.status === 'SUSPENDED') { onSuspended(); return }
      onDone(res.data)
    } catch (err) {
      setError(err.response?.data?.message || '저장에 실패했어요.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate style={{ display: 'flex', flexDirection: 'column', gap: '24px' }}>
      <p style={{ fontSize: '14px', color: '#5a5a5a', lineHeight: 1.7 }}>
        LOV3는 만 19세 이상만 이용할 수 있어요. <b>저장 후에는 바꿀 수 없어요.</b>
      </p>
      <div className="form-group">
        <label>생년월일</label>
        <input type="date" value={birthDate} onChange={e => setBirthDate(e.target.value)} min="1900-01-01" />
      </div>
      {error && <p role="alert" style={errorText}>{error}</p>}
      <button type="submit" className="btn btn-dark" disabled={saving} style={{ fontSize: '12px', alignSelf: 'flex-start' }}>
        {saving ? '저장 중...' : '저장'}
      </button>
    </form>
  )
}

function GenderStep({ onDone }) {
  const [gender, setGender] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!gender) { setError('성별을 선택해 주세요.'); return }
    const label = gender === 'MALE' ? '남성' : '여성'
    if (!window.confirm(`${label}으로 저장할까요?\n저장 후에는 바꿀 수 없어요.`)) return
    setError('')
    setSaving(true)
    try {
      const res = await enterGender(gender)
      onDone(res.data)
    } catch (err) {
      setError(err.response?.data?.message || '저장에 실패했어요.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate style={{ display: 'flex', flexDirection: 'column', gap: '24px' }}>
      <p style={{ fontSize: '14px', color: '#5a5a5a', lineHeight: 1.7 }}>
        코스 매칭은 남녀 기준으로 이뤄져요. <b>저장 후에는 바꿀 수 없어요.</b>
      </p>
      <div style={{ display: 'flex', gap: '24px' }}>
        {[{ value: 'MALE', label: '남성' }, { value: 'FEMALE', label: '여성' }].map(({ value, label }) => (
          <label key={value} style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '15px', cursor: 'pointer' }}>
            <input type="radio" name="gender" value={value} checked={gender === value} onChange={e => setGender(e.target.value)} />
            {label}
          </label>
        ))}
      </div>
      {error && <p role="alert" style={errorText}>{error}</p>}
      <button type="submit" className="btn btn-dark" disabled={saving} style={{ fontSize: '12px', alignSelf: 'flex-start' }}>
        {saving ? '저장 중...' : '저장'}
      </button>
    </form>
  )
}

function RegionStep({ onDone }) {
  const [regionIds, setRegionIds] = useState([])
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (regionIds.length < 1) { setError('활동 지역을 1~3개 선택해 주세요.'); return }
    setError('')
    setSaving(true)
    try {
      const res = await updateMyRegions(regionIds)
      onDone(res.data)
    } catch (err) {
      setError(err.response?.data?.message || '저장에 실패했어요.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate style={{ display: 'flex', flexDirection: 'column', gap: '24px' }}>
      <p style={{ fontSize: '14px', color: '#5a5a5a', lineHeight: 1.7 }}>
        주로 만나는 지역을 골라 주세요. 피드와 코스 추천의 기준이 돼요. 나중에 MyPage에서 바꿀 수 있어요.
      </p>
      <RegionSelector value={regionIds} onChange={setRegionIds} />
      {error && <p role="alert" style={errorText}>{error}</p>}
      <button type="submit" className="btn btn-dark" disabled={saving} style={{ fontSize: '12px', alignSelf: 'flex-start' }}>
        {saving ? '저장 중...' : '저장'}
      </button>
    </form>
  )
}

const REQUIRED_STEP_COMPONENTS = { BIRTH_DATE: BirthDateStep, GENDER: GenderStep, REGION: RegionStep }

// ---------- 선택 단계 ----------

function HeadlineStep({ onDone }) {
  const [headline, setHeadline] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    setSaving(true)
    setError('')
    try {
      await updateMyInfo({ headline })
      onDone()
    } catch (err) {
      setError(err.response?.data?.message || '저장하지 못했어요.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit}>
      <p style={{ fontSize: '13px', color: '#5a5a5a', marginBottom: '12px' }}>프로필에서 모두에게 보여요. 연락처는 적을 수 없어요.</p>
      <input value={headline} onChange={e => setHeadline(e.target.value)} maxLength={40} required placeholder="예: 주말엔 전시 보러 가요" aria-label="한 줄 메시지" />
      <p style={{ fontSize: '11px', color: '#a0a0a0', textAlign: 'right', marginTop: '4px' }}>{headline.length}/40</p>
      {error && <p role="alert" style={{ ...errorText, marginTop: '8px' }}>{error}</p>}
      <button type="submit" className="btn btn-dark" disabled={saving} style={{ fontSize: '12px', marginTop: '16px' }}>
        {saving ? '저장 중...' : '다음'}
      </button>
    </form>
  )
}

function TagsStep({ onDone }) {
  const [tagIds, setTagIds] = useState([])
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (tagIds.length === 0) { setError('태그를 1개 이상 골라 주세요.'); return }
    setSaving(true)
    setError('')
    try {
      await saveMyTags(tagIds)
      onDone()
    } catch (err) {
      setError(err.response?.data?.message || '저장하지 못했어요.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit}>
      <p style={{ fontSize: '13px', color: '#5a5a5a', marginBottom: '12px' }}>최대 5개. 로그인한 사람에게 보이고, 코스 추천과 그룹 조합에 쓰여요.</p>
      <TagSelector value={tagIds} onChange={setTagIds} disabled={saving} />
      {error && <p role="alert" style={{ ...errorText, marginTop: '8px' }}>{error}</p>}
      <button type="submit" className="btn btn-dark" disabled={saving} style={{ fontSize: '12px', marginTop: '16px' }}>
        {saving ? '저장 중...' : '다음'}
      </button>
    </form>
  )
}

// 사진은 누를 때마다 바로 저장되므로 "다음"은 저장 없이 넘어감
function PhotosStep({ onDone }) {
  const [photos, setPhotos] = useState(null)
  const [message, setMessage] = useState('')

  useEffect(() => {
    getMyInfo().then(r => setPhotos(r.data.photos || [])).catch(() => setMessage('사진 정보를 불러오지 못했어요.'))
  }, [])

  const handleSave = async (keys) => {
    const res = await saveMyPhotos(keys)
    setPhotos(res.data.photos || [])
  }

  if (!photos) return <p style={{ fontSize: '13px', color: '#a0a0a0' }}>{message || '불러오는 중'}</p>

  return (
    <div>
      <p style={{ fontSize: '13px', color: '#5a5a5a', marginBottom: '12px' }}>최대 6장, 첫 번째 사진이 대표 사진이에요. 로그인한 사람에게 보여요.</p>
      <PhotoGrid photos={photos} onSave={handleSave} showToast={setMessage} />
      {message && <p role="status" style={{ fontSize: '13px', color: '#5a5a5a', marginTop: '8px' }}>{message}</p>}
      <button type="button" onClick={onDone} className="btn btn-dark" style={{ fontSize: '12px', marginTop: '16px' }}>
        {photos.length > 0 ? '완료' : '다음'}
      </button>
    </div>
  )
}

// ---------- 화면 ----------

export default function Onboarding() {
  const { member, updateMember, logout } = useAuth()
  const navigate = useNavigate()
  const [suspended, setSuspended] = useState(false)
  const [optionalIndex, setOptionalIndex] = useState(0)
  // 처음 들어왔을 때의 필수 단계 수 (진행 표시용)
  const [totalRequired] = useState(() => member?.onboardingSteps?.length || 0)

  // 탈퇴하려는 사람에게는 다른 단계를 요구하지 않음 (서버도 탈퇴 요청은 허용)
  const [withdrawOpen, setWithdrawOpen] = useState(false)
  const [withdrawPwd, setWithdrawPwd] = useState('')
  const [withdrawError, setWithdrawError] = useState('')

  const remaining = member?.onboardingSteps || []
  const currentRequired = remaining[0]
  const currentOptional = !currentRequired ? OPTIONAL_STEPS[optionalIndex] : null

  // 필수 단계 저장 후: 서버가 준 남은 단계로 갱신 → 다 끝나고 선택 단계도 없으면 홈으로
  const handleRequiredDone = (memberRes) => {
    updateMember({ onboardingSteps: memberRes.onboardingSteps })
    if (memberRes.onboardingSteps.length === 0 && OPTIONAL_STEPS.length === 0) navigate('/')
  }

  const nextOptional = () => {
    if (optionalIndex + 1 >= OPTIONAL_STEPS.length) navigate('/')
    else setOptionalIndex(i => i + 1)
  }

  const handleSuspendedConfirm = () => {
    try {
      sessionStorage.setItem('authMessage', SUSPENDED_MESSAGE)
    } catch { /* 저장 불가 환경이면 안내 없이 이동 */ }
    logout()
    navigate('/login')
  }

  const handleWithdraw = async () => {
    if (!withdrawPwd) { setWithdrawError('비밀번호를 입력해 주세요.'); return }
    if (!window.confirm('정말 탈퇴하시겠어요? 되돌릴 수 없어요.')) return
    try {
      await withdrawMyAccount(withdrawPwd)
      logout()
      navigate('/')
    } catch (err) {
      setWithdrawError(err.response?.data?.message || '탈퇴에 실패했어요.')
    }
  }

  const page = { maxWidth: '460px', margin: '0 auto', padding: '140px 24px 80px' }

  if (suspended) {
    return (
      <div className="page" style={page}>
        <h2 style={{ fontSize: '22px', fontWeight: '700', marginBottom: '16px' }}>이용이 정지됐어요</h2>
        <p style={{ fontSize: '14px', color: '#5a5a5a', lineHeight: 1.7, marginBottom: '32px' }}>
          LOV3는 만 19세 이상만 이용할 수 있어요.<br />
          만 19세 미만이라 이용이 정지됐어요. 관리자에게 문의해 주세요.
        </p>
        <button onClick={handleSuspendedConfirm} className="btn btn-dark" style={{ fontSize: '12px' }}>확인</button>
      </div>
    )
  }

  // 필수 단계도 선택 단계도 없음 (예: 이미 다 마친 회원이 주소로 직접 들어옴)
  if (!currentRequired && !currentOptional) {
    return (
      <div className="page" style={page}>
        <h2 style={{ fontSize: '22px', fontWeight: '700', marginBottom: '16px' }}>준비가 끝났어요</h2>
        <button onClick={() => navigate('/')} className="btn btn-dark" style={{ fontSize: '12px' }}>홈으로</button>
      </div>
    )
  }

  const RequiredStep = currentRequired ? REQUIRED_STEP_COMPONENTS[currentRequired] : null
  const stepNo = totalRequired - remaining.length + 1

  return (
    <div className="page" style={page}>
      {currentRequired ? (
        <>
          <p style={{ fontSize: '11px', fontWeight: '700', letterSpacing: '2px', color: '#a0a0a0', marginBottom: '12px' }}>
            필수 {Math.max(stepNo, 1)} / {Math.max(totalRequired, remaining.length)}
          </p>
          <h2 style={{ fontSize: '22px', fontWeight: '700', marginBottom: '24px' }}>
            {member?.name}님, {STEP_TITLES[currentRequired]}을(를) 알려주세요
          </h2>
          <RequiredStep key={currentRequired} onDone={handleRequiredDone} onSuspended={() => setSuspended(true)} />
        </>
      ) : (
        <>
          <p style={{ fontSize: '11px', fontWeight: '700', letterSpacing: '2px', color: '#a0a0a0', marginBottom: '12px' }}>
            선택 {optionalIndex + 1} / {OPTIONAL_STEPS.length}
          </p>
          <h2 style={{ fontSize: '22px', fontWeight: '700', marginBottom: '24px' }}>{currentOptional.title}</h2>
          <currentOptional.Component onDone={nextOptional} />
          <button type="button" onClick={nextOptional}
            style={{ background: 'none', border: 'none', padding: 0, marginTop: '16px', fontSize: '13px', color: '#a0a0a0', textDecoration: 'underline', cursor: 'pointer' }}>
            나중에 하기
          </button>
        </>
      )}

      <div style={{ marginTop: '48px', borderTop: '1px solid #e8e8e8', paddingTop: '24px', display: 'flex', gap: '20px' }}>
        <button type="button" onClick={() => { logout(); navigate('/') }}
          style={{ background: 'none', border: 'none', padding: 0, fontSize: '12px', color: '#a0a0a0', textDecoration: 'underline', cursor: 'pointer' }}>
          로그아웃
        </button>
        <button type="button" onClick={() => { setWithdrawOpen(o => !o); setWithdrawPwd(''); setWithdrawError('') }}
          style={{ background: 'none', border: 'none', padding: 0, fontSize: '12px', color: '#a0a0a0', textDecoration: 'underline', cursor: 'pointer' }}>
          회원 탈퇴
        </button>
      </div>
      {withdrawOpen && (
        <div style={{ marginTop: '16px' }}>
          <p style={{ fontSize: '12px', color: '#5a5a5a', lineHeight: 1.7, marginBottom: '12px' }}>
            탈퇴하면 개인정보와 작성한 게시글·데이트 신청이 모두 삭제돼요. 되돌릴 수 없어요.
          </p>
          <div className="form-group">
            <label>비밀번호 확인</label>
            <input type="password" value={withdrawPwd} onChange={e => setWithdrawPwd(e.target.value)} placeholder="현재 비밀번호" />
          </div>
          {withdrawError && <p role="alert" style={{ ...errorText, marginTop: '8px' }}>{withdrawError}</p>}
          <button type="button" onClick={handleWithdraw} className="btn btn-outline-dark"
            style={{ fontSize: '12px', color: '#c8102e', borderColor: '#c8102e', marginTop: '12px' }}>
            탈퇴하기
          </button>
        </div>
      )}
    </div>
  )
}
