import { useEffect, useState } from 'react'
import {
  adminGetMeetings, adminCreateMeeting, adminUpdateMeeting, adminOpenMeeting, adminCancelMeeting, adminDeleteMeeting, adminHideMeeting, adminUnhideMeeting, adminCreateMeetingDrafts, adminGetSchools,
} from '../../api/axios'
import { formatMeetingTime, canDeleteMeeting, canHideMeeting } from '../../utils/meeting'
import { loadFeatures } from '../../utils/features'
import DevPanel, { DevMeetingDetail } from './DevPanel'
import MeetingStatsPanel from './MeetingStatsPanel'
import MeetingCafesPanel from './MeetingCafesPanel'
import { useConfirm } from '../ui/ConfirmDialog'

// 관리자: 모임 관리 (U5-1, SPEC 9-2)
// - 과팅 초안은 매주 월요일 09:00에 "미팅 켜기"한 학교마다 자동 생성(2:2·3:3·4:4) → 여기서 고치고 승인하면 모집 시작
// - 학팅은 여기서 학교 2곳 이상을 골라 등록 → 승인
// - 승인 안 된 초안은 모집 마감 시각이 지나면 자동으로 취소
const STATUS_LABEL = { DRAFT: '초안', OPEN: '모집 중', CLOSED: '마감', DONE: '끝', CANCELED: '취소' }
const STATUS_COLOR = { DRAFT: 'var(--c-text)', OPEN: 'var(--c-text)', CLOSED: 'var(--c-sub2)', DONE: 'var(--c-sub2)', CANCELED: 'var(--c-text)' }   // 2026-12-16: 상태 글자는 검정 굵게, 빨강은 마지막 파괴 버튼만
const FILTERS = [{ key: '', label: '지난주부터' }, { key: 'DRAFT', label: '초안' }, { key: 'OPEN', label: '모집 중' }, { key: 'CLOSED', label: '마감' }, { key: 'HIDDEN', label: '숨긴 모임 보기' }]
const small = { fontSize: 'var(--fs-12)', padding: '6px 10px' }

// "2026-12-25T18:00:00" → datetime-local 값 "2026-12-25T18:00"
const toInput = (v) => (v ? v.slice(0, 16) : '')

