import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { signUp, checkId, sendEmailCode, verifyEmailCode, lookupSchool, requestSchoolBeforeSignup } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import CodeTimer, { useCodeTimer } from '../components/auth/CodeTimer'

// 서버와 같은 기준 (서버도 가입 요청에서 모두 다시 검사함)
const ID_RULE = /^[a-z0-9_]{4,20}$/
const PASSWORD_RULE = /^(?=.*[A-Za-z])(?=.*\d)[\x21-\x7E]{8,64}$/
const RESEND_SECONDS = 60

// 1단계 약관 (전문은 U8에서 초안 작성. 지금은 /terms, /privacy에 요약). 지금은 모두 필수, 선택 항목이 생기면 required: false
const AGREEMENTS = [
  { key: 'agreeAge14', title: '만 14세 이상입니다', summary: '만 14세 미만은 가입할 수 없어요. 과팅·학팅은 참여할 때 생년월일로 만 19세 이상인지 확인해요.', required: true },
  { key: 'agreeTermsOfService', title: '서비스 이용약관 동의', summary: 'UNIV3 서비스 이용 조건과 회원의 권리·의무에 동의합니다.', link: '/terms', required: true },
  { key: 'agreePrivacyCollection', title: '개인정보 수집·이용 동의', summary: '아이디, 학교 메일, 닉네임, 성별을 회원 관리와 매칭에 사용합니다. 생년월일은 과팅·학팅에 처음 참여할 때 받아요.', link: '/privacy', required: true },
  { key: 'agreeOverseasTransfer', title: '개인정보 국외 이전 동의', summary: 'AI 기능 이용 시 자기소개 등 일부 정보가 미국 소재 서버(AWS)에서 처리될 수 있습니다.', link: '/privacy', required: true },
]

const STEP_TITLES = { 1: '약관 동의', 2: '아이디·비밀번호', 3: '학교 메일 인증' }

const hintStyle = (ok) => ({ fontSize: '12px', color: ok ? 'var(--c-text)' : 'var(--c-sub2)' })
const warnStyle = { fontSize: '12px', color: 'var(--c-danger)' }

// 인증 코드 받기·확인 버튼: 입력칸 아래 한 줄을 다 씀. 글자가 커져도 줄바꿈되게 높이 대신 최소 높이
const fullButtonStyle = { width: '100%', height: 'auto', minHeight: 'var(--h-44)', padding: '8px 16px', whiteSpace: 'normal', textAlign: 'center' }

/**
 * 회원가입 (2026-12-09: 3단계)
 * 1 약관 동의(+ 만 14세 이상 본인 확인) → 2 아이디·비밀번호 → 3 학교 메일 인증 → 가입하기
 * - 개인정보를 받기 전에 동의부터. 위쪽에 1/3·2/3·3/3, "이전"으로 가도 입력값 유지 (새로고침하면 처음부터)
 * - 화면 단계는 서버 검증을 대신하지 않음: 가입 요청 한 번에 약관·아이디·비밀번호·가입 토큰을 보내고 서버가 다시 검사
 * - 닉네임·성별은 가입 후 온보딩, 생년월일은 과팅·학팅 첫 참여 때 (U5)
 */
