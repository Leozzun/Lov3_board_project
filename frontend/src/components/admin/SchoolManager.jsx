import { useEffect, useState } from 'react'
import {
  adminGetSchools, adminAddSchool, adminUpdateSchool, adminAddSchoolDomain, adminDeleteSchoolDomain, getRegions,
  adminGetSchoolRequests, adminLinkSchoolRequest, adminCreateSchoolFromRequest, adminIgnoreSchoolRequest,
} from '../../api/axios'
import { sidoShortName, regionOptionLabel } from '../../utils/regionLabel'
import SchoolPlacePicker from './SchoolPlacePicker'
import DepartmentManager from './DepartmentManager'
import { useConfirm } from '../ui/ConfirmDialog'

// 관리자: 학교 추가·이름/지역 수정·사용 안 함, 학교 메일 도메인 추가·삭제 (U2), 미팅 켜기 (U5-1)
// 학교는 지우지 않음 (인증한 회원이 있어서). 사용 안 함이면 그 학교 메일로 새로 인증할 수 없음
export default function SchoolManager({ showToast }) {
  const [confirmEl, confirm] = useConfirm()
  const [schools, setSchools] = useState([])
  const [regions, setRegions] = useState([])
  const [newSchool, setNewSchool] = useState({ schoolName: '', regionId: '' })
  const [editing, setEditing] = useState(null)          // { schoolId, schoolName, regionId }
  const [domainForms, setDomainForms] = useState({})    // schoolId → { domain, includeSubdomains }
  const [busy, setBusy] = useState(false)
  const [requests, setRequests] = useState([])          // 우리 학교 추가 요청 (처리 전, 도메인별)
  const [query, setQuery] = useState('')                // 학교 이름·도메인 일부 (대소문자·공백 무시)
  const [onlyMeeting, setOnlyMeeting] = useState(false)
  const [onlyActive, setOnlyActive] = useState(false)
  const [handling, setHandling] = useState(null)        // { domain, mode: 'link'|'create', schoolId, schoolName, regionId, includeSubdomains }
  const [deptOpen, setDeptOpen] = useState(null)        // 학과 관리를 연 학교 (U4-7, 한 번에 한 학교)

  useEffect(() => {
    adminGetSchools().then(r => setSchools(r.data)).catch(() => showToast('목록을 불러오지 못했어요. 새로고침해 주세요'))
    adminGetSchoolRequests().then(r => setRequests(r.data)).catch(() => {})
    getRegions().then(r => setRegions(r.data)).catch(() => showToast('지역 목록을 불러오지 못했어요'))
  }, [])

  const sidoList = [...new Set(regions.map(r => r.sido))]
  // 화면에서 거르기 (학교 116곳 정도라 서버 페이징 없이)
  const norm = (v) => (v || '').toLowerCase().replace(/\s+/g, '')
  const q = norm(query)
  const shownSchools = schools.filter(s => (!onlyMeeting || s.meetingEnabled) && (!onlyActive || s.active)
    && (!q || norm(s.schoolName).includes(q) || s.domains.some(d => norm(d.domain).includes(q))))
  const replace = (updated) => setSchools(s => s.map(x => x.schoolId === updated.schoolId ? updated : x))

  // 미팅 켜기 (U5-1): 켠 학교만 매주 과팅 초안 생성. 이미 만든 초안·모임은 그대로
  const toggleMeeting = (school) => run(async () => replace((await adminUpdateSchool(school.schoolId, { meetingEnabled: !school.meetingEnabled })).data),
    school.meetingEnabled ? '미팅을 껐습니다 (다음 주부터 초안을 만들지 않아요)' : '미팅을 켰습니다 (매주 월요일 과팅 초안 생성)')

  const run = async (action, doneMessage) => {
    setBusy(true)
    try {
      await action()
      if (doneMessage) showToast(doneMessage)
    } catch (err) {
      showToast(err.response?.data?.message || '처리에 실패했습니다')
    } finally {
      setBusy(false)
    }
  }

  const regionSelect = (value, onChange) => (
    <select value={value} onChange={e => onChange(e.target.value)} required aria-label="학교 지역">
      <option value="">지역 선택</option>
      {sidoList.map(sido => (
        <optgroup key={sido} label={sidoShortName(regions, sido)}>
          {regions.filter(r => r.sido === sido).map(r => <option key={r.regionId} value={r.regionId}>{regionOptionLabel(r)}</option>)}
        </optgroup>
      ))}
    </select>
  )

  const handleAdd = (e) => {
    e.preventDefault()
    run(async () => {
      const res = await adminAddSchool({ schoolName: newSchool.schoolName, regionId: Number(newSchool.regionId) })
      setSchools(s => [...s, res.data].sort((a, b) => a.schoolName.localeCompare(b.schoolName)))
      setNewSchool({ schoolName: '', regionId: '' })
    }, '학교를 추가했습니다. 메일 도메인도 추가해 주세요')
  }

  const handleSaveEdit = (e) => {
    e.preventDefault()
    run(async () => {
      replace((await adminUpdateSchool(editing.schoolId, { schoolName: editing.schoolName, regionId: Number(editing.regionId) })).data)
      setEditing(null)
    }, '학교 정보를 수정했습니다')
  }

  const toggleActive = async (school) => {
    if (school.active && !(await confirm({ title: `'${school.schoolName}'을(를) 사용 안 함으로 바꿀까요?`, message: '이 학교 메일로 새로 인증할 수 없고, 이미 인증한 회원은 그대로예요.', confirmLabel: '사용 안 함' }))) return
    run(async () => replace((await adminUpdateSchool(school.schoolId, { active: !school.active })).data),
      school.active ? '사용 안 함으로 바꿨습니다' : '다시 사용합니다')
  }

  const domainForm = (schoolId) => domainForms[schoolId] || { domain: '', includeSubdomains: false }
  const setDomainForm = (schoolId, changes) => setDomainForms(f => ({ ...f, [schoolId]: { ...domainForm(schoolId), ...changes } }))

  const handleAddDomain = (e, schoolId) => {
    e.preventDefault()
    run(async () => {
      replace((await adminAddSchoolDomain(schoolId, domainForm(schoolId))).data)
      setDomainForms(f => ({ ...f, [schoolId]: undefined }))
    }, '도메인을 추가했습니다')
  }

  const handleDeleteDomain = async (school, d) => {
    if (!(await confirm({ title: `'${d.domain}' 도메인을 삭제할까요?`, message: '이 도메인 메일로는 새로 인증할 수 없고, 이미 인증한 회원은 그대로예요.', confirmLabel: '삭제', danger: true }))) return
    run(async () => replace((await adminDeleteSchoolDomain(school.schoolId, d.domainId)).data), '도메인을 삭제했습니다')
  }

  // 추가 요청 처리: 끝나면 목록에서 빼고 학교 목록 갱신
  const doneRequest = (domain) => setRequests(r => r.filter(x => x.domain !== domain))

  const handleRequestSubmit = (e) => {
    e.preventDefault()
    const h = handling
    run(async () => {
      if (h.mode === 'link') {
        replace((await adminLinkSchoolRequest({ domain: h.domain, schoolId: Number(h.schoolId), includeSubdomains: h.includeSubdomains })).data)
      } else {
        const res = await adminCreateSchoolFromRequest({ domain: h.domain, schoolName: h.schoolName, regionId: Number(h.regionId), includeSubdomains: h.includeSubdomains })
        setSchools(s => [...s, res.data].sort((a, b) => a.schoolName.localeCompare(b.schoolName)))
      }
      doneRequest(h.domain)
      setHandling(null)
    }, h.mode === 'link' ? '기존 학교에 도메인을 연결했습니다' : '새 학교로 추가했습니다')
  }

  const handleIgnore = async (domain) => {
    if (!(await confirm({ title: `'${domain}' 요청을 무시할까요?`, message: '목록에서 빠져요.', confirmLabel: '무시' }))) return
    run(async () => { await adminIgnoreSchoolRequest(domain); doneRequest(domain) }, '요청을 무시했습니다')
  }

  const small = { fontSize: 'var(--fs-12)', padding: '6px 10px' }

  return (
    <section>
      {confirmEl}
      <h2 style={{ fontSize: '20px', fontWeight: '800', marginBottom: '8px' }}>학교 관리</h2>
      <p style={{ fontSize: '13px', color: 'var(--c-sub2)', lineHeight: 1.7, marginBottom: '24px' }}>
        회원은 여기 등록된 도메인의 학교 메일로만 인증할 수 있어요. 도메인은 정확히 같아야 하고,
        "하위 도메인 포함"을 켜면 <code>mail.학교.ac.kr</code> 같은 하위 도메인도 인정해요.
        학교 메일 도메인은 학교 공식 안내로 확인한 뒤 넣어 주세요.
      </p>

      {/* 우리 학교 추가 요청 */}
      <div style={{ marginBottom: '40px', padding: '20px', background: 'var(--c-shade)', borderRadius: '12px' }}>
        <h3 style={{ fontSize: '15px', fontWeight: 'var(--fw-strong)', marginBottom: '4px' }}>추가 요청 {requests.length > 0 && <span style={{ color: 'var(--c-text)' }}>{requests.length}</span>}</h3>
        <p style={{ fontSize: '12px', color: 'var(--c-sub2)', marginBottom: '12px' }}>
          지원 안 하는 학교 메일로 인증하려던 회원이 보낸 요청이에요(도메인만, 같은 회원은 1번). 학교 공식 안내로 학생 메일 도메인인지 확인한 뒤 처리해 주세요.
        </p>
        {requests.length === 0 && <p style={{ fontSize: '13px', color: 'var(--c-sub2)' }}>처리할 요청이 없어요.</p>}
        {requests.map(r => (
          <div key={r.domain} style={{ padding: '10px 0', borderTop: '1px solid rgba(0,0,0,0.08)' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '12px', flexWrap: 'wrap' }}>
              <span style={{ fontSize: '14px', fontWeight: 700 }}>@{r.domain}</span>
              <span style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>요청 {r.requestCount}명</span>
              <span style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>최근 {r.lastRequestDate?.slice(0, 16).replace('T', ' ')}</span>
              <span style={{ marginLeft: 'auto', display: 'flex', gap: '6px' }}>
                <button type="button" className="btn btn-outline-dark" disabled={busy} style={small}
                  onClick={() => setHandling({ domain: r.domain, mode: 'link', schoolId: '', includeSubdomains: false })}>기존 학교에 연결</button>
                <button type="button" className="btn btn-outline-dark" disabled={busy} style={small}
                  onClick={() => setHandling({ domain: r.domain, mode: 'create', schoolName: '', regionId: '', includeSubdomains: false })}>새 학교로 추가</button>
                <button type="button" className="btn btn-outline-dark" disabled={busy} style={small} onClick={() => handleIgnore(r.domain)}>무시</button>
              </span>
            </div>
            {handling?.domain === r.domain && (
              <form onSubmit={handleRequestSubmit} style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', alignItems: 'center', marginTop: '10px' }}>
                {handling.mode === 'link' ? (
                  <select value={handling.schoolId} onChange={e => setHandling(h => ({ ...h, schoolId: e.target.value }))} required aria-label="연결할 학교" style={{ flex: '1 1 200px', maxWidth: '320px' }}>
                    <option value="">학교 선택</option>
                    {schools.map(s => <option key={s.schoolId} value={s.schoolId}>{s.schoolName}{s.active ? '' : ' (사용 안 함)'}</option>)}
                  </select>
                ) : (
                  <>
                    <input value={handling.schoolName} onChange={e => setHandling(h => ({ ...h, schoolName: e.target.value }))}
                      maxLength={50} placeholder="학교 이름" required aria-label="새 학교 이름" style={{ flex: '1 1 180px' }} />
                    <div style={{ flex: '1 1 160px' }}>{regionSelect(handling.regionId, v => setHandling(h => ({ ...h, regionId: v })))}</div>
                  </>
                )}
                <label style={{ fontSize: '12px', display: 'flex', alignItems: 'center', gap: '4px' }}>
                  <input type="checkbox" checked={handling.includeSubdomains} onChange={e => setHandling(h => ({ ...h, includeSubdomains: e.target.checked }))} />
                  하위 도메인 포함
                </label>
                <button type="submit" className="btn btn-dark" disabled={busy} style={small}>{handling.mode === 'link' ? '연결' : '추가'}</button>
                <button type="button" className="btn btn-outline-dark" onClick={() => setHandling(null)} style={small}>취소</button>
              </form>
            )}
          </div>
        ))}
      </div>

      <form onSubmit={handleAdd} style={{ display: 'flex', gap: '8px', marginBottom: '32px', flexWrap: 'wrap', maxWidth: '640px' }}>
        <input value={newSchool.schoolName} onChange={e => setNewSchool(p => ({ ...p, schoolName: e.target.value }))}
          maxLength={50} placeholder="학교 이름 (예: 연세대학교)" required aria-label="새 학교 이름" style={{ flex: '1 1 200px' }} />
        <div style={{ flex: '1 1 160px' }}>{regionSelect(newSchool.regionId, v => setNewSchool(p => ({ ...p, regionId: v })))}</div>
        <button type="submit" className="btn btn-dark" disabled={busy} style={{ fontSize: '12px', whiteSpace: 'nowrap' }}>학교 추가</button>
      </form>

      <div style={{ display: 'flex', gap: '12px', alignItems: 'center', flexWrap: 'wrap', marginBottom: '12px' }}>
        <input type="search" value={query} onChange={e => setQuery(e.target.value)} placeholder="학교 이름이나 도메인으로 찾기"
          aria-label="학교 찾기" style={{ flex: '1 1 220px', minHeight: '40px' }} />
        <label style={{ fontSize: '12px', display: 'inline-flex', alignItems: 'center', gap: '4px', cursor: 'pointer' }}>
          <input type="checkbox" checked={onlyMeeting} onChange={e => setOnlyMeeting(e.target.checked)} /> 미팅 켬만
        </label>
        <label style={{ fontSize: '12px', display: 'inline-flex', alignItems: 'center', gap: '4px', cursor: 'pointer' }}>
          <input type="checkbox" checked={onlyActive} onChange={e => setOnlyActive(e.target.checked)} /> 사용 중만
        </label>
        <span role="status" style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>{shownSchools.length} / {schools.length}곳</span>
      </div>

      <div style={{ borderTop: '1px solid rgba(0,0,0,0.08)' }}>
        {shownSchools.length === 0 && schools.length > 0 && (
          <p style={{ fontSize: '13px', color: 'var(--c-sub2)', padding: '20px 0' }}>찾는 학교가 없어요.</p>
        )}
        {shownSchools.map(school => (
          <div key={school.schoolId} style={{ padding: '20px 0', borderBottom: '1px solid rgba(0,0,0,0.08)', opacity: school.active ? 1 : 0.6 }}>
            {editing?.schoolId === school.schoolId ? (
              <form onSubmit={handleSaveEdit} style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginBottom: '12px' }}>
                <input value={editing.schoolName} onChange={e => setEditing(p => ({ ...p, schoolName: e.target.value }))}
                  maxLength={50} required autoFocus aria-label="학교 이름" style={{ flex: '1 1 200px' }} />
                <div style={{ flex: '1 1 160px' }}>{regionSelect(editing.regionId, v => setEditing(p => ({ ...p, regionId: v })))}</div>
                <button type="submit" className="btn btn-dark" disabled={busy} style={small}>저장</button>
                <button type="button" className="btn btn-outline-dark" onClick={() => setEditing(null)} style={small}>취소</button>
              </form>
            ) : (
              <div style={{ display: 'flex', alignItems: 'center', gap: '12px', flexWrap: 'wrap', marginBottom: '12px' }}>
                <span style={{ fontSize: '16px', fontWeight: 700 }}>{school.schoolName}</span>
                <span style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>{school.regionName}</span>
                <span style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>인증 회원 {school.memberCount}명</span>
                {!school.active && <span style={{ fontSize: 'var(--fs-12)', fontWeight: 'var(--fw-strong)', color: 'var(--c-text)' }}>사용 안 함</span>}
                {school.meetingEnabled && <span style={{ fontSize: 'var(--fs-12)', fontWeight: 700, color: 'var(--c-text)' }}>미팅 켬</span>}
                <span style={{ marginLeft: 'auto', display: 'flex', gap: '6px' }}>
                  <button type="button" className="btn btn-outline-dark" disabled={busy} style={small}
                    onClick={() => setEditing({ schoolId: school.schoolId, schoolName: school.schoolName, regionId: String(school.regionId) })}>수정</button>
                  <button type="button" className="btn btn-outline-dark" style={small} aria-expanded={deptOpen === school.schoolId}
                    onClick={() => setDeptOpen(o => o === school.schoolId ? null : school.schoolId)}>{deptOpen === school.schoolId ? '학과 닫기' : '학과'}</button>
                  <button type="button" className="btn btn-outline-dark" disabled={busy || (!school.active && !school.meetingEnabled)} style={small} onClick={() => toggleMeeting(school)}
                    title="켜면 매주 월요일 09:00에 다음 주 과팅 초안(2:2·3:3·4:4)이 만들어져요">
                    {school.meetingEnabled ? '미팅 끄기' : '미팅 켜기'}
                  </button>
                  <button type="button" className="btn btn-outline-dark" disabled={busy} style={small} onClick={() => toggleActive(school)}>
                    {school.active ? '사용 안 함' : '다시 사용'}
                  </button>
                </span>
              </div>
            )}

            <SchoolPlacePicker school={school} onSaved={replace} showToast={showToast} />

            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '6px', marginBottom: '10px' }}>
              {school.domains.length === 0 && <span style={{ fontWeight: 'var(--fw-strong)', fontSize: '12px', color: 'var(--c-text)' }}>도메인 없음 (이 학교로 인증할 수 없어요)</span>}
              {school.domains.map(d => (
                <span key={d.domainId} style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', fontSize: '13px', padding: '4px 4px 4px 10px', border: '1px solid rgba(0,0,0,0.08)' }}>
                  @{d.domain}{d.includeSubdomains && <span style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)' }}>(하위 포함)</span>}
                  <button type="button" onClick={() => handleDeleteDomain(school, d)} disabled={busy} aria-label={`${d.domain} 삭제`}
                    style={{ background: 'none', border: 'none', cursor: 'pointer', color: 'var(--c-sub2)', fontSize: '14px', padding: '0 4px' }}>×</button>
                </span>
              ))}
            </div>

            <form onSubmit={e => handleAddDomain(e, school.schoolId)} style={{ display: 'flex', gap: '6px', alignItems: 'center', flexWrap: 'wrap' }}>
              <input value={domainForm(school.schoolId).domain} onChange={e => setDomainForm(school.schoolId, { domain: e.target.value })}
                maxLength={100} placeholder="도메인 (예: snu.ac.kr, @ 없이)" required aria-label={`${school.schoolName} 도메인`} style={{ flex: '1 1 200px', maxWidth: '320px' }} />
              <label style={{ fontSize: '12px', display: 'flex', alignItems: 'center', gap: '4px' }}>
                <input type="checkbox" checked={domainForm(school.schoolId).includeSubdomains}
                  onChange={e => setDomainForm(school.schoolId, { includeSubdomains: e.target.checked })} />
                하위 도메인 포함
              </label>
              <button type="submit" className="btn btn-outline-dark" disabled={busy} style={small}>도메인 추가</button>
            </form>
            {deptOpen === school.schoolId && <DepartmentManager school={school} showToast={showToast} />}
          </div>
        ))}
      </div>
    </section>
  )
}
