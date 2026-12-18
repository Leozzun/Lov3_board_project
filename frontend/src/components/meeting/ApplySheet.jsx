import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getMyInfo, getMeetingStats, enterBirthDate, updateMyInfo, applyMeeting, cancelMeetingApplication } from '../../api/axios'
import { formatMeetingTime } from '../../utils/meeting'
import DepartmentInput from '../school/DepartmentInput'

/**
 * 미팅 신청 창 (U5-2, SPEC 9-3)
 * - 신청 인원: 짝 찾는 중인 사람 수. 3명 이상인 과·학교만 이름, 우리 과도 3명 미만이면 "3명 미만", 성별 숫자는 없음
 * - 처음 신청이면 생년월일(한 번만), 과팅인데 학과가 비었으면 학과를 여기서 입력
 * - 신청 뒤: 바로 매칭되면 결과 보기, 모임 시각에 수업이 있으면 경고(막지 않음, 원하면 취소), 시간표가 없으면 안내 한 줄
 */
export default function ApplySheet({ meeting, onClose, onDone }) {
  const dept = meeting.kind === 'DEPT'
  const [info, setInfo] = useState(null)
  const [stats, setStats] = useState(null)
  const [birthDate, setBirthDate] = useState('')
  const [department, setDepartment] = useState({ name: '', departmentId: null })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [result, setResult] = useState(null)

  useEffect(() => {
    Promise.all([getMyInfo(), getMeetingStats(meeting.meetingId)])
      .then(([i, s]) => { setInfo(i.data); setStats(s.data); setDepartment({ name: i.data.department || '', departmentId: i.data.departmentId ?? null }) })
      .catch(err => setError(err.response?.data?.message || '정보를 불러오지 못했어요.'))
  }, [meeting.meetingId])

  const needBirth = info && !info.birthDate
  const needDept = info && dept && !info.department
  const noPhoto = info && (!info.photos || info.photos.length === 0)
  const closed = stats?.myGenderClosed

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError('')
    try {
      if (needBirth) await enterBirthDate(birthDate)
      if (needDept) await updateMyInfo({ department: department.name.trim(), departmentId: department.departmentId })
      const r = (await applyMeeting(meeting.meetingId)).data
      setResult(r)
    } catch (err) {
      setError(err.response?.data?.message || '신청하지 못했어요. 잠시 후 다시 시도해 주세요.')
      if (needBirth || needDept) getMyInfo().then(i => setInfo(i.data)).catch(() => {})
    } finally {
      setBusy(false)
    }
  }

  const undo = async () => {
    setBusy(true)
    try {
      await cancelMeetingApplication(result.applicationId)
      onDone('신청을 취소했어요')
    } catch (err) {
      setError(err.response?.data?.message || '취소하지 못했어요.')
      setBusy(false)
    }
  }

  return (
    <div className="modal-overlay tt-sheet-overlay" onClick={busy ? undefined : () => (result ? onDone() : onClose())}>
      <div className="modal tt-sheet" role="dialog" aria-modal="true" aria-labelledby="apply-title" onClick={e => e.stopPropagation()}>
        <h2 id="apply-title" className="modal-title" style={{ marginBottom: '4px' }}>{meeting.teamSize}:{meeting.teamSize} {dept ? '과팅' : '학팅'} 신청</h2>
        <p className="ui-meta" style={{ marginBottom: '16px' }}>{formatMeetingTime(meeting.meetAt)}에 만나요 · 신청 마감 {formatMeetingTime(meeting.applyEnd)}</p>

        {result ? (
          <div>
            {result.status === 'MATCHED' ? (
              <>
                <p style={{ fontSize: 'var(--fs-18)', fontWeight: 'var(--fw-title)', marginBottom: '6px' }}>바로 매칭됐어요!</p>
                <p className="ui-meta" style={{ marginBottom: '16px' }}>상대 팀 프로필은 매칭 결과에서 볼 수 있어요. 안내 메일도 보냈어요.</p>
              </>
            ) : (
              <>
                <p style={{ fontSize: 'var(--fs-18)', fontWeight: 'var(--fw-title)', marginBottom: '6px' }}>신청했어요</p>
                <p className="ui-meta" style={{ marginBottom: '16px' }}>상대 팀이 모이면 바로 매칭되고 메일로 알려 드려요. 짝이 생기기 전에는 언제든 취소할 수 있어요.</p>
              </>
            )}
            {result.classNotice === 'CLASS' && (
              <div role="alert" className="ui-warn" style={{ fontSize: 'var(--fs-14)', marginBottom: '12px', lineHeight: 1.5 }}>
                모임 시각에 수업이 있어요. 그래도 괜찮으면 그대로 두세요.
                {result.status === 'WAITING' && (
                  <button type="button" className="ui-btn soft sm" disabled={busy} onClick={undo} style={{ display: 'flex', marginTop: '8px' }}>신청 취소하기</button>
                )}
              </div>
            )}
            {result.classNotice === 'NO_TIMETABLE' && (
              <p className="ui-meta" style={{ marginBottom: '12px' }}>시간표를 넣으면 모임 시각에 수업이 있는지 알려 드려요. <Link to="/timetable">시간표 넣기</Link></p>
            )}
            {error && <p role="alert" className="ui-error" style={{ marginBottom: '12px' }}>{error}</p>}
            <div style={{ display: 'flex', gap: '8px', justifyContent: 'flex-end' }}>
              {result.matchId && <Link to={`/meetings/matches/${result.matchId}`} className="ui-btn primary">매칭 결과 보기</Link>}
              <button type="button" className="ui-btn soft" onClick={() => onDone()}>닫기</button>
            </div>
          </div>
        ) : !info || !stats ? (
          error ? <p role="alert" className="ui-error">{error}</p> : <div className="loading">불러오는 중</div>
        ) : (
          <form onSubmit={submit}>
            <StatsBox stats={stats} dept={dept} />

            {noPhoto && (
              <p role="alert" className="ui-error" style={{ margin: '12px 0' }}>대표 사진이 있어야 신청할 수 있어요. <Link to="/mypage">프로필에서 사진 올리기</Link></p>
            )}
            {closed && (
              <p role="alert" className="ui-error" style={{ margin: '12px 0' }}>이 모임은 신청이 마감됐어요. 다른 형태를 골라 보세요.</p>
            )}
            {needBirth && (
              <div className="form-group" style={{ marginTop: '16px' }}>
                <label htmlFor="apply-birth">생년월일 (한 번만 입력해요)</label>
                <input id="apply-birth" type="date" required value={birthDate} max={new Date().toISOString().slice(0, 10)} onChange={e => setBirthDate(e.target.value)} />
                <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', marginTop: '4px' }}>미팅은 만 19세 이상만 신청할 수 있어요. 입력한 뒤에는 관리자만 바꿀 수 있어요.</p>
              </div>
            )}
            {needDept && (
              <div className="form-group" style={{ marginTop: '16px' }}>
                <label htmlFor="apply-dept">학과</label>
                <DepartmentInput id="apply-dept" required value={department} onChange={setDepartment} placeholder="예: 컴퓨터소프트웨어과" />
                <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', marginTop: '4px' }}>과팅은 같은 과 사람들끼리 한 팀이 되고, 상대 팀은 다른 과예요. 프로필에서도 바꿀 수 있어요.</p>
              </div>
            )}
            {error && <p role="alert" className="ui-error" style={{ margin: '12px 0' }}>{error}</p>}
            <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', margin: '16px 0 12px', lineHeight: 1.6 }}>
              한 주에 미팅 하나만 신청할 수 있어요. 매칭되면 가장 먼저 신청한 사람이 대표가 되어 오픈채팅 링크를 올려요.
            </p>
            <div style={{ display: 'flex', gap: '8px', justifyContent: 'flex-end' }}>
              <button type="button" className="ui-btn soft" onClick={onClose} disabled={busy}>닫기</button>
              <button type="submit" className="ui-btn primary" disabled={busy || noPhoto || closed}>{busy ? '신청 중' : '신청하기'}</button>
            </div>
          </form>
        )}
      </div>
    </div>
  )
}

