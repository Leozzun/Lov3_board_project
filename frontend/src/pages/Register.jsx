import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { signUp, checkId, sendEmailCode, verifyEmailCode, lookupSchool, requestSchoolBeforeSignup } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'

// 서버와 같은 기준 (서버도 다시 검사함)
const PASSWORD_RULE = /^(?=.*[A-Za-z])(?=.*\d)[\x21-\x7E]{8,64}$/
const RESEND_SECONDS = 60

// 필수 약관 (전문은 U8에서 초안 작성. 지금은 /terms, /privacy에 요약)
const AGREEMENTS = [
  { key: 'agreeTermsOfService', title: '서비스 이용약관 동의 (필수)', summary: 'UNIV3 서비스 이용 조건과 회원의 권리·의무에 동의합니다.', link: '/terms' },
  { key: 'agreePrivacyCollection', title: '개인정보 수집·이용 동의 (필수)', summary: '아이디, 학교 메일, 닉네임, 성별, 생년월일을 회원 관리와 매칭에 사용합니다.', link: '/privacy' },
  { key: 'agreeOverseasTransfer', title: '개인정보 국외 이전 동의 (필수)', summary: 'AI 기능 이용 시 자기소개 등 일부 정보가 미국 소재 서버(AWS)에서 처리될 수 있습니다.', link: '/privacy' },
]

// 만 14세가 되는 생년월일의 최대값 (yyyy-MM-dd, 사용자 PC의 로컬 날짜 기준)
// toISOString()은 UTC라 한국 새벽(00~09시)에 하루 어긋나므로 쓰지 않음
// 2월 29일 → 14년 전 2월 28일 (서버 LocalDate.minusYears와 같게 말일로 맞춤)
function maxBirthDate() {
  const today = new Date()
  const year = today.getFullYear() - 14
  const month = today.getMonth()
  const lastDay = new Date(year, month + 1, 0).getDate()
  const day = Math.min(today.getDate(), lastDay)
  const pad = (n) => String(n).padStart(2, '0')
  return `${year}-${pad(month + 1)}-${pad(day)}`
}

// 단계 (조건을 채우면 다음 단계 칸이 아래에 나타남. 한 번 나타난 칸은 다시 숨기지 않음)
// 1 아이디·비밀번호 → 2 닉네임 → 3 이메일 인증 → 4 생년월일 → 5 약관·가입하기
const STEP_NAMES = { 2: '닉네임', 3: '이메일 인증', 4: '생년월일', 5: '약관 동의' }

const hintStyle = (ok) => ({ fontSize: '12px', color: ok ? '#155724' : '#a0a0a0' })
const warnStyle = { fontSize: '12px', color: '#c8102e' }

const linkButtonStyle = {
  background: 'none', border: 'none', padding: '14px 0',
  fontSize: '12px', fontWeight: '700', letterSpacing: '0.5px',
  color: '#0a0a0a', borderBottom: '1.5px solid #0a0a0a',
  cursor: 'pointer', flexShrink: 0,
}

