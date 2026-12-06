import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { signUp, checkId, sendEmailCode, verifyEmailCode } from '../api/axios'
import RegionSelector from '../components/RegionSelector'

// 서버와 같은 기준 (서버도 다시 검사함)
const PASSWORD_RULE = /^(?=.*[A-Za-z])(?=.*\d)[\x21-\x7E]{8,64}$/
const RESEND_SECONDS = 60

// 필수 약관 (전문은 준비 중, 16단계에서 초안 작성)
const AGREEMENTS = [
  { key: 'agreeTermsOfService', title: '서비스 이용약관 동의 (필수)', summary: 'LOV3 서비스 이용 조건과 회원의 권리·의무에 동의합니다.' },
  { key: 'agreePrivacyCollection', title: '개인정보 수집·이용 동의 (필수)', summary: '아이디, 이메일, 닉네임, 성별, 생년월일을 회원 관리와 매칭에 사용합니다.' },
  { key: 'agreeOverseasTransfer', title: '개인정보 국외 이전 동의 (필수)', summary: 'AI 기능 이용 시 자기소개 등 일부 정보가 미국 소재 서버(AWS)에서 처리될 수 있습니다.' },
]

// 만 19세가 되는 생년월일의 최대값 (yyyy-MM-dd, 사용자 PC의 로컬 날짜 기준)
// toISOString()은 UTC라 한국 새벽(00~09시)에 하루 어긋나므로 쓰지 않음
// 2월 29일 → 19년 전 2월 28일 (서버 LocalDate.minusYears와 같게 말일로 맞춤)
function maxBirthDate() {
  const today = new Date()
  const year = today.getFullYear() - 19
  const month = today.getMonth()
  const lastDay = new Date(year, month + 1, 0).getDate()
  const day = Math.min(today.getDate(), lastDay)
  const pad = (n) => String(n).padStart(2, '0')
  return `${year}-${pad(month + 1)}-${pad(day)}`
}

const linkButtonStyle = {
  background: 'none', border: 'none', padding: '14px 0',
  fontSize: '12px', fontWeight: '700', letterSpacing: '0.5px',
  color: '#0a0a0a', borderBottom: '1.5px solid #0a0a0a',
  cursor: 'pointer', flexShrink: 0,
}

