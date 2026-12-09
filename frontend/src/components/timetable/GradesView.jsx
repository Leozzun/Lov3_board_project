import { useEffect, useState } from 'react'
import { getGrades, updateGradeSettings, updateCourseGrade } from '../../api/axios'
import { TERMS, semesterLabel } from '../../utils/timetable'
import CourseSheet from './CourseSheet'

const num = (v) => Number(v)
const gpaText = (v) => (v == null ? '-' : num(v).toFixed(2))

/**
 * 학점 계산기 (U4-3, 시간표 탭 안 "학점", 나만 보기)
 * - 위: 전체 평점·전공 평점·취득 학점(졸업 목표가 있으면 진행 막대)·수강 중 학점, ⚙ 만점(4.5 기본/4.3)·졸업 목표
 * - 학기별(최근부터, 접고 펴기): 학기 평점, 과목마다 성적 고르기(수강 중 / 만점표 글자 / P·NP)·"계산에서 빼기"
 * - 재수강: 이전 학기 같은 이름 과목이 계산에 들어가 있으면 안내만 ("빼기"는 사용자가 누름)
 * - 성적은 여기서만 입력 (시간표 과목 창에는 없음). 과목 추가는 시간표 과목 창을 시간 없이 다시 씀
 */
export default function GradesView({ currentYear, currentTerm, showToast }) {
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [settingOpen, setSettingOpen] = useState(false)
  const [adding, setAdding] = useState(null)        // { year, term } 과목 추가 창
  const [picking, setPicking] = useState(false)     // 다른 학기 과목 추가: 학기 고르기
  const [pick, setPick] = useState({ year: currentYear, term: currentTerm })

  const load = () => getGrades().then(r => { setData(r.data); setError('') }).catch(() => setError('학점을 불러오지 못했어요.'))
  useEffect(() => { load() }, [])

  const run = async (action) => {
    setBusy(true)
    try {
      setData((await action()).data)
    } catch (err) {
      showToast(err.response?.data?.message || '저장하지 못했어요.')
    } finally {
      setBusy(false)
    }
  }

  const setGrade = (course, grade, exclude) => run(() => updateCourseGrade(course.courseId, { grade: grade || null, excludeFromGpa: exclude }))

  if (!data) return <div className="loading">{error || '불러오는 중'}</div>

  const t = data.total
  const scale = num(data.gradeScale)
  const findCourse = (id) => data.semesters.flatMap(s => s.courses).find(c => c.courseId === id)

  return (
    <div>
      {/* 요약 */}
      <section aria-label="전체 학점" style={{ background: '#0a0a0a', color: '#fff', padding: '18px 16px', marginBottom: '8px' }}>
        <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between', gap: '12px' }}>
          <div>
            <p style={{ fontSize: '12px', color: 'rgba(255,255,255,0.6)' }}>전체 평점</p>
            <p style={{ fontSize: '32px', fontWeight: 800, letterSpacing: '-1px' }}>
              {gpaText(t.gpa)} <span style={{ fontSize: '15px', fontWeight: 500, color: 'rgba(255,255,255,0.6)' }}>/ {scale.toFixed(1)}</span>
            </p>
          </div>
          <button type="button" onClick={() => setSettingOpen(o => !o)} aria-expanded={settingOpen} aria-label="학점 설정"
            style={{ minWidth: '44px', minHeight: '44px', background: 'none', border: '1px solid rgba(255,255,255,0.3)', color: '#fff', cursor: 'pointer', fontSize: '18px' }}>⚙</button>
        </div>
        <dl style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: '8px', marginTop: '12px', fontSize: '12px' }}>
          <div><dt style={{ color: 'rgba(255,255,255,0.6)' }}>전공 평점</dt><dd style={{ fontSize: '16px', fontWeight: 700 }}>{gpaText(t.majorGpa)}</dd></div>
          <div><dt style={{ color: 'rgba(255,255,255,0.6)' }}>취득 학점</dt><dd style={{ fontSize: '16px', fontWeight: 700 }}>{num(t.earnedCredits)}{data.graduationCredit ? ` / ${data.graduationCredit}` : ''}</dd></div>
          <div><dt style={{ color: 'rgba(255,255,255,0.6)' }}>수강 중</dt><dd style={{ fontSize: '16px', fontWeight: 700 }}>{num(t.inProgressCredits)}학점</dd></div>
        </dl>
        {t.progressPercent != null && (
          <div style={{ marginTop: '12px' }}>
            <div role="progressbar" aria-label="졸업 목표 진행률" aria-valuenow={t.progressPercent} aria-valuemin={0} aria-valuemax={100}
              style={{ height: '6px', background: 'rgba(255,255,255,0.2)' }}>
              <div style={{ width: `${t.progressPercent}%`, height: '100%', background: '#fff' }} />
            </div>
            <p style={{ fontSize: '11px', color: 'rgba(255,255,255,0.6)', marginTop: '4px' }}>졸업 목표 {t.progressPercent}%</p>
          </div>
        )}
      </section>
      <p style={{ fontSize: '11px', color: '#5a5a5a', marginBottom: '16px' }}>소수 셋째 자리에서 반올림해요. 학교 계산과 조금 다를 수 있어요. 성적은 나만 볼 수 있어요.</p>

      {settingOpen && (
        <SettingForm data={data} busy={busy} onClose={() => setSettingOpen(false)}
          onSave={(body) => run(() => updateGradeSettings(body)).then(() => setSettingOpen(false))} />
      )}

      {/* 학기별 */}
      {data.semesters.length === 0 && <p style={{ fontSize: '14px', color: '#5a5a5a', padding: '16px 0' }}>시간표에 과목을 넣거나 아래에서 이전 학기 과목을 추가하면 여기서 성적을 고를 수 있어요.</p>}
      {data.semesters.map((s, i) => (
        <details key={`${s.year}-${s.term}`} open={i < 2} style={{ borderTop: '1px solid #e8e8e8' }}>
          <summary style={{ minHeight: '48px', display: 'flex', alignItems: 'center', gap: '8px', cursor: 'pointer', fontSize: '14px', listStyle: 'none' }}>
            <strong>{semesterLabel(s.year, s.term)}</strong>
            <span style={{ color: '#5a5a5a', fontSize: '12px' }}>평점 {gpaText(s.summary.gpa)} · 취득 {num(s.summary.earnedCredits)}학점</span>
            <span aria-hidden="true" style={{ marginLeft: 'auto', color: '#a0a0a0' }}>▾</span>
          </summary>
          <ul style={{ listStyle: 'none', padding: 0, margin: '0 0 12px' }}>
            {s.courses.map(c => (
              <li key={c.courseId} style={{ padding: '8px 0', borderTop: '1px dashed #eee' }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap' }}>
                  <span style={{ flex: 1, minWidth: '120px', fontSize: '14px', fontWeight: 600, textDecoration: c.excludeFromGpa ? 'line-through' : 'none', color: c.excludeFromGpa ? '#a0a0a0' : '#0a0a0a' }}>
                    {c.name}
                    <span style={{ fontWeight: 400, fontSize: '12px', color: '#5a5a5a' }}> · {num(c.credit)}학점{c.major ? ' · 전공' : ''}</span>
                  </span>
                  <label className="sr-only" htmlFor={`grade-${c.courseId}`}>{c.name} 성적</label>
                  <select id={`grade-${c.courseId}`} value={c.grade || ''} disabled={busy} onChange={e => setGrade(c, e.target.value, c.excludeFromGpa)}
                    style={{ minHeight: '44px', minWidth: '88px', padding: '0 8px', border: '1.5px solid #e8e8e8', background: '#fff', fontSize: '14px' }}>
                    <option value="">수강 중</option>
                    {data.letters.map(l => <option key={l} value={l}>{l}</option>)}
                    {c.grade && !data.letters.includes(c.grade) && <option value={c.grade}>{c.grade} (만점표에 없음)</option>}
                  </select>
                  <label className="board-check" style={{ fontSize: '12px', minHeight: '44px' }}>
                    <input type="checkbox" checked={c.excludeFromGpa} disabled={busy} onChange={e => setGrade(c, c.grade, e.target.checked)} />
                    계산에서 빼기
                  </label>
                </div>
                {c.earlierSameName.map(o => (
                  <p key={o.courseId} role="status" style={{ fontSize: '12px', color: '#8a3b0a', background: '#fff4e5', padding: '8px 10px', marginTop: '6px', display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap' }}>
                    <span style={{ flex: 1 }}>재수강인가요? 이전 학기 '{c.name}'({semesterLabel(o.year, o.term)} {o.grade || '수강 중'})를 계산에서 뺄까요?</span>
                    <button type="button" className="board-small-btn" disabled={busy} style={{ minHeight: '36px' }}
                      onClick={() => setGrade(findCourse(o.courseId) || { courseId: o.courseId }, o.grade, true)}>이전 과목 빼기</button>
                  </p>
                ))}
              </li>
            ))}
          </ul>
          <button type="button" className="board-small-btn" style={{ minHeight: '40px', marginBottom: '12px' }} onClick={() => setAdding({ year: s.year, term: s.term })}>+ 이 학기 과목 추가</button>
        </details>
      ))}

      <div style={{ borderTop: '1px solid #e8e8e8', paddingTop: '16px', marginTop: '4px' }}>
        {!picking ? (
          <button type="button" className="btn btn-outline-dark" style={{ minHeight: '48px', fontSize: '13px', width: '100%' }} onClick={() => setPicking(true)}>+ 다른 학기 과목 추가</button>
        ) : (
          <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'center' }}>
            <label className="sr-only" htmlFor="grade-pick-year">연도</label>
            <select id="grade-pick-year" value={pick.year} onChange={e => setPick(p => ({ ...p, year: Number(e.target.value) }))} style={{ minHeight: '44px', padding: '0 8px' }}>
              {Array.from({ length: 8 }, (_, i) => currentYear + 1 - i).map(y => <option key={y} value={y}>{y}년</option>)}
            </select>
            <label className="sr-only" htmlFor="grade-pick-term">학기</label>
            <select id="grade-pick-term" value={pick.term} onChange={e => setPick(p => ({ ...p, term: e.target.value }))} style={{ minHeight: '44px', padding: '0 8px' }}>
              {TERMS.map(tm => <option key={tm.key} value={tm.key}>{tm.label}</option>)}
            </select>
            <button type="button" className="btn btn-dark" style={{ minHeight: '44px', fontSize: '12px' }} onClick={() => { setAdding(pick); setPicking(false) }}>과목 넣기</button>
            <button type="button" className="board-small-btn" style={{ minHeight: '44px' }} onClick={() => setPicking(false)}>취소</button>
          </div>
        )}
      </div>

      {adding && (
        <CourseSheet year={adding.year} term={adding.term} courses={[]} withoutTime
          onClose={() => setAdding(null)} onSaved={(msg) => { setAdding(null); showToast(msg); load() }} />
      )}
    </div>
  )
}