export default function MeetingManager({ showToast }) {
  const [confirmEl, confirm] = useConfirm()
  const [filter, setFilter] = useState('')
  const [meetings, setMeetings] = useState([])
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [editing, setEditing] = useState(null)          // { meetingId, status, meetAt, applyEnd, genderCap, intro }
  const [creating, setCreating] = useState(false)
  const [devTools, setDevTools] = useState(false)       // dev 프로필에서만 (GET /features)
  const [statsOpen, setStatsOpen] = useState(null)      // 숫자를 펼친 모임
  const [devOpen, setDevOpen] = useState(null)          // dev: 신청·매칭 목록을 펼친 모임
  const [cafesOpen, setCafesOpen] = useState(null)      // 추천 카페를 펼친 모임 (U5-3)

  useEffect(() => { loadFeatures().then(f => setDevTools(!!f.devTools)).catch(() => {}) }, [])

  const load = (f = filter) => {
    setLoading(true);
    (f === 'HIDDEN' ? adminGetMeetings(null, true) : adminGetMeetings(f)).then(r => setMeetings(r.data)).catch(() => showToast('목록을 불러오지 못했습니다')).finally(() => setLoading(false))
  }
  useEffect(() => { load(filter) }, [filter])   // eslint-disable-line react-hooks/exhaustive-deps

  const run = async (action, doneMessage) => {
    setBusy(true)
    try {
      await action()
      if (doneMessage) showToast(doneMessage)
      load()
    } catch (err) {
      showToast(err.response?.data?.message || '처리에 실패했습니다')
    } finally {
      setBusy(false)
    }
  }

  const drafts = meetings.filter(m => m.status === 'DRAFT')

  const openAll = async () => {
    if (!(await confirm({ title: `초안 ${drafts.length}개를 모두 승인할까요?`, message: '승인하면 바로 모집이 시작돼요.', confirmLabel: '모두 승인' }))) return
    run(async () => {
      let ok = 0
      for (const m of drafts) {
        try { await adminOpenMeeting(m.meetingId); ok++ } catch { /* 마감이 지난 초안 등은 건너뜀 */ }
      }
      showToast(`${ok}개 승인${ok < drafts.length ? ` (${drafts.length - ok}개는 확인 필요)` : ''}`)
    })
  }

  const save = (e) => {
    e.preventDefault()
    const data = { genderCap: Number(editing.genderCap), intro: editing.intro }
    if (editing.status === 'DRAFT') {
      data.meetAt = editing.meetAt
      if (editing.applyEnd) data.applyEnd = editing.applyEnd
    }
    run(async () => { await adminUpdateMeeting(editing.meetingId, data); setEditing(null) }, '저장했습니다')
  }

  return (
    <div>
      {confirmEl}
      <p style={{ fontSize: '13px', color: 'var(--c-sub2)', lineHeight: 1.7, marginBottom: '16px' }}>
        과팅 초안은 매주 월요일 09:00에 학교 관리 탭에서 <b>미팅 켜기</b>한 학교마다 만들어져요(다음 주 금요일 18:00, 마감 이틀 전).
        승인하면 모집이 시작되고, 승인하지 않은 초안은 마감 시각이 지나면 자동으로 취소돼요.
      </p>

      <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginBottom: '16px' }}>
        <button type="button" className="btn btn-outline-dark" disabled={busy} style={small}
          onClick={() => run(async () => showToast(`초안 ${(await adminCreateMeetingDrafts()).data.created}개를 만들었습니다`))}>다음 주 초안 지금 만들기</button>
        <button type="button" className="btn btn-dark" disabled={busy || drafts.length === 0} style={small} onClick={openAll}>초안 모두 승인 ({drafts.length})</button>
        <button type="button" className="btn btn-outline-dark" disabled={busy} style={small} onClick={() => setCreating(c => !c)}>{creating ? '등록 닫기' : '+ 학팅·과팅 직접 등록'}</button>
      </div>

      {devTools && <DevPanel showToast={showToast} />}

      {creating && <CreateForm busy={busy} onCancel={() => setCreating(false)}
        onSubmit={(data) => run(async () => { await adminCreateMeeting(data); setCreating(false) }, '초안으로 등록했습니다. 확인 후 승인해 주세요')} />}

      <div className="ui-chips" style={{ marginBottom: '12px', flexWrap: 'wrap' }}>
        {FILTERS.map(f => (
          <button key={f.key} type="button" className="ui-chip" aria-pressed={filter === f.key} onClick={() => setFilter(f.key)}>{f.label}</button>
        ))}
      </div>

      {loading ? <div className="loading">불러오는 중</div> : meetings.length === 0 ? (
        <p style={{ fontSize: '13px', color: 'var(--c-sub2)', padding: '24px 0' }}>모임이 없어요.</p>
      ) : (
        <div style={{ borderTop: '1px solid rgba(0,0,0,0.08)' }}>
          {meetings.map(m => (
            <div key={m.meetingId} style={{ padding: '16px 0', borderBottom: '1px solid rgba(0,0,0,0.08)', opacity: ['DONE', 'CANCELED'].includes(m.status) ? 0.6 : 1 }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '10px', flexWrap: 'wrap', marginBottom: '6px' }}>
                <span style={{ fontSize: 'var(--fs-12)', fontWeight: 700, color: STATUS_COLOR[m.status] }}>{STATUS_LABEL[m.status]}</span>
                <span style={{ fontSize: '15px', fontWeight: 700 }}>{m.kind === 'DEPT' ? '과팅' : '학팅'} {m.teamSize}:{m.teamSize}</span>
                <span style={{ fontSize: '13px' }}>{m.schools.map(s => s.schoolName).join(' × ')}</span>
                {!m.auto && <span style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)' }}>직접 등록</span>}
              </div>
              <p style={{ fontSize: '12px', color: 'var(--c-sub2)', marginBottom: '6px' }}>
                만남 {formatMeetingTime(m.meetAt)} · 마감 {formatMeetingTime(m.applyEnd)} · 성별 정원 {m.genderCap}명
              </p>
              {m.intro && <p style={{ fontSize: '13px', color: 'var(--c-sub1)', marginBottom: '8px', whiteSpace: 'pre-wrap' }}>{m.intro}</p>}
              {m.status !== 'DRAFT' && (
                <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginBottom: '8px' }}>
                  <button type="button" className="btn btn-outline-dark" style={small} aria-expanded={statsOpen === m.meetingId}
                    onClick={() => setStatsOpen(o => o === m.meetingId ? null : m.meetingId)}>{statsOpen === m.meetingId ? '숫자 닫기' : '신청·매칭 숫자'}</button>
                  <button type="button" className="btn btn-outline-dark" style={small} aria-expanded={cafesOpen === m.meetingId}
                    onClick={() => setCafesOpen(o => o === m.meetingId ? null : m.meetingId)}>{cafesOpen === m.meetingId ? '카페 닫기' : '추천 카페'}</button>
                  {devTools && (
                    <button type="button" className="btn btn-outline-dark" style={{ ...small, borderStyle: 'dashed' }} aria-expanded={devOpen === m.meetingId}
                      onClick={() => setDevOpen(o => o === m.meetingId ? null : m.meetingId)}>{devOpen === m.meetingId ? 'dev 목록 닫기' : 'dev: 신청·매칭 목록'}</button>
                  )}
                </div>
              )}
              {statsOpen === m.meetingId && <MeetingStatsPanel meetingId={m.meetingId} dept={m.kind === 'DEPT'} />}
              {cafesOpen === m.meetingId && <MeetingCafesPanel meetingId={m.meetingId} showToast={showToast} />}
              {devTools && devOpen === m.meetingId && <DevMeetingDetail meetingId={m.meetingId} />}

              {(canDeleteMeeting(m) || canHideMeeting(m) || m.hiddenDate) && (
                <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', alignItems: 'center' }}>
                  {canDeleteMeeting(m) && (
                    <button type="button" className="ui-btn danger-soft sm" disabled={busy} style={{ ...small, height: 'auto' }}
                      onClick={async () => (await confirm({ title: '이 취소된 모임을 지울까요?', message: '신청 기록·추천 카페·학교 연결도 같이 지워지고 되돌릴 수 없어요.', confirmLabel: '삭제', danger: true })) && run(() => adminDeleteMeeting(m.meetingId), '모임을 지웠어요')}>삭제</button>
                  )}
                  {canHideMeeting(m) && (
                    <>
                      <button type="button" className="btn btn-outline-dark" disabled={busy} style={small}
                        onClick={async () => (await confirm({ title: '목록에서 숨길까요?', message: '매칭·경고 기록은 그대로 남고 "숨긴 모임 보기"에서 다시 볼 수 있어요.', confirmLabel: '숨기기' })) && run(() => adminHideMeeting(m.meetingId), '목록에서 숨겼어요')}>목록에서 숨기기</button>
                      <span style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)' }}>매칭 {m.matchCount}개가 있었던 모임이라 지우지 않아요 (경고 기록 근거)</span>
                    </>
                  )}
                  {m.hiddenDate && (
                    <>
                      <span style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)' }}>{formatMeetingTime(m.hiddenDate)}에 숨김</span>
                      <button type="button" className="btn btn-outline-dark" disabled={busy} style={small}
                        onClick={() => run(() => adminUnhideMeeting(m.meetingId), '목록에 다시 보여요')}>다시 보이기</button>
                    </>
                  )}
                </div>
              )}

              {editing?.meetingId === m.meetingId ? (
                <form onSubmit={save} style={{ display: 'grid', gap: '8px', padding: '12px', background: 'var(--c-shade)', borderRadius: '12px' }}>
                  {m.status === 'DRAFT' && (
                    <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                      <label style={{ fontSize: '12px' }}>만나는 시각<br />
                        <input type="datetime-local" required value={editing.meetAt} onChange={e => setEditing(p => ({ ...p, meetAt: e.target.value, applyEnd: '' }))} />
                      </label>
                      <label style={{ fontSize: '12px' }}>모집 마감 (비우면 이틀 전)<br />
                        <input type="datetime-local" value={editing.applyEnd} onChange={e => setEditing(p => ({ ...p, applyEnd: e.target.value }))} />
                      </label>
                    </div>
                  )}
                  <label style={{ fontSize: '12px' }}>성별 정원 (짝이 없는 대기 신청 수)<br />
                    <input type="number" min={m.teamSize} max={500} required value={editing.genderCap} onChange={e => setEditing(p => ({ ...p, genderCap: e.target.value }))} style={{ width: '100px' }} />
                  </label>
                  <label style={{ fontSize: '12px' }}>소개글 (500자)<br />
                    <textarea rows={3} maxLength={500} value={editing.intro} onChange={e => setEditing(p => ({ ...p, intro: e.target.value }))} style={{ width: '100%' }} />
                  </label>
                  <div style={{ display: 'flex', gap: '6px' }}>
                    <button type="submit" className="btn btn-dark" disabled={busy} style={small}>저장</button>
                    <button type="button" className="btn btn-outline-dark" onClick={() => setEditing(null)} style={small}>닫기</button>
                  </div>
                </form>
              ) : ['DRAFT', 'OPEN'].includes(m.status) && (
                <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                  <button type="button" className="btn btn-outline-dark" disabled={busy} style={small}
                    onClick={() => setEditing({ meetingId: m.meetingId, status: m.status, meetAt: toInput(m.meetAt), applyEnd: toInput(m.applyEnd), genderCap: m.genderCap, intro: m.intro || '' })}>수정</button>
                  {m.status === 'DRAFT' && (
                    <button type="button" className="btn btn-dark" disabled={busy} style={small} onClick={() => run(() => adminOpenMeeting(m.meetingId), '승인했습니다. 모집이 시작됐어요')}>승인</button>
                  )}
                  <button type="button" className="ui-btn danger-soft sm" disabled={busy} style={{ ...small, height: 'auto' }}
                    onClick={async () => (await confirm({ title: '이 모임을 취소할까요?', message: '신청한 사람들의 신청도 취소되고 되돌릴 수 없어요.', confirmLabel: '모임 취소', danger: true })) && run(() => adminCancelMeeting(m.meetingId), '취소했습니다')}>취소</button>
                </div>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  )
}

