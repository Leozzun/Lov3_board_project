import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { adminGetMembers, adminDeleteMember, adminUpdateMember } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import TagManager from '../components/admin/TagManager'
import VerificationReview from '../components/admin/VerificationReview'
import PhotoChangeReview from '../components/admin/PhotoChangeReview'
import PlaceExtractor from '../components/admin/PlaceExtractor'

export default function Admin() {
  const { isAdmin, member: me } = useAuth()
  const navigate = useNavigate()
  const [allMembers, setAllMembers] = useState([])   // 통계용 전체
  const [members, setMembers] = useState([])          // 테이블용 (자기 자신 제외)
  const [loading, setLoading] = useState(true)
  const [toast, setToast] = useState('')
  const [editing, setEditing] = useState(null)         // 생년월일·성별 수정 중인 회원 { memberNo, birthDate, gender }

  const showToast = (msg) => { setToast(msg); setTimeout(() => setToast(''), 3000) }

  const fetchMembers = async () => {
    setLoading(true)
    try {
      const res = await adminGetMembers()
      setAllMembers(res.data)
      setMembers(res.data.filter(m => m.memberNo !== me?.memberNo))
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    if (!isAdmin) { navigate('/'); return }
    fetchMembers()
  }, [isAdmin])

  const handleDelete = async (memberNo, name) => {
    if (!window.confirm(`${name}님을 강제 탈퇴시킬까요?`)) return
    try {
      await adminDeleteMember(memberNo)
      showToast(`${name}님을 탈퇴 처리했습니다`)
      fetchMembers()
    } catch {
      showToast('삭제에 실패했습니다')
    }
  }

  const roleLabel = (role) => role === 'ROLE_ADMIN' ? 'ADMIN' : 'USER'
  const genderLabel = (g) => g === 'MALE' ? '남' : g === 'FEMALE' ? '여' : g === 'OTHER' ? '기타' : '—'
  const reasonLabel = (r) => r === 'UNDER_AGE' ? '만 19세 미만' : r === 'ADMIN' ? '관리자' : r

  // 관리자 회원 수정 공통 (서버 메시지 그대로 표시)
  const update = async (m, data, doneMessage) => {
    try {
      await adminUpdateMember(m.memberNo, data)
      showToast(doneMessage)
      setEditing(null)
      fetchMembers()
    } catch (err) {
      showToast(err.response?.data?.message || '수정에 실패했습니다')
    }
  }

  const handleSuspend = (m) => {
    const reason = window.prompt(`${m.name}님을 이용 정지할까요? 정지 이유 (비우면 '관리자')`, '')
    if (reason === null) return
    update(m, { status: 'SUSPENDED', statusReason: reason }, `${m.name}님을 정지했습니다`)
  }

  const handleActivate = (m) => {
    if (!window.confirm(`${m.name}님의 이용 정지를 해제할까요?`)) return
    update(m, { status: 'ACTIVE' }, `${m.name}님의 정지를 해제했습니다`)
  }

  return (
    <div className="page">
      {/* Header */}
      <div style={{ background: '#0a0a0a', padding: '100px 0 80px' }}>
        <div className="container">
          <p style={{
            fontSize: '11px', fontWeight: '700', letterSpacing: '4px',
            color: 'rgba(255,255,255,0.3)', textTransform: 'uppercase', marginBottom: '20px',
          }}>
            Admin
          </p>
          <h1 style={{
            fontSize: 'clamp(36px, 5vw, 64px)', fontWeight: '800',
            color: '#fff', letterSpacing: '-1.5px', lineHeight: 1.05,
          }}>
            회원 관리
          </h1>
        </div>
      </div>

      <div className="container" style={{ padding: '80px 40px' }}>
        {/* 통계 */}
        <div style={{ display: 'flex', gap: '2px', marginBottom: '64px' }}>
          {[
            { label: '전체 회원', value: allMembers.length },
            { label: '일반 회원', value: allMembers.filter(m => m.role !== 'ROLE_ADMIN').length },
            { label: '관리자', value: allMembers.filter(m => m.role === 'ROLE_ADMIN').length },
          ].map(({ label, value }) => (
            <div key={label} style={{ background: '#f5f5f5', padding: '28px 36px', flex: 1 }}>
              <p style={{ fontSize: '11px', fontWeight: '700', letterSpacing: '2px', color: '#a0a0a0', textTransform: 'uppercase', marginBottom: '12px' }}>
                {label}
              </p>
              <p style={{ fontSize: '36px', fontWeight: '800', letterSpacing: '-1px', color: '#0a0a0a' }}>
                {loading ? '—' : value}
              </p>
            </div>
          ))}
        </div>

        {/* 회원 목록 */}
        {loading ? (
          <div className="loading">불러오는 중</div>
        ) : members.length === 0 ? (
          <div className="empty"><div className="empty-icon">👤</div><p>회원이 없어요</p></div>
        ) : (
          <div>
            {/* 테이블 헤더 */}
            <div style={{
              display: 'grid',
              gridTemplateColumns: '50px 1fr 1fr 130px 120px 70px 210px',
              padding: '12px 0',
              borderBottom: '2px solid #0a0a0a',
              fontSize: '11px', fontWeight: '700', letterSpacing: '1.5px',
              textTransform: 'uppercase', color: '#a0a0a0',
            }}>
              <span>No</span>
              <span>이름 / 아이디</span>
              <span>이메일 / 가입일</span>
              <span>생년월일 · 성별</span>
              <span>상태</span>
              <span>권한</span>
              <span style={{ textAlign: 'right' }}>액션</span>
            </div>

            {members.map((m, i) => (
              <div key={m.memberNo}>
                <div style={{
                  display: 'grid',
                  gridTemplateColumns: '50px 1fr 1fr 130px 120px 70px 210px',
                  alignItems: 'center',
                  padding: '24px 0',
                  gap: '16px',
                }}>
                  <span style={{ fontSize: '13px', color: '#c0c0c0', fontWeight: '600' }}>
                    {String(i + 1).padStart(2, '0')}
                  </span>
                  <div>
                    <p style={{ fontSize: '15px', fontWeight: '600', color: '#0a0a0a', marginBottom: '3px' }}>
                      {m.name}
                    </p>
                    <p style={{ fontSize: '12px', color: '#a0a0a0' }}>@{m.id}</p>
                  </div>
                  <div>
                    <p style={{ fontSize: '13px', color: '#5a5a5a', marginBottom: '3px' }}>{m.email || '—'}</p>
                    <p style={{ fontSize: '12px', color: '#a0a0a0' }}>{m.regDate?.slice(0, 10) || '—'}</p>
                  </div>
                  <span style={{ fontSize: '12px', color: '#5a5a5a' }}>
                    {m.birthDate || '미입력'} · {genderLabel(m.gender)}
                  </span>
                  <span style={{ fontSize: '12px', fontWeight: '700', color: m.status === 'SUSPENDED' ? '#c8102e' : '#155724' }}>
                    {m.status === 'SUSPENDED' ? `정지 (${reasonLabel(m.statusReason)})` : m.status === 'WITHDRAWN' ? '탈퇴' : '정상'}
                  </span>
                  <span>
                    <span style={{
                      fontSize: '10px', fontWeight: '700', letterSpacing: '1.5px',
                      padding: '3px 8px',
                      background: m.role === 'ROLE_ADMIN' ? '#0a0a0a' : '#f0f0f0',
                      color: m.role === 'ROLE_ADMIN' ? '#fff' : '#5a5a5a',
                    }}>
                      {roleLabel(m.role)}
                    </span>
                  </span>
                  <div style={{ textAlign: 'right', display: 'flex', gap: '6px', justifyContent: 'flex-end', flexWrap: 'wrap' }}>
                    {m.status === 'WITHDRAWN' ? (
                      <span style={{ fontSize: '12px', color: '#a0a0a0' }}>{m.withdrawDate?.slice(0, 10)} 탈퇴</span>
                    ) : (<>
                    {m.role !== 'ROLE_ADMIN' && (m.status === 'SUSPENDED' ? (
                      <button onClick={() => handleActivate(m)} className="btn btn-outline-dark" style={{ fontSize: '11px', padding: '6px 10px' }}>
                        해제
                      </button>
                    ) : (
                      <button onClick={() => handleSuspend(m)} className="btn btn-outline-dark" style={{ fontSize: '11px', padding: '6px 10px' }}>
                        정지
                      </button>
                    ))}
                    <button onClick={() => setEditing({ memberNo: m.memberNo, birthDate: m.birthDate || '', gender: m.gender || '' })}
                      className="btn btn-outline-dark" style={{ fontSize: '11px', padding: '6px 10px' }}>
                      수정
                    </button>
                    {m.role !== 'ROLE_ADMIN' && (
                      <button
                        onClick={() => handleDelete(m.memberNo, m.name)}
                        className="btn btn-outline-dark"
                        style={{ fontSize: '11px', padding: '6px 14px', color: '#c8102e', borderColor: '#c8102e' }}
                      >
                        강제탈퇴
                      </button>
                    )}
                    </>)}
                  </div>
                </div>
                {editing?.memberNo === m.memberNo && (
                  <div style={{ display: 'flex', gap: '16px', alignItems: 'flex-end', padding: '0 0 24px 50px', flexWrap: 'wrap' }}>
                    <div className="form-group" style={{ marginBottom: 0 }}>
                      <label>생년월일</label>
                      <input type="date" value={editing.birthDate} min="1900-01-01"
                        onChange={e => setEditing(p => ({ ...p, birthDate: e.target.value }))} />
                    </div>
                    <div className="form-group" style={{ marginBottom: 0 }}>
                      <label>성별</label>
                      <select value={editing.gender} onChange={e => setEditing(p => ({ ...p, gender: e.target.value }))}>
                        <option value="">선택 안 함</option>
                        <option value="MALE">남</option>
                        <option value="FEMALE">여</option>
                        <option value="OTHER">기타</option>
                      </select>
                    </div>
                    <button className="btn btn-dark" style={{ fontSize: '11px', padding: '8px 16px' }}
                      onClick={() => update(m, {
                        ...(editing.birthDate ? { birthDate: editing.birthDate } : {}),
                        ...(editing.gender ? { gender: editing.gender } : {}),
                      }, `${m.name}님의 정보를 수정했습니다`)}>
                      저장
                    </button>
                    <button className="btn btn-outline-dark" style={{ fontSize: '11px', padding: '8px 16px' }} onClick={() => setEditing(null)}>
                      취소
                    </button>
                    <p style={{ fontSize: '12px', color: '#a0a0a0', width: '100%', margin: 0 }}>
                      만 19세 미만 생년월일로 저장하면 자동으로 이용 정지돼요.
                    </p>
                  </div>
                )}
                {i < members.length - 1 && <div className="divider" />}
              </div>
            ))}
          </div>
        )}

        <PlaceExtractor showToast={showToast} />
        <VerificationReview showToast={showToast} />
        <PhotoChangeReview showToast={showToast} />
        <TagManager showToast={showToast} />
      </div>

      {toast && <div className="toast">{toast}</div>}
    </div>
  )
}