export default function Register() {
  const [step, setStep] = useState(1)
  const [form, setForm] = useState({ id: '', pwd: '', email: '' })
  const [pwdConfirm, setPwdConfirm] = useState('')   // 비밀번호 확인 (프론트에서만 비교, 서버로 안 보냄)
  const [agreements, setAgreements] = useState(() => Object.fromEntries(AGREEMENTS.map(a => [a.key, false])))
  const [idStatus, setIdStatus] = useState(null)     // null(확인 전) | 'checking' | 'ok' | 'dup' | 'error'
  const headingRef = useRef(null)
  const firstRender = useRef(true)

  // 이메일 인증: idle(코드 전) → sent(코드 보냄) → verified(인증 완료, 가입 토큰 받음)
  const [emailStep, setEmailStep] = useState('idle')
  const [code, setCode] = useState('')
  const [signupToken, setSignupToken] = useState('')
  const [emailMessage, setEmailMessage] = useState('')
  const [emailFailed, setEmailFailed] = useState(false)       // 코드 받기·확인 실패 문구는 빨간색
  const [cooldown, setCooldown] = useState(0)
  const timer = useCodeTimer()   // 코드 유효 남은 시간 (서버가 보낸 초 기준)
  // 학교 메일로만 가입: 입력한 메일의 도메인이 등록된 학교인지 바로 표시 (도메인만 서버로 보냄, 입력이 멈추고 0.5초 뒤)
  const [emailSchool, setEmailSchool] = useState(undefined)   // undefined = 아직 모름, null = 등록 안 된 도메인, '○○대학교'
  const [unsupported, setUnsupported] = useState(false)       // 코드 받기에서 422 → "우리 학교 추가 요청" 버튼
  const [requestMessage, setRequestMessage] = useState('')

  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const navigate = useNavigate()
  const { login } = useAuth()

  useEffect(() => {
    const m = /^[^\s@]+@([^\s@]+\.[^\s@]{2,})$/.exec(form.email.trim())
    if (!m) { setEmailSchool(undefined); return }
    const timer = setTimeout(() => {
      lookupSchool(m[1].toLowerCase()).then(r => setEmailSchool(r.data.schoolName)).catch(() => setEmailSchool(undefined))
    }, 500)
    return () => clearTimeout(timer)
  }, [form.email])

  // 아이디 중복 확인: 형식이 맞으면 입력이 멈추고 0.5초 뒤 자동 (칸을 벗어날 때도 바로)
  const runCheckId = async (id) => {
    if (!ID_RULE.test(id)) return
    setIdStatus('checking')
    try {
      const res = await checkId(id)
      setIdStatus(cur => (cur === 'checking' ? (res.data ? 'ok' : 'dup') : cur))
    } catch {
      setIdStatus(cur => (cur === 'checking' ? 'error' : cur))
    }
  }
  useEffect(() => {
    if (!ID_RULE.test(form.id) || idStatus !== null) return
    const timer = setTimeout(() => runCheckId(form.id), 500)
    return () => clearTimeout(timer)
  }, [form.id, idStatus])

  // 인증 코드 다시 받기 대기 시간
  useEffect(() => {
    if (cooldown <= 0) return
    const timer = setTimeout(() => setCooldown(c => c - 1), 1000)
    return () => clearTimeout(timer)
  }, [cooldown])

  // 단계가 바뀌면 제목으로 포커스 (화면 읽기 프로그램이 새 단계를 읽음). 처음 열 때는 그대로
  useEffect(() => {
    if (firstRender.current) { firstRender.current = false; return }
    headingRef.current?.focus()
  }, [step])

  const handleSendCode = async () => {
    if (!form.email) return
    setEmailMessage('')
    setUnsupported(false)
    setEmailFailed(false)
    setRequestMessage('')
    try {
      const res = await sendEmailCode(form.email)
      setEmailStep('sent')
      setCode('')
      setCooldown(RESEND_SECONDS)
      timer.start(res.data.expiresInSeconds)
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
    if (!code || timer.expired) return
    try {
      const res = await verifyEmailCode(form.email, code)
      setSignupToken(res.data.signupToken)
      setEmailStep('verified')
      timer.stop()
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
  const idFormatOk = ID_RULE.test(form.id)
  const pwdOk = PASSWORD_RULE.test(form.pwd)
  const pwdConfirmOk = pwdConfirm !== '' && pwdConfirm === form.pwd

  const requiredAgreed = AGREEMENTS.filter(a => a.required).every(a => agreements[a.key])
  const allAgreed = AGREEMENTS.every(a => agreements[a.key])
  const toggleAll = () => {
    const next = !allAgreed
    setAgreements(Object.fromEntries(AGREEMENTS.map(a => [a.key, next])))
  }

  const canNext = { 1: requiredAgreed, 2: idFormatOk && idStatus === 'ok' && pwdOk && pwdConfirmOk, 3: emailStep === 'verified' }

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (step < 3) {
      if (canNext[step]) { setError(''); setStep(s => s + 1) }
      return
    }
    if (!canNext[3]) return
    setError('')
    setLoading(true)
    try {
      await signUp({ ...form, signupToken, ...agreements })
    } catch (err) {
      setError(err.response?.data?.message || '회원가입에 실패했습니다.')
      setLoading(false)
      return
    }
    // 가입 성공 → 방금 입력한 아이디·비밀번호로 바로 로그인해서 온보딩(닉네임 → 성별)으로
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
      timer.stop()
      setSignupToken('')
      setCode('')
      setEmailMessage('')
      setEmailFailed(false)
      setUnsupported(false)
      setRequestMessage('')
    }
  }

  const idMessage = !form.id ? null
    : !idFormatOk ? { ok: false, text: '영문 소문자·숫자·밑줄(_)로 4~20자로 만들어 주세요.' }
    : idStatus === 'checking' ? { ok: null, text: '확인 중...' }
    : idStatus === 'ok' ? { ok: true, text: '✓ 사용할 수 있는 아이디예요' }
    : idStatus === 'dup' ? { ok: false, text: '이미 사용 중이거나 쓸 수 없는 아이디예요.' }
    : idStatus === 'error' ? { ok: false, text: '확인하지 못했어요. 잠시 후 다시 시도해 주세요.' }
    : null

  return (
    <div className="auth-layout" style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', minHeight: '100vh' }}>
      {/* Left: 폼이 길어져도 늘어나지 않게 화면 높이로 고정하고 스크롤해도 제자리 (sticky) */}
      <div className="auth-layout-left ui-card-dark" style={{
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
          <p style={{ fontSize: 'var(--fs-13)', fontWeight: 'var(--fw-strong)', letterSpacing: '3px', opacity: 0.6, marginBottom: '16px' }}>
            UNIV3
          </p>
          <h1 style={{ fontSize: 'clamp(32px, 3.6vw, 44px)', fontWeight: 'var(--fw-title)', color: 'var(--c-white)', letterSpacing: '-1px', lineHeight: 1.15 }}>
            우리 학교 생활을<br />시작하세요
          </h1>
        </div>
        <p style={{ fontSize: 'var(--fs-12)', color: 'rgba(255,255,255,0.5)' }}>© 2026 UNIV3</p>
      </div>

      {/* Right */}
      <div className="auth-layout-right" style={{
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: '0',
        overflowY: 'auto',
      }}>
        <div className="ui-card auth-card">
          <h2 style={{ fontSize: 'var(--fs-22)', fontWeight: 'var(--fw-title)', letterSpacing: '-0.4px', marginBottom: '6px' }}>회원가입</h2>
          <p className="ui-meta" style={{ fontSize: 'var(--fs-14)', marginBottom: '24px' }}>
            이미 계정이 있으신가요?{' '}
            <Link to="/login" style={{ color: 'var(--c-text)', fontWeight: 'var(--fw-strong)', textDecoration: 'underline', textUnderlineOffset: '3px' }}>로그인</Link>
          </p>

          {/* 단계 표시 */}
          <div style={{ marginBottom: '28px' }}>
            <div aria-hidden="true" style={{ display: 'flex', gap: '4px', marginBottom: '10px' }}>
              {[1, 2, 3].map(n => <span key={n} style={{ flex: 1, height: '3px', background: n <= step ? 'var(--c-text)' : 'rgba(0,0,0,0.1)', borderRadius: '2px' }} />)}
            </div>
            <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', fontWeight: 'var(--fw-strong)', marginBottom: '6px' }}>{step} / 3</p>
            <h3 ref={headingRef} tabIndex={-1} style={{ fontSize: '18px', fontWeight: '700', outline: 'none' }}>{STEP_TITLES[step]}</h3>
          </div>

          {/* noValidate: 브라우저 기본 말풍선 대신 칸 아래 안내 */}
          <form onSubmit={handleSubmit} noValidate style={{ display: 'flex', flexDirection: 'column', gap: '28px' }}>
            {step === 1 && (
              <div className="form-group">
                <label style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '15px', fontWeight: '700', textTransform: 'none', letterSpacing: 0, cursor: 'pointer', paddingBottom: '12px', borderBottom: '1px solid rgba(0,0,0,0.08)' }}>
                  <input type="checkbox" checked={allAgreed} onChange={toggleAll} />
                  전체 동의
                </label>
                {AGREEMENTS.map(({ key, title, summary, link, required }) => (
                  <div key={key} style={{ paddingLeft: '4px', marginTop: '12px' }}>
                    <label style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '14px', textTransform: 'none', letterSpacing: 0, cursor: 'pointer' }}>
                      <input type="checkbox" checked={agreements[key]}
                        onChange={e => setAgreements(p => ({ ...p, [key]: e.target.checked }))} />
                      <span><span style={{ color: required ? 'var(--c-text)' : 'var(--c-sub2)', fontWeight: 700 }}>{required ? '(필수)' : '(선택)'}</span> {title}</span>
                    </label>
                    <p style={{ fontSize: '12px', color: 'var(--c-sub2)', margin: '4px 0 0 24px', lineHeight: 1.5 }}>
                      {summary}{link && <> <Link to={link} target="_blank" rel="noopener noreferrer" style={{ textDecoration: 'underline' }}>요약 보기</Link></>}
                    </p>
                  </div>
                ))}
              </div>
            )}

            {step === 2 && (<>
              <div className="form-group">
                <label htmlFor="signup-id">아이디</label>
                <input id="signup-id" type="text" placeholder="영문 소문자·숫자·밑줄 4~20자" value={form.id} onChange={set('id')}
                  onBlur={() => { if (idStatus === null) runCheckId(form.id) }}
                  autoComplete="username" autoCapitalize="none" spellCheck={false} maxLength={20} required aria-describedby="signup-id-msg"
                  style={{ borderBottomColor: idStatus === 'ok' ? 'var(--c-text)' : idMessage?.ok === false ? 'var(--c-danger)' : undefined }} />
                <span id="signup-id-msg" aria-live="polite" style={idMessage?.ok === false ? warnStyle : hintStyle(idMessage?.ok)}>{idMessage?.text}</span>
              </div>

              <div className="form-group">
                <label htmlFor="signup-pwd">비밀번호</label>
                <input id="signup-pwd" type="password" placeholder="8~64자, 영문과 숫자 포함" value={form.pwd} onChange={set('pwd')} autoComplete="new-password" required />
                <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap' }}>
                  {pwdRules.map(rule => (
                    <span key={rule.label} style={hintStyle(rule.ok)}>{rule.ok ? '✓' : '·'} {rule.label}</span>
                  ))}
                </div>
              </div>

              <div className="form-group">
                <label htmlFor="signup-pwd2">비밀번호 확인</label>
                <input id="signup-pwd2" type="password" placeholder="비밀번호를 한 번 더 입력" value={pwdConfirm} onChange={e => setPwdConfirm(e.target.value)} autoComplete="new-password" required />
                {pwdConfirm && !pwdConfirmOk && <span style={warnStyle}>비밀번호가 일치하지 않아요.</span>}
                {pwdConfirmOk && <span style={hintStyle(true)}>✓ 비밀번호가 일치해요</span>}
              </div>
            </>)}

            {step === 3 && (
              <div className="form-group">
                <label htmlFor="signup-email">학교 메일</label>
                <span style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>학교 메일로 가입해요 (예: 학번@학교메일.ac.kr)</span>
                {/* 입력칸과 버튼을 세로로 (좁은 폰·큰 글자에서 버튼이 화면 밖으로 밀리지 않게) */}
                <div style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
                  <input id="signup-email" type="email" placeholder="학번@학교메일.ac.kr" value={form.email} onChange={set('email')} required
                    autoComplete="email" aria-describedby="signup-email-school"
                    style={{ width: '100%', minWidth: 0, borderBottomColor: emailStep === 'verified' || emailSchool ? 'var(--c-text)' : emailSchool === null ? 'var(--c-danger)' : undefined }} />
                  {emailStep !== 'verified' && (
                    <button type="button" onClick={handleSendCode} disabled={cooldown > 0} className="ui-btn soft" style={fullButtonStyle}>
                      {cooldown > 0 ? `코드 다시 받기 (${cooldown}초 뒤 가능)` : emailStep === 'sent' ? '코드 다시 받기' : '인증 코드 받기'}
                    </button>
                  )}
                </div>
                {emailStep === 'sent' && (
                  <div style={{ display: 'flex', flexDirection: 'column', gap: '8px', marginTop: '4px' }}>
                    <label htmlFor="signup-code" className="sr-only">인증 코드</label>
                    <input id="signup-code" type="text" inputMode="numeric" placeholder="인증 코드 6자리" maxLength={6} autoComplete="one-time-code"
                      value={code} onChange={e => setCode(e.target.value.replace(/\D/g, ''))} style={{ width: '100%', minWidth: 0 }} />
                    <button type="button" onClick={handleVerifyCode} disabled={timer.expired} className="ui-btn soft" style={fullButtonStyle}>확인</button>
                    <CodeTimer left={timer.left} />
                  </div>
                )}
                {emailMessage && (
                  <span role={emailFailed ? 'alert' : undefined} style={{ fontSize: '12px', color: emailStep === 'verified' ? 'var(--c-text)' : emailFailed ? 'var(--c-danger)' : 'var(--c-sub2)' }}>{emailMessage}</span>
                )}
                <span id="signup-email-school" aria-live="polite" style={{ fontSize: '12px', fontWeight: 600, color: emailSchool ? 'var(--c-text)' : 'var(--c-danger)' }}>
                  {emailSchool ? `${emailSchool} 메일이에요` : emailSchool === null ? '등록되지 않은 학교 메일이에요. 주소를 다시 확인해 주세요' : ''}
                </span>
                {unsupported && (
                  <div className="mm-soft-box" style={{ marginTop: '4px' }}>
                    {requestMessage ? (
                      <p role="status" style={{ fontSize: '13px' }}>{requestMessage}</p>
                    ) : (
                      <>
                        <p style={{ fontSize: '12px', color: 'var(--c-sub2)', lineHeight: 1.6, marginBottom: '8px' }}>
                          주소가 맞는데 우리 학교가 없나요? 요청하면 학교 메일 주소를 확인한 뒤 추가해요. 메일 주소는 저장하지 않고 @ 뒷부분만 기록해요.
                        </p>
                        <button type="button" onClick={handleRequestSchool} className="ui-btn soft sm">
                          우리 학교 추가 요청
                        </button>
                      </>
                    )}
                  </div>
                )}
              </div>
            )}

            {error && <p role="alert" style={{ fontSize: '13px', color: 'var(--c-danger)' }}>{error}</p>}

            <div style={{ display: 'flex', gap: '8px' }}>
              {step > 1 && (
                <button type="button" onClick={() => { setError(''); setStep(s => s - 1) }} className="btn btn-outline-dark"
                  style={{ padding: '16px 20px', fontSize: '13px' }}>
                  이전
                </button>
              )}
              <button type="submit" className="btn btn-dark" disabled={!canNext[step] || loading}
                style={{ flex: 1, padding: '16px', fontSize: '13px', letterSpacing: '1.5px', opacity: !canNext[step] ? 0.4 : 1 }}>
                {step < 3 ? '다음' : loading ? '가입 중...' : '가입하기'}
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  )
}