// 직접 등록: 학팅(학교 2곳 이상) 또는 과팅(학교 1곳). 등록하면 초안 → 목록에서 승인
function CreateForm({ busy, onSubmit, onCancel }) {
  const [schools, setSchools] = useState([])
  const [query, setQuery] = useState('')
  const [form, setForm] = useState({ kind: 'SCHOOL', teamSize: 3, schoolIds: [], meetAt: '', applyEnd: '', genderCap: '', intro: '' })

  // 학교 목록 실패: 고를 학교 없음(만들기는 서버가 다시 확인)
  useEffect(() => { adminGetSchools().then(r => setSchools(r.data.filter(s => s.active))).catch(() => setSchools([])) }, [])

  const toggle = (id) => setForm(f => {
    if (f.kind === 'DEPT') return { ...f, schoolIds: [id] }
    return { ...f, schoolIds: f.schoolIds.includes(id) ? f.schoolIds.filter(x => x !== id) : [...f.schoolIds, id] }
  })
  const shown = schools.filter(s => !query || s.schoolName.includes(query.trim()) || form.schoolIds.includes(s.schoolId))
  const need = form.kind === 'DEPT' ? form.schoolIds.length === 1 : form.schoolIds.length >= 2

  const submit = (e) => {
    e.preventDefault()
    const data = { kind: form.kind, teamSize: Number(form.teamSize), schoolIds: form.schoolIds, meetAt: form.meetAt, intro: form.intro }
    if (form.applyEnd) data.applyEnd = form.applyEnd
    if (form.genderCap) data.genderCap = Number(form.genderCap)
    onSubmit(data)
  }

  return (
    <form onSubmit={submit} style={{ display: 'grid', gap: '10px', padding: '16px', background: 'var(--c-shade)', borderRadius: '12px', marginBottom: '20px' }}>
      <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
        <select value={form.kind} onChange={e => setForm(f => ({ ...f, kind: e.target.value, schoolIds: [] }))} aria-label="종류">
          <option value="SCHOOL">학팅 (학교 2곳 이상)</option>
          <option value="DEPT">과팅 (학교 1곳)</option>
        </select>
        <select value={form.teamSize} onChange={e => setForm(f => ({ ...f, teamSize: e.target.value }))} aria-label="형태">
          {[2, 3, 4].map(n => <option key={n} value={n}>{n}:{n}</option>)}
        </select>
      </div>
      <div>
        <input value={query} onChange={e => setQuery(e.target.value)} placeholder="학교 이름으로 찾기" aria-label="학교 찾기" style={{ marginBottom: '6px' }} />
        <div style={{ maxHeight: '160px', overflowY: 'auto', display: 'flex', flexWrap: 'wrap', gap: '6px' }}>
          {shown.map(s => (
            <label key={s.schoolId} style={{ fontSize: '12px', padding: '4px 8px', border: '1px solid rgba(0,0,0,0.12)', background: form.schoolIds.includes(s.schoolId) ? 'var(--c-text)' : 'var(--c-white)', color: form.schoolIds.includes(s.schoolId) ? 'var(--c-white)' : 'var(--c-text)', cursor: 'pointer' }}>
              <input type={form.kind === 'DEPT' ? 'radio' : 'checkbox'} name="meeting-school" checked={form.schoolIds.includes(s.schoolId)} onChange={() => toggle(s.schoolId)} className="sr-only" />
              {s.schoolName}
            </label>
          ))}
        </div>
      </div>
      <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
        <label style={{ fontSize: '12px' }}>만나는 시각<br /><input type="datetime-local" required value={form.meetAt} onChange={e => setForm(f => ({ ...f, meetAt: e.target.value }))} /></label>
        <label style={{ fontSize: '12px' }}>모집 마감 (비우면 이틀 전)<br /><input type="datetime-local" value={form.applyEnd} onChange={e => setForm(f => ({ ...f, applyEnd: e.target.value }))} /></label>
        <label style={{ fontSize: '12px' }}>성별 정원 (비우면 {form.teamSize * 8}명)<br /><input type="number" min={form.teamSize} max={500} value={form.genderCap} onChange={e => setForm(f => ({ ...f, genderCap: e.target.value }))} style={{ width: '100px' }} /></label>
      </div>
      <label style={{ fontSize: '12px' }}>소개글 (500자)<br /><textarea rows={3} maxLength={500} value={form.intro} onChange={e => setForm(f => ({ ...f, intro: e.target.value }))} style={{ width: '100%' }} /></label>
      <div style={{ display: 'flex', gap: '6px' }}>
        <button type="submit" className="btn btn-dark" disabled={busy || !need} style={small}>초안으로 등록</button>
        <button type="button" className="btn btn-outline-dark" onClick={onCancel} style={small}>닫기</button>
      </div>
    </form>
  )
}