export default function Register() {
  const [form, setForm] = useState({ id: '', pwd: '', name: '', email: '', gender: '', birthDate: '' })
  const [regionIds, setRegionIds] = useState([])
  const [agreements, setAgreements] = useState({ agreeTermsOfService: false, agreePrivacyCollection: false, agreeOverseasTransfer: false })
  const [idStatus, setIdStatus] = useState(null)
  // 이메일 인증: idle(코드 전) → sent(코드 보냄) → verified(인증 완료, 가입 토큰 받음)
  const [emailStep, setEmailStep] = useState('idle')
  const [code, setCode] = useState('')
  const [signupToken, setSignupToken] = useState('')
  const [emailMessage, setEmailMessage] = useState('')
  const [cooldown, setCooldown] = useState(0)
  const [error, setError] = useState('')
  const [missing, setMissing] = useState([])   // 가입하기를 눌렀을 때 아직 안 된 항목
  const [loading, setLoading] = useState(false)
  const navigate = useNavigate()

  // 인증 코드 다시 받기 대기 시간
  useEffect(() => {
    if (cooldown <= 0) return
    const timer = setTimeout(() => setCooldown(c => c - 1), 1000)
    return () => clearTimeout(timer)
  }, [cooldown])

  const handleCheckId = async () => {
    if (!form.id) return
    try {
      const res = await checkId(form.id)
      setIdStatus(res.data ? 'ok' : 'dup')
    } catch {
      setIdStatus('dup')
    }
  }

  const handleSendCode = async () => {
    if (!form.email) return
    setEmailMessage('')
    try {
      const res = await sendEmailCode(form.email)
      setEmailStep('sent')
      setCode('')
      setCooldown(RESEND_SECONDS)
      setEmailMessage(`${res.data.message} 메일이 안 보이면 스팸함을 확인해 주세요.`)
    } catch (err) {
      setEmailMessage(err.response?.data?.message || '인증 코드를 보내지 못했어요.')
    }
  }

  const handleVerifyCode = async () => {
    if (!code) return
    try {
      const res = await verifyEmailCode(form.email, code)
      setSignupToken(res.data.signupToken)
      setEmailStep('verified')
      setEmailMessage(res.data.message)
    } catch (err) {
      setEmailMessage(err.response?.data?.message || '인증에 실패했어요.')
    }
  }

  const allAgreed = Object.values(agreements).every(Boolean)
  const toggleAll = () => {
    const next = !allAgreed
    setAgreements({ agreeTermsOfService: next, agreePrivacyCollection: next, agreeOverseasTransfer: next })
  }

  // 가입 전에 확인할 항목 (서버도 다시 검사함). 안 된 항목의 안내 문구 목록
  const checkForm = () => {
    const problems = []
    if (!form.id) problems.push('아이디를 입력해 주세요.')
    else if (idStatus !== 'ok') problems.push('아이디 중복 확인을 해주세요.')
    if (!PASSWORD_RULE.test(form.pwd)) problems.push('비밀번호는 8~64자로, 영문과 숫자를 모두 포함해 주세요. (공백·한글 제외)')
    const nameLength = [...form.name.trim()].length
    if (nameLength < 2 || nameLength > 10) problems.push('닉네임을 2~10자로 입력해 주세요.')
    if (!form.email) problems.push('이메일을 입력해 주세요.')
    else if (emailStep === 'idle') problems.push('이메일 인증 코드를 받아 주세요.')
    else if (emailStep === 'sent') problems.push('메일로 받은 인증 코드를 입력하고 확인을 눌러 주세요.')
    if (!form.gender) problems.push('성별을 선택해 주세요.')
    if (!form.birthDate) problems.push('생년월일을 입력해 주세요.')
    else if (form.birthDate > maxBirthDate()) problems.push('만 19세 이상만 가입할 수 있어요.')
    if (regionIds.length < 1 || regionIds.length > 3) problems.push('활동 지역을 1~3개 선택해 주세요.')
    if (!allAgreed) problems.push('필수 약관에 모두 동의해 주세요.')
    return problems
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    const problems = checkForm()
    setMissing(problems)
    if (problems.length > 0) { setError(''); return }
    setError('')
    setLoading(true)
    try {
      await signUp({ ...form, signupToken, regionIds, ...agreements })
      navigate('/login')
    } catch (err) {
      setError(err.response?.data?.message || '회원가입에 실패했습니다.')
    } finally {
      setLoading(false)
    }
  }

  const set = (key) => (e) => {
    setForm(p => ({ ...p, [key]: e.target.value }))
    if (key === 'id') setIdStatus(null)
    // 이메일을 바꾸면 인증을 처음부터 다시
    if (key === 'email') {
      setEmailStep('idle')
      setSignupToken('')
      setCode('')
      setEmailMessage('')
    }
  }

  return (
    <div className="auth-layout" style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', minHeight: '100vh' }}>
      {/* Left: 폼이 길어져도 늘어나지 않게 화면 높이로 고정하고 스크롤해도 제자리 (sticky) */}
      <div className="auth-layout-left" style={{
        background: '#0a0a0a',
        display: 'flex',
        flexDirection: 'column',
        justifyContent: 'space-between',
        padding: '48px',
        position: 'sticky',
        top: 0,
        height: '100vh',
        boxSizing: 'border-box',
        alignSelf: 'start',
      }}>
        <Link to="/" style={{ fontSize: '16px', fontWeight: '800', letterSpacing: '4px', color: '#fff' }}>LOV3</Link>
        <div>
          <p style={{ fontSize: '11px', letterSpacing: '3px', color: 'rgba(255,255,255,0.3)', textTransform: 'uppercase', marginBottom: '24px' }}>
            Get Started
          </p>
          <h1 style={{ fontSize: 'clamp(36px, 4vw, 56px)', fontWeight: '800', color: '#fff', letterSpacing: '-1px', lineHeight: 1.1 }}>
            새로운 만남을<br />시작하세요
          </h1>
        </div>
        <p style={{ fontSize: '12px', color: 'rgba(255,255,255,0.2)' }}>© 2026 LOV3</p>
      </div>

      {/* Right */}
      <div className="auth-layout-right" style={{
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: '80px',
        background: '#fff',
        overflowY: 'auto',
      }}>
        <div style={{ width: '100%', maxWidth: '360px' }}>
          <h2 style={{ fontSize: '26px', fontWeight: '700', letterSpacing: '-0.5px', marginBottom: '8px' }}>회원가입</h2>
          <p style={{ fontSize: '14px', color: '#a0a0a0', marginBottom: '48px' }}>
            이미 계정이 있으신가요?{' '}
            <Link to="/login" style={{ color: '#0a0a0a', fontWeight: '600' }}>로그인</Link>
          </p>

          {/* noValidate: 브라우저 기본 말풍선 대신 아래에서 빠진 항목을 한 번에 안내 */}
          <form onSubmit={handleSubmit} noValidate style={{ display: 'flex', flexDirection: 'column', gap: '32px' }}>
            <div className="form-group">
              <label>아이디</label>
              <div style={{ display: 'flex', alignItems: 'flex-end', gap: '12px' }}>
                <input
                  type="text"
                  placeholder="아이디"
                  value={form.id}
                  onChange={set('id')}
                  required
                  style={{ flex: 1,
                    borderBottomColor: idStatus === 'ok' ? '#155724' : idStatus === 'dup' ? '#c8102e' : undefined
                  }}
                />
                <button type="button" onClick={handleCheckId} style={linkButtonStyle}>
                  중복확인
                </button>
              </div>
              {idStatus === 'ok'  && <span style={{ fontSize: '12px', color: '#155724' }}>사용 가능한 아이디입니다</span>}
              {idStatus === 'dup' && <span style={{ fontSize: '12px', color: '#c8102e' }}>이미 사용 중인 아이디입니다</span>}
            </div>

            <div className="form-group">
              <label>비밀번호</label>
              <input type="password" placeholder="8~64자, 영문과 숫자 포함" value={form.pwd} onChange={set('pwd')} required />
            </div>

            <div className="form-group">
              <label>닉네임</label>
              <input type="text" placeholder="2~10자" value={form.name} onChange={set('name')} required maxLength={10} />
            </div>

            <div className="form-group">
              <label>이메일</label>
              <div style={{ display: 'flex', alignItems: 'flex-end', gap: '12px' }}>
                <input type="email" placeholder="이메일" value={form.email} onChange={set('email')} required
                  style={{ flex: 1, borderBottomColor: emailStep === 'verified' ? '#155724' : undefined }} />
                {emailStep !== 'verified' && (
                  <button type="button" onClick={handleSendCode} disabled={cooldown > 0} style={{
                    ...linkButtonStyle,
                    color: cooldown > 0 ? '#a0a0a0' : '#0a0a0a',
                    cursor: cooldown > 0 ? 'default' : 'pointer',
                  }}>
                    {cooldown > 0 ? `다시 받기 ${cooldown}초` : emailStep === 'sent' ? '다시 받기' : '인증 코드 받기'}
                  </button>
                )}
              </div>
              {emailStep === 'sent' && (
                <div style={{ display: 'flex', alignItems: 'flex-end', gap: '12px', marginTop: '12px' }}>
                  <input type="text" inputMode="numeric" placeholder="인증 코드 6자리" maxLength={6}
                    value={code} onChange={e => setCode(e.target.value.replace(/\D/g, ''))} style={{ flex: 1 }} />
                  <button type="button" onClick={handleVerifyCode} style={linkButtonStyle}>확인</button>
                </div>
              )}
              {emailMessage && (
                <span style={{ fontSize: '12px', color: emailStep === 'verified' ? '#155724' : '#5a5a5a' }}>{emailMessage}</span>
              )}
            </div>

            <div className="form-group">
              <label>성별</label>
              <div style={{ display: 'flex', gap: '24px', paddingTop: '8px' }}>
                {[{ value: 'MALE', label: '남성' }, { value: 'FEMALE', label: '여성' }].map(({ value, label }) => (
                  <label key={value} style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '14px', textTransform: 'none', letterSpacing: 0, cursor: 'pointer' }}>
                    <input type="radio" name="gender" value={value} checked={form.gender === value} onChange={set('gender')} required />
                    {label}
                  </label>
                ))}
              </div>
            </div>

            <div className="form-group">
              <label>생년월일</label>
              <input type="date" value={form.birthDate} onChange={set('birthDate')} max={maxBirthDate()} min="1900-01-01" required />
              <span style={{ fontSize: '12px', color: '#a0a0a0' }}>만 19세 이상만 가입할 수 있어요. 가입 후에는 바꿀 수 없어요.</span>
            </div>

            <div className="form-group">
              <label>활동 지역</label>
              <RegionSelector value={regionIds} onChange={setRegionIds} />
            </div>

            <div className="form-group">
              <label>약관 동의</label>
              <label style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '14px', fontWeight: '700', textTransform: 'none', letterSpacing: 0, cursor: 'pointer', paddingTop: '8px' }}>
                <input type="checkbox" checked={allAgreed} onChange={toggleAll} />
                전체 동의
              </label>
              {AGREEMENTS.map(({ key, title, summary }) => (
                <div key={key} style={{ paddingLeft: '4px', marginTop: '10px' }}>
                  <label style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '13px', textTransform: 'none', letterSpacing: 0, cursor: 'pointer' }}>
                    <input type="checkbox" checked={agreements[key]}
                      onChange={e => setAgreements(p => ({ ...p, [key]: e.target.checked }))} />
                    {title}
                  </label>
                  <p style={{ fontSize: '12px', color: '#a0a0a0', margin: '4px 0 0 24px', lineHeight: 1.5 }}>
                    {summary} (전문은 준비 중)
                  </p>
                </div>
              ))}
            </div>

            {missing.length > 0 && (
              <div role="alert" style={{ fontSize: '13px', color: '#c8102e', lineHeight: 1.6 }}>
                <p style={{ fontWeight: '700', marginBottom: '4px' }}>아래 항목을 확인해 주세요</p>
                <ul style={{ margin: 0, paddingLeft: '18px' }}>
                  {missing.map(m => <li key={m}>{m}</li>)}
                </ul>
              </div>
            )}
            {error && <p role="alert" style={{ fontSize: '13px', color: '#c8102e' }}>{error}</p>}

            <button type="submit" className="btn btn-dark" disabled={loading}
              style={{ padding: '16px', fontSize: '13px', letterSpacing: '1.5px', marginTop: '8px' }}>
              {loading ? '가입 중...' : '가입하기'}
            </button>
          </form>
        </div>
      </div>
    </div>
  )
}