// 신청 인원 (성별 숫자 없음)
function StatsBox({ stats, dept }) {
  const unit = dept ? '과' : '학교'
  return (
    <div className="ui-card sm" style={{ padding: '14px' }}>
      <p style={{ fontSize: 'var(--fs-15)', fontWeight: 'var(--fw-strong)', marginBottom: '6px' }}>지금 {stats.total}명이 짝을 찾고 있어요</p>
      {stats.myGroup && (
        <p style={{ fontSize: 'var(--fs-13)', color: 'var(--c-sub1)', marginBottom: '6px' }}>
          우리 {unit}({stats.myGroup}) {stats.myGroupUnder3 ? '3명 미만' : `${stats.myGroupCount}명`}
        </p>
      )}
      {(stats.groups.length > 0 || stats.otherCount > 0) && (
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '4px' }}>
          {stats.groups.map(g => <span key={g.label} className="ui-badge" style={{ background: 'var(--c-shade)' }}>{g.label} {g.count}명</span>)}
          {stats.otherCount > 0 && <span className="ui-badge" style={{ background: 'var(--c-shade)', color: 'var(--c-sub2)' }}>그 밖의 {unit} {stats.otherCount}명</span>}
        </div>
      )}
      <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', marginTop: '8px' }}>신청한 사람을 알아볼 수 없게 3명 이상인 {unit}만 이름을 보여요.</p>
    </div>
  )
}
