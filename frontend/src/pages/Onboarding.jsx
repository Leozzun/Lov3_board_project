import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { enterName, enterGender, getMyInfo, updateMyInfo, saveMyTags, saveMyPhotos } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import TagSelector from '../components/TagSelector'
import PhotoGrid from '../components/profile/PhotoGrid'
import WithdrawForm from '../components/WithdrawForm'
import { useConfirm } from '../components/ui/ConfirmDialog'

/**
 * 가입 후 온보딩
 * - 필수 단계: 서버가 알려준 남은 단계(member.onboardingSteps)만 순서대로 (닉네임 → 성별, 건너뛰기 없음)
 *   생년월일은 받지 않음: 과팅·학팅 첫 참여 때 받아 만 19세 확인 (U5, 2026-12-09)
 *   필수 단계를 마치기 전에는 다른 화면으로 갈 수 없음 (App.jsx의 OnboardingGate)
 * - 선택 단계: 필수 단계 뒤에 "나중에 하기"와 함께 나옴 (한 줄 메시지 → 취향 태그 → 사진)
 *   학교 인증 단계는 없음: 학교 메일로만 가입해서 가입 때 인증됨 (2026-12-09). 예전 미인증 계정은 App.jsx의 SchoolGate
 */

// 선택 단계: { key, title, Component } — Component는 onDone()을 받아 저장 후 호출
// (아래 함수 선언은 호이스팅되므로 여기서 참조 가능)
const OPTIONAL_STEPS = [
  { key: 'HEADLINE', title: '한 줄 메시지를 적어 주세요', Component: HeadlineStep },
  { key: 'TAGS', title: '취향 태그를 골라 주세요', Component: TagsStep },
  { key: 'PHOTOS', title: '사진을 올려 주세요', Component: PhotosStep },
]

const STEP_TITLES = { NAME: '닉네임을 정해 주세요', GENDER: '성별을 알려주세요' }

const errorText = { fontSize: '13px', color: 'var(--c-danger)' }

// ---------- 필수 단계 ----------

// 닉네임: 서버가 길이(2~10자)·중복·연락처(엄격 모드)를 검사. 나중에 프로필에서 바꿀 수 있음
function NameStep({ onDone }) {
  const [name, setName] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)
  const length = [...name.trim()].length

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (length < 2 || length > 10) { setError('닉네임은 2~10자로 입력해 주세요.'); return }
    setError('')
    setSaving(true)
    try {
      const res = await enterName(name.trim())
      onDone(res.data)
    } catch (err) {
      setError(err.response?.data?.message || '저장에 실패했어요.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate style={{ display: 'flex', flexDirection: 'column', gap: '24px' }}>
      <p style={{ fontSize: '14px', color: 'var(--c-sub2)', lineHeight: 1.7 }}>
        게시판 실명 글과 프로필에 보이는 이름이에요. 전화번호·메신저 ID는 넣을 수 없어요. 나중에 프로필에서 바꿀 수 있어요.
      </p>
      <div className="form-group">
        <label htmlFor="onboarding-name">닉네임</label>
        <input id="onboarding-name" value={name} onChange={e => setName(e.target.value)} maxLength={10} placeholder="2~10자" autoFocus />
        <span style={{ fontSize: '12px', color: length >= 2 ? 'var(--c-text)' : 'var(--c-sub2)' }}>{length} / 10</span>
      </div>
      {error && <p role="alert" style={errorText}>{error}</p>}
      <button type="submit" className="ui-btn primary" disabled={saving || length < 2} style={{ alignSelf: 'flex-start' }}>
        {saving ? '저장 중...' : '저장'}
      </button>
    </form>
  )
}

function GenderStep({ onDone }) {
  const [confirmEl, confirm] = useConfirm()
  const [gender, setGender] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!gender) { setError('성별을 선택해 주세요.'); return }
    const label = gender === 'MALE' ? '남성' : '여성'
    if (!(await confirm({ title: `${label}으로 저장할까요?`, message: '저장 후에는 바꿀 수 없어요.', confirmLabel: '저장' }))) return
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
      {confirmEl}
      <p style={{ fontSize: '14px', color: 'var(--c-sub2)', lineHeight: 1.7 }}>
        과팅·학팅 매칭은 남녀 기준으로 이뤄져요. <b>저장 후에는 바꿀 수 없어요.</b>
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
      <button type="submit" className="ui-btn primary" disabled={saving} style={{ alignSelf: 'flex-start' }}>
        {saving ? '저장 중...' : '저장'}
      </button>
    </form>
  )
}

