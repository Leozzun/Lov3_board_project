import { useEffect, useState } from 'react'
import { getMySchool, sendSchoolCode, verifySchoolCode, verifyWithSignupEmail, requestSchool } from '../../api/axios'
import { useAuth } from '../../contexts/AuthContext'
import CodeTimer, { useCodeTimer } from '../auth/CodeTimer'

/**
 * 학교 인증 폼 (학교 인증 전 계정 화면·프로필 학교 카드 공용, U2)
 * - 가입 이메일이 학교 메일이면 "이 메일로 학교 인증" 버튼 (코드 없이)
 * - 아니면 학교 메일 입력 → 코드 받기 → 코드 입력
 * - 지원 안 하는 학교(서버 422)면 "추가 요청하기" (메일의 @ 뒷부분만 기록)
 * - 성공하면 로그인 정보(schoolVerified·schoolName)를 갱신하고 onVerified(내 학교 응답) 호출
 */
const errorText = { fontSize: '13px', color: 'var(--c-danger)', marginTop: '8px' }
// 긴 학교 이름·큰 글자에서 버튼이 카드 밖으로 나가지 않게 줄바꿈
const wrapButton = { height: 'auto', minHeight: 'var(--h-44)', padding: '8px 16px', whiteSpace: 'normal', maxWidth: '100%', textAlign: 'center' }
const noteText = { fontSize: '12px', color: 'var(--c-sub2)', lineHeight: 1.7 }

export default function SchoolVerificationForm({ onVerified, school: initialSchool }) {
  const { updateMember } = useAuth()
  const [school, setSchool] = useState(initialSchool || null)
  const [email, setEmail] = useState('')
  const [code, setCode] = useState('')
  const [sentTo, setSentTo] = useState(null)       // { email, schoolName } 코드를 보낸 메일
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [unsupported, setUnsupported] = useState(false)    // 지원 안 하는 학교 → 추가 요청 버튼
  const [requested, setRequested] = useState('')
  const timer = useCodeTimer()   // 코드 유효 남은 시간 (서버가 보낸 초 기준)

  useEffect(() => {
    if (!initialSchool) getMySchool().then(r => setSchool(r.data)).catch(() => {})
  }, [initialSchool])

  const run = async (action) => {
    setBusy(true)
    setError('')
    setUnsupported(false)
    try {
      await action()
    } catch (err) {
      setUnsupported(err.response?.status === 422)
      setError(err.response?.data?.message || '처리하지 못했어요. 잠시 후 다시 시도해 주세요.')
    } finally {
      setBusy(false)
    }
  }

  const done = (data) => {
    updateMember({ schoolVerified: true, schoolName: data.schoolName })
    onVerified?.(data)
  }

  const handleSend = (e) => {
    e.preventDefault()
    run(async () => {
      const res = await sendSchoolCode(email)
      setSentTo({ email: email.trim(), schoolName: res.data.schoolName })
      setCode('')
      setMessage(res.data.message)
      timer.start(res.data.expiresInSeconds)
    })
  }

  const handleVerify = (e) => {
    e.preventDefault()
    if (timer.expired) return
    run(async () => done((await verifySchoolCode(sentTo.email, code)).data))
  }

  const handleRequest = () => run(async () => {
    const res = await requestSchool(email)
    setRequested(res.data.message)
  })

  const handleSignupEmail = () => run(async () => done((await verifyWithSignupEmail()).data))

  return (
    <div>
      {school?.signupEmailSchoolName && !sentTo && (
        <div className="mm-soft-box" style={{ marginBottom: '20px' }}>
          <p style={{ fontSize: '14px', marginBottom: '10px' }}>
            가입한 이메일이 <b>{school.signupEmailSchoolName}</b> 메일이에요.
          </p>
          <button type="button" onClick={handleSignupEmail} disabled={busy} className="ui-btn primary">
            이 메일로 학교 인증
          </button>
        </div>
      )}

      {!sentTo ? (
        <form onSubmit={handleSend}>
          <div className="form-group">
            <label htmlFor="school-email">학교 메일</label>
            <input id="school-email" type="email" value={email} onChange={e => { setEmail(e.target.value); setRequested(''); setUnsupported(false) }} required maxLength={50}
              placeholder="학번@학교메일.ac.kr" autoComplete="email" style={{ marginTop: '6px' }} />
          </div>
          <p style={{ ...noteText, marginTop: '8px' }}>
            학교 메일로 받은 6자리 코드를 넣으면 인증돼요. 인증에 쓴 메일은 원문 대신 해시로만 남겨서, 같은 메일로 다른 계정을 인증하지 못하게 확인해요. 가입 메일은 계정 확인·안내 메일용으로 따로 저장돼 있고 다른 회원에게 보이지 않아요.
          </p>
          {error && <p role="alert" style={errorText}>{error}</p>}
          {unsupported && !requested && (
            <div className="mm-soft-box" style={{ marginTop: '10px' }}>
              <p style={{ fontSize: '13px', marginBottom: '8px' }}>우리 학교가 없나요? 요청하면 학교 메일 주소를 확인한 뒤 추가해요. 메일 주소는 저장하지 않고 @ 뒷부분만 기록해요.</p>
              <button type="button" onClick={handleRequest} disabled={busy} className="ui-btn soft sm">
                추가 요청하기
              </button>
            </div>
          )}
          {requested && <p role="status" style={{ ...noteText, marginTop: '10px', color: 'var(--c-text)' }}>{requested}</p>}
          <button type="submit" disabled={busy} className="ui-btn primary" style={{ marginTop: '12px' }}>
            {busy ? '보내는 중...' : '인증 코드 받기'}
          </button>
        </form>
      ) : (
        <form onSubmit={handleVerify}>
          <p style={{ ...noteText, marginBottom: '12px' }}>{message}</p>
          <div className="form-group">
            <label htmlFor="school-code" style={{ overflowWrap: 'anywhere' }}>인증 코드 ({sentTo.email})</label>
            <input id="school-code" value={code} onChange={e => setCode(e.target.value.replace(/\D/g, ''))} required inputMode="numeric"
              maxLength={6} placeholder="6자리 숫자" autoComplete="one-time-code" style={{ marginTop: '6px' }} />
            <CodeTimer left={timer.left} />
          </div>
          {error && <p role="alert" style={errorText}>{error}</p>}
          <div style={{ display: 'flex', gap: '8px', marginTop: '12px', flexWrap: 'wrap' }}>
            <button type="submit" disabled={busy || code.length !== 6 || timer.expired} className="ui-btn primary" style={wrapButton}>
              {busy ? '확인 중...' : `${sentTo.schoolName} 인증하기`}
            </button>
            <button type="button" disabled={busy} className="ui-btn soft" style={wrapButton}
              onClick={() => { setSentTo(null); setError(''); setMessage(''); timer.stop() }}>
              메일 다시 입력
            </button>
          </div>
        </form>
      )}
    </div>
  )
}