// 만점·졸업 목표 설정. 4.3에만 있는 글자가 남아 있으면 서버가 4.5로 바꾸기를 막고 고칠 과목을 알려줌
function SettingForm({ data, busy, onSave, onClose }) {
  const [scale, setScale] = useState(String(Number(data.gradeScale)))
  const [goal, setGoal] = useState(data.graduationCredit ? String(data.graduationCredit) : '')

  return (
    <form onSubmit={e => { e.preventDefault(); onSave({ gradeScale: Number(scale), graduationCredit: goal === '' ? null : Number(goal) }) }}
      style={{ padding: '14px', background: '#f5f5f5', marginBottom: '16px', display: 'flex', gap: '12px', alignItems: 'flex-end', flexWrap: 'wrap' }}>
      <div className="form-group">
        <label htmlFor="grade-scale">만점</label>
        <select id="grade-scale" value={scale} onChange={e => setScale(e.target.value)} style={{ minHeight: '44px', padding: '0 8px' }}>
          <option value="4.5">4.5</option>
          <option value="4.3">4.3</option>
        </select>
      </div>
      <div className="form-group" style={{ width: '130px' }}>
        <label htmlFor="grade-goal">졸업 목표 학점</label>
        <input id="grade-goal" type="number" inputMode="numeric" min="1" max="300" value={goal} placeholder="비우면 숨김" onChange={e => setGoal(e.target.value)} />
      </div>
      <button type="submit" disabled={busy} className="btn btn-dark" style={{ fontSize: '12px', minHeight: '44px' }}>저장</button>
      <button type="button" onClick={onClose} className="board-small-btn" style={{ minHeight: '44px' }}>닫기</button>
    </form>
  )
}