export default function Register() {
  // 가입은 최소 항목만. 성별은 가입 후 온보딩에서 받음
  const [form, setForm] = useState({ id: '', pwd: '', name: '', email: '', birthDate: '' })
  const [pwdConfirm, setPwdConfirm] = useState('')   // 비밀번호 확인 (프론트에서만 비교, 서버로 안 보냄)
  const [revealed, setRevealed] = useState(1)        // 지금까지 나타난 단계 수
  const [announce, setAnnounce] = useState('')       // 화면 읽기 프로그램 안내 (aria-live)
  const stepRefs = useRef({})                        // 단계별 첫 입력 칸 (나타날 때 자동 포커스)
  const [agreements, setAgreements] = useState({ agreeTermsOfService: false, agreePrivacyCollection: false, agreeOverseasTransfer: false })
  const [idStatus, setIdStatus] = useState(null)
  // 이메일 인증: idle(코드 전) → sent(코드 보냄) → verified(인증 완료, 가입 토큰 받음)
  const [emailStep, setEmailStep] = useState('idle')
  const [code, setCode] = useState('')
  const [signupToken, setSignupToken] = useState('')
  const [emailMessage, setEmailMessage] = useState('')
  const [cooldown, setCooldown] = useState(0)
  // 학교 메일로만 가입 (2026-12-09): 입력한 메일의 도메인이 등록된 학교인지 바로 표시 (도메인만 서버로 보냄, 입력이 멈추고 0.5초 뒤)
  const [emailSchool, setEmailSchool] = useState(undefined)   // undefined = 아직 모름, null = 등록 안 된 도메인, '○○대학교'
  const [unsupported, setUnsupported] = useState(false)       // 코드 받기에서 422 → "우리 학교 추가 요청" 버튼
  const [requestMessage, setRequestMessage] = useState('')
  const [emailFailed, setEmailFailed] = useState(false)       // 코드 받기·확인 실패 문구는 빨간색
  useEffect(() => {
    const m = /^[^\s@]+@([^\s@]+\.[^\s@]{2,})$/.exec(form.email.trim())
    if (!m) { setEmailSchool(undefined); return }
    const timer = setTimeout(() => {
      lookupSchool(m[1].toLowerCase()).then(r => setEmailSchool(r.data.schoolName)).catch(() => setEmailSchool(undefined))
    }, 500)
    return () => clearTimeout(timer)
  }, [form.email])
  const [error, setError] = useState('')
  const [missing, setMissing] = useState([])   // 가입하기를 눌렀을 때 아직 안 된 항목
  const [loading, setLoading] = useState(false)
  const navigate = useNavigate()
  const { login } = useAuth()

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
    setUnsupported(false)
    setEmailFailed(false)
    try {
      const res = await sendEmailCode(form.email)
      setEmailStep('sent')
      setCode('')
      setCooldown(RESEND_SECONDS)
      setEmailMessage(`${res.data.message} 메일이 안 보이면 스팸함을 확인해 주세요.`)
    } catch (err) {
      setEmailFailed(true)
      setUnsupported(err.response?.status === 422)      // 등록 안 된 학교 메일 (409는 이미 가입된 메일·이미 인증된 학교 메일)
      setEmailMessage(err.response?.data?.message || '인증 코드를 보내지 못했어요.')
    }
  }

  const handleRequestSchool = async () => {
    try {
      const res = await requestSchoolBeforeSignup(form.email)
      setRequestMessage(res.data.message)
    } catch (err) {
      setRequestMessage(err.response?.data?.message || '요청하지 못했어요. 잠시 후 다시 시도해 주세요.')
    }
  }

  const handleVerifyCode = async () => {
    if (!code) return
    try {
      const res = await verifyEmailCode(form.email, code)
      setSignupToken(res.data.signupToken)
      setEmailStep('verified')
      setEmailFailed(false)
      setEmailMessage(res.data.message)
    } catch (err) {
      setEmailFailed(true)
      setEmailMessage(err.response?.data?.message || '인증에 실패했어요.')
    }
  }

  // 비밀번호 규칙 (실시간 표시)
  const pwdRules = [
    { label: '8~64자 (공백·한글 제외)', ok: /^[\x21-\x7E]{8,64}$/.test(form.pwd) },
    { label: '영문 포함', ok: /[A-Za-z]/.test(form.pwd) },
    { label: '숫자 포함', ok: /\d/.test(form.pwd) },
  ]
  const pwdOk = PASSWORD_RULE.test(form.pwd)
  const pwdConfirmOk = pwdConfirm !== '' && pwdConfirm === form.pwd
  const nameLength = [...form.name.trim()].length
  const nameOk = nameLength >= 2 && nameLength <= 10
  const birthOk = !!form.birthDate && form.birthDate <= maxBirthDate() && form.birthDate >= '1900-01-01'

  // 단계별 완료 조건 (n단계를 마치면 n+1단계가 나타남)
  const stepDone = {
    1: idStatus === 'ok' && pwdOk && pwdConfirmOk,
    2: nameOk,
    3: emailStep === 'verified',
    4: birthOk,
  }
  const allStepsDone = [1, 2, 3, 4].every(n => stepDone[n])

  // 지금 마지막으로 나타난 단계를 마치면 다음 단계를 엶 (닫지는 않음)
  useEffect(() => {
    if (revealed < 5 && stepDone[revealed]) setRevealed(r => r + 1)
  })

  // 새 단계가 나타나면 그 칸으로 포커스 + 화면 읽기 프로그램 안내
  useEffect(() => {
    if (revealed === 1) return
    setAnnounce(`${STEP_NAMES[revealed]} 입력 칸이 나타났어요.`)
    stepRefs.current[revealed]?.focus()
  }, [revealed])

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
    if (!pwdOk) problems.push('비밀번호는 8~64자로, 영문과 숫자를 모두 포함해 주세요. (공백·한글 제외)')
    else if (!pwdConfirmOk) problems.push('비밀번호 확인이 일치하지 않아요.')
    if (!nameOk) problems.push('닉네임을 2~10자로 입력해 주세요.')
    if (!form.email) problems.push('이메일을 입력해 주세요.')
    else if (emailStep === 'idle') problems.push('이메일 인증 코드를 받아 주세요.')
    else if (emailStep === 'sent') problems.push('메일로 받은 인증 코드를 입력하고 확인을 눌러 주세요.')
    if (!form.birthDate) problems.push('생년월일을 입력해 주세요.')
    else if (form.birthDate > maxBirthDate()) problems.push('만 14세 이상만 가입할 수 있어요.')
    else if (!birthOk) problems.push('생년월일이 올바르지 않아요.')
    if (!allAgreed) problems.push('필수 약관에 모두 동의해 주세요.')
    return problems
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    // 약관 단계 전에는 Enter로 제출되지 않게 (가입하기 버튼은 5단계에서 나타남)
    if (revealed < 5) return
    const problems = checkForm()
    setMissing(problems)
    if (problems.length > 0) { setError(''); return }
    setError('')
    setLoading(true)
    try {
      await signUp({ ...form, signupToken, ...agreements })
    } catch (err) {
      setError(err.response?.data?.message || '회원가입에 실패했습니다.')
      setLoading(false)
      return
    }
    // 가입 성공 → 방금 입력한 아이디·비밀번호로 바로 로그인해서 온보딩으로
    try {
      await login(form.id, form.pwd)
      navigate('/onboarding')
    } catch {
      try {
        sessionStorage.setItem('authMessage', '가입이 완료됐어요. 로그인해 주세요.')
      } catch { /* 저장 불가 환경이면 안내 없이 이동 */ }
      navigate('/login')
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
      setUnsupported(false)
      setRequestMessage('')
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
        top: '64px',                          // 고정 헤더 아래
        height: 'calc(100vh - 64px)',
        boxSizing: 'border-box',
        alignSelf: 'start',
      }}>
        <span aria-hidden="true" />   {/* 로고는 위쪽 헤더에 있음 */}
        <div>
          <p style={{ fontSize: '11px', letterSpacing: '3px', color: 'rgba(255,255,255,0.3)', textTransform: 'uppercase', marginBottom: '24px' }}>
            Get Started
          </p>
          <h1 style={{ fontSize: 'clamp(36px, 4vw, 56px)', fontWeight: '800', color: '#fff', letterSpacing: '-1px', lineHeight: 1.1 }}>
            우리 학교 생활을<br />시작하세요
          </h1>
        </div>
        <p style={{ fontSize: '12px', color: 'rgba(255,255,255,0.2)' }}>© 2026 UNIV3</p>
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

          {/* 새 칸이 나타날 때 화면 읽기 프로그램에 알림 */}
          <p className="sr-only" aria-live="polite">{announce}</p>

          {/* noValidate: 브라우저 기본 말풍선 대신 아래에서 빠진 항목을 한 번에 안내 */}
          <form onSubmit={handleSubmit} noValidate style={{ display: 'flex', flexDirection: 'column', gap: '32px' }}>
            {/* 1단계: 아이디 + 비밀번호 + 비밀번호 확인 */}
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
              {idStatus === null && revealed > 1 && <span style={warnStyle}>아이디를 바꿨어요. 중복 확인을 다시 해주세요.</span>}
            </div>

            <div className="form-group">
              <label>비밀번호</label>
              <input type="password" placeholder="8~64자, 영문과 숫자 포함" value={form.pwd} onChange={set('pwd')} required />
              <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap' }}>
                {pwdRules.map(rule => (
                  <span key={rule.label} style={hintStyle(rule.ok)}>{rule.ok ? '✓' : '·'} {rule.label}</span>
                ))}
              </div>
            </div>

            <div className="form-group">
              <label>비밀번호 확인</label>
              <input type="password" placeholder="비밀번호를 한 번 더 입력" value={pwdConfirm} onChange={e => setPwdConfirm(e.target.value)} required />
              {pwdConfirm && !pwdConfirmOk && <span style={warnStyle}>비밀번호가 일치하지 않아요.</span>}
              {pwdConfirmOk && <span style={hintStyle(true)}>✓ 비밀번호가 일치해요</span>}
            </div>

            {/* 2단계: 닉네임 */}
            {revealed >= 2 && (
              <div className="form-group reveal-step">
                <label>닉네임</label>
                <input ref={el => { stepRefs.current[2] = el }} type="text" placeholder="2~10자" value={form.name} onChange={set('name')} required maxLength={10} />
                {!nameOk && (form.name || revealed > 2) && <span style={warnStyle}>닉네임은 2~10자로 입력해 주세요.</span>}
              </div>
            )}

            {/* 3단계: 이메일 인증 */}
            {revealed >= 3 && (
            <div className="form-group reveal-step">
              <label>학교 메일</label>
              <span style={{ fontSize: '12px', color: '#5a5a5a' }}>학교 메일로 가입해요 (예: 학번@학교메일.ac.kr)</span>
              <div style={{ display: 'flex', alignItems: 'flex-end', gap: '12px' }}>
                <input ref={el => { stepRefs.current[3] = el }} type="email" placeholder="학번@학교메일.ac.kr" value={form.email} onChange={set('email')} required
                  autoComplete="email" aria-describedby="signup-email-school"
                  style={{ flex: 1, borderBottomColor: emailStep === 'verified' || emailSchool ? '#155724' : emailSchool === null ? '#c8102e' : undefined }} />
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
                <span role={emailFailed ? 'alert' : undefined} style={{ fontSize: '12px', color: emailStep === 'verified' ? '#155724' : emailFailed ? '#c8102e' : '#5a5a5a' }}>{emailMessage}</span>
              )}
              <span id="signup-email-school" aria-live="polite" style={{ fontSize: '12px', fontWeight: 600, color: emailSchool ? '#155724' : '#c8102e' }}>
                {emailSchool ? `${emailSchool} 메일이에요` : emailSchool === null ? '등록되지 않은 학교 메일이에요. 주소를 다시 확인해 주세요' : ''}
              </span>
              {unsupported && (
                <div style={{ marginTop: '4px', padding: '12px 14px', background: '#f5f5f5' }}>
                  {requestMessage ? (
                    <p role="status" style={{ fontSize: '13px' }}>{requestMessage}</p>
                  ) : (
                    <>
                      <p style={{ fontSize: '12px', color: '#5a5a5a', lineHeight: 1.6, marginBottom: '8px' }}>
                        주소가 맞는데 우리 학교가 없나요? 요청하면 학교 메일 주소를 확인한 뒤 추가해요. 메일 주소는 저장하지 않고 @ 뒷부분만 기록해요.
                      </p>
                      <button type="button" onClick={handleRequestSchool} className="btn btn-outline-dark" style={{ fontSize: '12px', padding: '8px 16px' }}>
                        우리 학교 추가 요청
                      </button>
                    </>
                  )}
                </div>
              )}
              {!emailMessage && emailStep !== 'verified' && revealed > 3 && (
                <span style={warnStyle}>이메일을 바꿨어요. 인증을 다시 해주세요.</span>
              )}
            </div>
            )}

            {/* 4단계: 생년월일 */}
            {revealed >= 4 && (
              <div className="form-group reveal-step">
                <label>생년월일</label>
                <input ref={el => { stepRefs.current[4] = el }} type="date" value={form.birthDate} onChange={set('birthDate')} max={maxBirthDate()} min="1900-01-01" required />
                <span style={{ fontSize: '12px', color: '#a0a0a0' }}>만 14세 이상만 가입할 수 있어요(과팅·학팅은 만 19세 이상). 가입 후에는 바꿀 수 없어요.</span>
                {form.birthDate && !birthOk && (
                  <span style={warnStyle}>{form.birthDate > maxBirthDate() ? '만 14세 이상만 가입할 수 있어요.' : '생년월일이 올바르지 않아요.'}</span>
                )}
              </div>
            )}

            {/* 5단계: 약관 + 가입하기 */}
            {revealed >= 5 && (<>
            <div className="form-group reveal-step">
              <label>약관 동의</label>
              <label style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '14px', fontWeight: '700', textTransform: 'none', letterSpacing: 0, cursor: 'pointer', paddingTop: '8px' }}>
                <input ref={el => { stepRefs.current[5] = el }} type="checkbox" checked={allAgreed} onChange={toggleAll} />
                전체 동의
              </label>
              {AGREEMENTS.map(({ key, title, summary, link }) => (
                <div key={key} style={{ paddingLeft: '4px', marginTop: '10px' }}>
                  <label style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '13px', textTransform: 'none', letterSpacing: 0, cursor: 'pointer' }}>
                    <input type="checkbox" checked={agreements[key]}
                      onChange={e => setAgreements(p => ({ ...p, [key]: e.target.checked }))} />
                    {title}
                  </label>
                  <p style={{ fontSize: '12px', color: '#a0a0a0', margin: '4px 0 0 24px', lineHeight: 1.5 }}>
                    {summary} <Link to={link} target="_blank" rel="noopener noreferrer" style={{ textDecoration: 'underline' }}>요약 보기</Link>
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

            {/* 앞 단계 조건이 깨졌거나 약관 미동의면 흐리게 표시(aria-disabled). 눌러도 가입하지 않고 빠진 항목만 안내 */}
            <button type="submit" className="btn btn-dark" disabled={loading}
              aria-disabled={!allStepsDone || !allAgreed}
              style={{ padding: '16px', fontSize: '13px', letterSpacing: '1.5px', marginTop: '8px',
                opacity: !allStepsDone || !allAgreed ? 0.4 : 1 }}>
              {loading ? '가입 중...' : '가입하기'}
            </button>
            </>)}
          </form>
        </div>
      </div>
    </div>
  )
}