const REQUIRED_STEP_COMPONENTS = { NAME: NameStep, GENDER: GenderStep }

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
      <p style={{ fontSize: '13px', color: 'var(--c-sub2)', marginBottom: '12px' }}>프로필에서 모두에게 보여요. 연락처는 적을 수 없어요.</p>
      <input value={headline} onChange={e => setHeadline(e.target.value)} maxLength={40} required placeholder="예: 주말엔 전시 보러 가요" aria-label="한 줄 메시지" />
      <p style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', textAlign: 'right', marginTop: '4px' }}>{headline.length}/40</p>
      {error && <p role="alert" style={{ ...errorText, marginTop: '8px' }}>{error}</p>}
      <button type="submit" className="ui-btn primary" disabled={saving} style={{ marginTop: '16px' }}>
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
      <p style={{ fontSize: '13px', color: 'var(--c-sub2)', marginBottom: '12px' }}>최대 5개. 로그인한 사람에게 보이고, 과팅·학팅 상대에게도 보여요.</p>
      <TagSelector value={tagIds} onChange={setTagIds} disabled={saving} />
      {error && <p role="alert" style={{ ...errorText, marginTop: '8px' }}>{error}</p>}
      <button type="submit" className="ui-btn primary" disabled={saving} style={{ marginTop: '16px' }}>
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

  if (!photos) return <p style={{ fontSize: '13px', color: 'var(--c-sub2)' }}>{message || '불러오는 중'}</p>

  return (
    <div>
      <p style={{ fontSize: '13px', color: 'var(--c-sub2)', marginBottom: '12px' }}>최대 6장, 첫 번째 사진이 대표 사진이에요. 로그인한 사람에게 보여요.</p>
      <PhotoGrid photos={photos} onSave={handleSave} showToast={setMessage} />
      {message && <p role="status" style={{ fontSize: '13px', color: 'var(--c-sub2)', marginTop: '8px' }}>{message}</p>}
      <button type="button" onClick={onDone} className="ui-btn primary" style={{ marginTop: '16px' }}>
        {photos.length > 0 ? '완료' : '다음'}
      </button>
    </div>
  )
}

// ---------- 화면 ----------

export default function Onboarding() {
  const { member, updateMember, logout } = useAuth()
  const navigate = useNavigate()
  const [optionalSteps] = useState(OPTIONAL_STEPS)
  const [optionalIndex, setOptionalIndex] = useState(0)
  // 처음 들어왔을 때의 필수 단계 수 (진행 표시용)
  const [totalRequired] = useState(() => member?.onboardingSteps?.length || 0)

  const remaining = member?.onboardingSteps || []
  const currentRequired = remaining[0]
  const currentOptional = !currentRequired ? optionalSteps[optionalIndex] : null

  // 필수 단계 저장 후: 서버가 준 남은 단계로 갱신 → 다 끝나고 선택 단계도 없으면 홈으로
  const handleRequiredDone = (memberRes) => {
    updateMember({ onboardingSteps: memberRes.onboardingSteps, name: memberRes.name })
    if (memberRes.onboardingSteps.length === 0 && optionalSteps.length === 0) navigate('/')
  }

  const nextOptional = () => {
    if (optionalIndex + 1 >= optionalSteps.length) navigate('/')
    else setOptionalIndex(i => i + 1)
  }

  const page = { maxWidth: '480px', margin: '0 auto', padding: 'calc(var(--nav-top-h) + env(safe-area-inset-top) + 20px) 16px calc(var(--nav-bottom-h) + env(safe-area-inset-bottom) + 32px)' }

  // 필수 단계도 선택 단계도 없음 (예: 이미 다 마친 회원이 주소로 직접 들어옴)
  if (!currentRequired && !currentOptional) {
    return (
      <div className="page" style={page}>
        <div className="ui-card auth-card" style={{ maxWidth: 'none' }}>
          <h2 style={{ fontSize: 'var(--fs-22)', fontWeight: 'var(--fw-title)', marginBottom: '16px' }}>준비가 끝났어요</h2>
          <button type="button" onClick={() => navigate('/')} className="ui-btn primary">홈으로</button>
        </div>
      </div>
    )
  }

  const RequiredStep = currentRequired ? REQUIRED_STEP_COMPONENTS[currentRequired] : null
  const stepNo = totalRequired - remaining.length + 1

  return (
    <div className="page" style={page}>
      <div className="ui-card auth-card" style={{ maxWidth: 'none' }}>
      {currentRequired ? (
        <>
          <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', fontWeight: 'var(--fw-strong)', marginBottom: '8px' }}>
            필수 {Math.max(stepNo, 1)} / {Math.max(totalRequired, remaining.length)}
          </p>
          <h2 style={{ fontSize: 'var(--fs-22)', fontWeight: 'var(--fw-title)', marginBottom: '20px' }}>
            {currentRequired !== 'NAME' && member?.name ? `${member.name}님, ` : ''}{STEP_TITLES[currentRequired]}
          </h2>
          <RequiredStep key={currentRequired} onDone={handleRequiredDone} />
        </>
      ) : (
        <>
          <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', fontWeight: 'var(--fw-strong)', marginBottom: '8px' }}>
            선택 {optionalIndex + 1} / {optionalSteps.length}
          </p>
          <h2 style={{ fontSize: 'var(--fs-22)', fontWeight: 'var(--fw-title)', marginBottom: '20px' }}>{currentOptional.title}</h2>
          <currentOptional.Component onDone={nextOptional} />
          <button type="button" onClick={nextOptional}
            className="ui-btn quiet sm" style={{ marginTop: '14px' }}>
            나중에 하기
          </button>
        </>
      )}

      </div>

      <div style={{ marginTop: '16px', padding: '0 4px', display: 'flex', gap: '20px', flexWrap: 'wrap', alignItems: 'center' }}>
        <button type="button" onClick={() => { logout(); navigate('/') }}
          style={{ background: 'none', border: 'none', padding: '8px 0', fontSize: 'var(--fs-13)', color: 'var(--c-sub2)', textDecoration: 'underline', cursor: 'pointer' }}>
          로그아웃
        </button>
        <WithdrawForm />
      </div>
    </div>
  )
}
