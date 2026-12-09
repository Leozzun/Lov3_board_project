import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  getMyInfo, updateMyInfo, saveMyPhotos, saveMyTags, getMyContact, saveMyContact, getMyVerification, withdrawMyAccount, getMyBoards,
} from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import TagSelector from '../components/TagSelector'
import PhotoGrid from '../components/profile/PhotoGrid'
import ProfileModal from '../components/profile/ProfileModal'
import ProfileSection, { Field, EditActions } from '../components/profile/ProfileSection'
import { genderLabel } from '../components/profile/ProfileCard'
import VerifiedBadge from '../components/profile/VerifiedBadge'
import VerificationCard from '../components/profile/VerificationCard'
import SchoolCard from '../components/profile/SchoolCard'
import BlockList from '../components/profile/BlockList'
import { loadFeatures } from '../utils/features'

const REVEAL_LABELS = { KAKAO: '카카오톡', INSTAGRAM: '인스타그램' }

// 프로필 탭 (UNIV3: 하단 탭 "프로필" /mypage, 2026-12-09 "마이페이지"에서 이름 변경. 학교 인증은 내 프로필 탭의 카드(U2), 차단·알림은 이후 단계에서 추가)
const tabs = [
  { key: 'profile',  label: '내 프로필' },
  { key: 'boards',   label: '내 게시글' },
]

export default function MyPage() {
  const { member, logout } = useAuth()
  const navigate = useNavigate()
  const [activeTab, setActiveTab] = useState('profile')
  const [toast, setToast] = useState('')

  const showToast = (msg) => { setToast(msg); setTimeout(() => setToast(''), 3000) }
  const handleLogout = () => { logout(); navigate('/') }

  return (
    <div className="page">
      {/* Profile header */}
      <div style={{ background: '#0a0a0a', padding: '100px 0 80px' }}>
        <div className="container">
          <p style={{
            fontSize: '11px', fontWeight: '700', letterSpacing: '4px',
            color: 'rgba(255,255,255,0.3)', textTransform: 'uppercase', marginBottom: '20px',
          }}>
            Profile
          </p>
          <div style={{ display: 'flex', alignItems: 'flex-end', justifyContent: 'space-between', flexWrap: 'wrap', gap: '24px' }}>
            <div>
              <h1 style={{ fontSize: 'clamp(32px, 5vw, 56px)', fontWeight: '800', color: '#fff', letterSpacing: '-1px', lineHeight: 1.05 }}>
                {member?.name}
              </h1>
              <p style={{ fontSize: '15px', color: 'rgba(255,255,255,0.4)', marginTop: '12px', letterSpacing: '0.3px' }}>
                @{member?.id}
                {member?.role === 'ROLE_ADMIN' && (
                  <span style={{
                    marginLeft: '12px', fontSize: '10px', fontWeight: '700', letterSpacing: '2px',
                    background: 'rgba(255,255,255,0.1)', color: 'rgba(255,255,255,0.6)',
                    padding: '3px 10px', textTransform: 'uppercase',
                  }}>ADMIN</span>
                )}
              </p>
            </div>
            <button onClick={handleLogout} className="btn btn-outline-white" style={{ fontSize: '12px' }}>
              로그아웃
            </button>
          </div>
        </div>
      </div>

      <div className="container" style={{ padding: '0 40px' }}>
        {/* Tabs */}
        <div className="mypage-tabs" style={{ display: 'flex', borderBottom: '1px solid #e8e8e8' }}>
          {tabs.map(({ key, label }) => (
            <button key={key} onClick={() => setActiveTab(key)} className="mypage-tab-btn" style={{
              padding: '24px 0', marginRight: '40px',
              background: 'none', border: 'none',
              fontSize: '14px', fontWeight: '700', letterSpacing: '0.5px',
              color: activeTab === key ? '#0a0a0a' : '#c0c0c0',
              borderBottom: activeTab === key ? '2px solid #0a0a0a' : '2px solid transparent',
              marginBottom: '-1px', transition: 'all 0.2s', cursor: 'pointer',
            }}>
              {label}
            </button>
          ))}
        </div>

        {/* Content */}
        <div style={{ padding: '64px 0' }}>
          {activeTab === 'boards' && <MyBoardsTab />}
          {activeTab === 'profile' && (
            <ProfileTab showToast={showToast} onLogout={handleLogout} />
          )}
        </div>
      </div>

      {toast && <div className="toast">{toast}</div>}
    </div>
  )
}

/* ── 내 게시글 탭 ── */
function MyBoardsTab() {
  const [boards, setBoards] = useState([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    getMyBoards()
      .then(r => setBoards(r.data))
      .finally(() => setLoading(false))
  }, [])

  if (loading) return <div className="loading">불러오는 중</div>
  if (boards.length === 0) return (
    <div className="empty">
      <div className="empty-icon">📝</div>
      <p>작성한 게시글이 없어요</p>
    </div>
  )

  return (
    <div>
      <div style={{
        display: 'grid', gridTemplateColumns: '1fr 80px',
        padding: '12px 0', borderBottom: '2px solid #0a0a0a',
        fontSize: '11px', fontWeight: '700', letterSpacing: '1.5px',
        textTransform: 'uppercase', color: '#a0a0a0',
      }}>
        <span>제목</span>
        <span style={{ textAlign: 'right' }}>조회</span>
      </div>
      {boards.map((board, i) => (
        <div key={board.boardId}>
          <Link to={`/boards/${board.boardId}`} style={{
            display: 'grid', gridTemplateColumns: '1fr 80px',
            alignItems: 'center', padding: '24px 0', gap: '24px',
            transition: 'opacity 0.2s',
          }}
            onMouseEnter={e => e.currentTarget.style.opacity = '0.5'}
            onMouseLeave={e => e.currentTarget.style.opacity = '1'}
            onClick={e => { if (board.hidden) e.preventDefault() }}   // 숨겨진 글은 관리자만 열 수 있음
          >
            <div>
              <p style={{ fontSize: '16px', fontWeight: '600', letterSpacing: '-0.2px', marginBottom: '4px' }}>
                {board.title}
                {board.hidden && <span style={{ marginLeft: '8px', fontSize: '11px', fontWeight: 700, color: '#c8102e' }}>신고로 숨겨짐</span>}
              </p>
              <p style={{ fontSize: '13px', color: '#a0a0a0' }}>
                {board.regDate?.slice(0, 10)}
              </p>
            </div>
            <span style={{ fontSize: '13px', color: '#a0a0a0', textAlign: 'right' }}>
              {board.viewCount || 0}
            </span>
          </Link>
          {i < boards.length - 1 && <div className="divider" />}
        </div>
      ))}
    </div>
  )
}

/* ── 프로필 탭 ── */
// 카드마다 톱니로 자기 항목만 수정 (PUT /members/my는 보낸 항목만 바꿈), 사진은 누를 때마다 바로 저장
function ProfileTab({ showToast, onLogout }) {
  const [info, setInfo] = useState(null)
  const [editingCard, setEditingCard] = useState(null)   // 'account' | 'public' | 'intro' | 'tags' | 'contact' | null (한 번에 하나)
  const [form, setForm] = useState({})
  const [saving, setSaving] = useState(false)
  const [cardError, setCardError] = useState('')
  const [previewOpen, setPreviewOpen] = useState(false)
  const navigate = useNavigate()

  const [contact, setContact] = useState(null)   // 연락처는 본인 전용 API로 따로 받음

  useEffect(() => { getMyInfo().then(r => setInfo(r.data)) }, [])
  useEffect(() => { getMyContact().then(r => setContact(r.data)).catch(() => {}) }, [])
  // 본인확인(셀카)은 기능이 켜져 있을 때만 (feature.identity-verification, U2부터 기본 꺼짐)
  const [identityOn, setIdentityOn] = useState(false)
  const [verification, setVerification] = useState(null)
  const loadVerification = () => getMyVerification().then(r => setVerification(r.data)).catch(() => {})
  useEffect(() => {
    loadFeatures().then(f => {
      setIdentityOn(f.identityVerification)
      if (f.identityVerification) loadVerification()
    })
  }, [])

  const startEdit = (card) => {
    setCardError('')
    setEditingCard(card)
    if (card === 'account') setForm({ currentPwd: '', pwd: '' })
    if (card === 'public') setForm({ name: info.name || '' })
    if (card === 'intro') setForm({ headline: info.headline || '', introduce: info.introduce || '' })
    if (card === 'tags') setForm({ tagIds: (info.tags || []).map(t => t.tagId) })
    if (card === 'contact') setForm({ kakaoId: contact?.kakaoId || '', instagramId: contact?.instagramId || '', revealType: contact?.revealType || '' })
  }
  const cancelEdit = () => { setEditingCard(null); setCardError('') }

  // 카드 저장: 그 카드의 항목만 보냄 (태그는 saveMyTags)
  const saveCard = async (e, body, doneMessage, request = updateMyInfo) => {
    e.preventDefault()
    setSaving(true)
    setCardError('')
    try {
      const res = await request(body)
      setInfo(res.data)
      setEditingCard(null)
      showToast(doneMessage)
    } catch (err) {
      setCardError(err.response?.data?.message || '수정에 실패했습니다')
    } finally {
      setSaving(false)
    }
  }

  // 연락처: 두 칸을 그대로 보냄 (빈 칸 = 지움), 둘 다 있을 때만 공개할 연락처를 보냄
  const handleSaveContact = async (e) => {
    e.preventDefault()
    const both = form.kakaoId.trim() && form.instagramId.trim()
    if (both && !form.revealType) { setCardError('공개할 연락처를 골라 주세요.'); return }
    setSaving(true)
    setCardError('')
    try {
      const body = { kakaoId: form.kakaoId, instagramId: form.instagramId }
      if (both) body.revealType = form.revealType
      const res = await saveMyContact(body)
      setContact(res.data)
      setEditingCard(null)
      showToast('연락처를 저장했습니다')
    } catch (err) {
      setCardError(err.response?.data?.message || '저장에 실패했습니다')
    } finally {
      setSaving(false)
    }
  }

  const handleSavePhotos = async (keys) => {
    const res = await saveMyPhotos(keys)
    setInfo(res.data)
    if (identityOn) loadVerification()   // 대표 사진이 바뀌면 검수 중 신청이 바뀔 수 있음
  }

  // 대표 사진이 바뀔 때: 검수 중인 본인확인 신청이 취소되면 먼저 확인
  // (배지가 있으면 배지는 유지되고, 새 대표 사진은 관리자가 확인 — 사용자에게 묻지 않음)
  const confirmMainChange = (nextKeys) => {
    const oldMain = (info.photos || [])[0]?.key
    if (oldMain === nextKeys[0] || verification?.status !== 'SUBMITTED') return true
    return window.confirm('대표 사진을 바꾸면 검수 중인 본인확인 신청이 취소돼요.\n계속할까요?')
  }

  // 탈퇴: 비밀번호 재확인 → 익명화 (개인정보 삭제, 작성한 글·댓글도 모두 삭제)
  const [withdrawOpen, setWithdrawOpen] = useState(false)
  const [withdrawPwd, setWithdrawPwd] = useState('')

  const handleWithdraw = async () => {
    if (!withdrawPwd) { showToast('비밀번호를 입력해 주세요'); return }
    if (!window.confirm('정말 탈퇴하시겠어요? 되돌릴 수 없어요.')) return
    try {
      await withdrawMyAccount(withdrawPwd)
      onLogout()
      navigate('/')
    } catch (err) {
      showToast(err.response?.data?.message || '탈퇴에 실패했습니다')
    }
  }

  if (!info) return <div className="loading">불러오는 중</div>

  // 다른 사람에게 보이는 모습 = 로그인한 사용자가 받는 공개 프로필 (아이디·이메일·생년월일·연락처 제외)
  const publicView = {
    name: info.name,
    gender: info.gender,
    age: info.age,
    headline: info.headline,
    photos: (info.photos || []).map(p => p.url),
    introduce: info.introduce,
    verified: info.schoolVerified,      // 배지 = 학교 인증 (U2)
    schoolName: info.schoolName,
    tags: (info.tags || []).map(t => t.name),
  }
  const meta = [genderLabel(info.gender), info.age != null ? `${info.age}세` : null].filter(Boolean).join(' · ')
  const inputStyle = { marginTop: '6px' }

  return (
    <div>
      {/* 맨 위: 대표 사진(보기 전용) + 닉네임 */}
      <div style={{ display: 'flex', alignItems: 'flex-end', gap: '28px', flexWrap: 'wrap', marginBottom: '48px' }}>
        <div className="photo-frame" style={{ width: '200px', flexShrink: 0 }}>
          {info.profileImg ? (
            <img src={info.profileImg} alt="대표 사진" />
          ) : (
            <div style={{ width: '100%', height: '100%', background: '#0a0a0a', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
              <span style={{ fontSize: '56px', color: '#fff', fontWeight: '700' }}>{info.name?.[0]}</span>
            </div>
          )}
        </div>
        <div>
          <p style={{ fontSize: '28px', fontWeight: '800', letterSpacing: '-0.5px' }}>{info.name}{info.schoolVerified && <VerifiedBadge size={22} schoolName={info.schoolName} />}</p>
          {meta && <p style={{ fontSize: '14px', color: '#5a5a5a', marginTop: '4px' }}>{meta}</p>}
          <button onClick={() => setPreviewOpen(true)} className="btn btn-outline-dark" style={{ fontSize: '12px', marginTop: '16px' }}>
            프로필 미리보기
          </button>
        </div>
      </div>

      {/* 사진 */}
      <section style={{ marginBottom: '48px' }}>
        <h3 style={{ fontSize: '15px', fontWeight: '700', marginBottom: '16px' }}>사진</h3>
        <PhotoGrid photos={info.photos || []} onSave={handleSavePhotos} showToast={showToast} confirmChange={confirmMainChange} />
      </section>

      {/* 정보 카드: PC 2열 / 모바일 1열 */}
      <div className="profile-grid">
        <SchoolCard info={info} onInfoChange={changes => setInfo(p => ({ ...p, ...changes }))} showToast={showToast} />

        <ProfileSection title="계정" note="나만 볼 수 있어요"
          editing={editingCard === 'account'} onEdit={() => startEdit('account')}
          view={<>
            <Field label="아이디" value={info.id} />
            <Field label="이메일" value={info.email} />
            <Field label="생년월일" value={info.birthDate} />
            <Field label="비밀번호" value="••••••••" />
          </>}
          edit={
            <form onSubmit={e => saveCard(e, { currentPwd: form.currentPwd, pwd: form.pwd }, '비밀번호를 바꿨습니다')}>
              <div className="form-group">
                <label>현재 비밀번호</label>
                <input type="password" value={form.currentPwd || ''} required style={inputStyle}
                  onChange={e => setForm(p => ({ ...p, currentPwd: e.target.value }))} />
              </div>
              <div className="form-group" style={{ marginTop: '12px' }}>
                <label>새 비밀번호</label>
                <input type="password" value={form.pwd || ''} required placeholder="8~64자, 영문과 숫자 포함" style={inputStyle}
                  onChange={e => setForm(p => ({ ...p, pwd: e.target.value }))} />
              </div>
              <p style={{ fontSize: '12px', color: '#a0a0a0', marginTop: '10px' }}>이메일·생년월일은 바꿀 수 없어요.</p>
              <EditActions saving={saving} error={cardError} onCancel={cancelEdit} />
            </form>
          }
        />

        <ProfileSection title="공개 프로필" note="모두에게 보여요"
          editing={editingCard === 'public'} onEdit={() => startEdit('public')}
          view={<>
            <Field label="닉네임" value={info.name} />
            <Field label="성별" value={genderLabel(info.gender)} />
            <Field label="나이" value={info.age != null ? `${info.age}세` : null} />
          </>}
          edit={
            <form onSubmit={e => saveCard(e, { name: form.name }, '공개 프로필을 수정했습니다')}>
              <div className="form-group">
                <label>닉네임</label>
                <input value={form.name || ''} required maxLength={10} placeholder="2~10자" style={inputStyle}
                  onChange={e => setForm(p => ({ ...p, name: e.target.value }))} />
              </div>
              <p style={{ fontSize: '12px', color: '#a0a0a0', marginTop: '10px' }}>성별·나이는 바꿀 수 없어요.</p>
              <EditActions saving={saving} error={cardError} onCancel={cancelEdit} />
            </form>
          }
        />

        <ProfileSection title="소개" note="한 줄 메시지는 모두에게, 자기소개는 로그인한 사람에게 보여요"
          editing={editingCard === 'intro'} onEdit={() => startEdit('intro')}
          view={<>
            <Field label="한 줄 메시지" value={info.headline} />
            <Field label="자기소개" value={info.introduce} />
          </>}
          edit={
            <form onSubmit={e => saveCard(e, { headline: form.headline, introduce: form.introduce }, '소개를 수정했습니다')}>
              <div className="form-group">
                <label>한 줄 메시지 <span style={{ fontWeight: 400, color: '#a0a0a0' }}>(로그인하지 않은 사람에게도 보여요)</span></label>
                <input value={form.headline || ''} maxLength={40} placeholder="예: 주말엔 전시 보러 가요" style={inputStyle}
                  onChange={e => setForm(p => ({ ...p, headline: e.target.value }))} />
                <p style={{ fontSize: '11px', color: '#a0a0a0', textAlign: 'right', marginTop: '4px' }}>{(form.headline || '').length}/40</p>
              </div>
              <div className="form-group" style={{ marginTop: '8px' }}>
                <label>자기소개</label>
                <textarea value={form.introduce || ''} maxLength={500} placeholder="간단한 자기소개를 입력하세요"
                  style={{ minHeight: '120px', marginTop: '6px' }}
                  onChange={e => setForm(p => ({ ...p, introduce: e.target.value }))} />
                <p style={{ fontSize: '11px', color: '#a0a0a0', textAlign: 'right', marginTop: '4px' }}>{(form.introduce || '').length}/500</p>
              </div>
              <p style={{ fontSize: '12px', color: '#a0a0a0' }}>전화번호, 이메일, 카카오톡·인스타그램 아이디, 링크는 적을 수 없어요.</p>
              <EditActions saving={saving} error={cardError} onCancel={cancelEdit} />
            </form>
          }
        />

        <ProfileSection title="취향 태그" note="로그인한 사람에게 보여요"
          editing={editingCard === 'tags'} onEdit={() => startEdit('tags')}
          view={info.tags?.length ? (
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '6px' }}>
              {info.tags.map(t => <span key={t.tagId} style={{ fontSize: '13px', padding: '4px 10px', border: '1px solid #e0e0e0' }}>{t.name}</span>)}
            </div>
          ) : <Field label="태그" value={null} />}
          edit={
            <form onSubmit={e => saveCard(e, form.tagIds, '취향 태그를 저장했습니다', saveMyTags)}>
              <TagSelector value={form.tagIds || []} onChange={ids => setForm(p => ({ ...p, tagIds: ids }))} disabled={saving} />
              <EditActions saving={saving} error={cardError} onCancel={cancelEdit} />
            </form>
          }
        />

        {identityOn && (
          <VerificationCard verification={verification} hasPhoto={(info.photos || []).length > 0}
            onChange={setVerification} showToast={showToast} />
        )}

        <ProfileSection title="연락처" note="나만 볼 수 있어요 · 과팅·학팅 매칭이 확정되면, 공개 전에 한 번 더 확인해요"
          editing={editingCard === 'contact'} onEdit={() => startEdit('contact')}
          view={<>
            <Field label="카카오톡 ID" value={contact?.kakaoId} />
            <Field label="인스타그램" value={contact?.instagramId ? `@${contact.instagramId}` : null} />
            <Field label="공개할 연락처" value={REVEAL_LABELS[contact?.revealType]} />
          </>}
          edit={
            <form onSubmit={handleSaveContact}>
              <div className="form-group">
                <label>카카오톡 ID</label>
                <input value={form.kakaoId || ''} maxLength={20} placeholder="영문, 숫자, . _ - (4~20자)" style={inputStyle} autoComplete="off"
                  onChange={e => setForm(p => ({ ...p, kakaoId: e.target.value }))} />
              </div>
              <div className="form-group" style={{ marginTop: '12px' }}>
                <label>인스타그램 ID</label>
                <input value={form.instagramId || ''} maxLength={31} placeholder="@ 없이 (영문, 숫자, . _)" style={inputStyle} autoComplete="off"
                  onChange={e => setForm(p => ({ ...p, instagramId: e.target.value }))} />
              </div>
              <p style={{ fontSize: '12px', color: '#5a5a5a', lineHeight: 1.6, marginTop: '10px' }}>
                인스타 ID를 공개하면 상대가 게시물과 팔로워까지 볼 수 있어요. 부계정이나 카카오톡 ID를 쓰는 것도 방법이에요.
              </p>
              {form.kakaoId?.trim() && form.instagramId?.trim() && (
                <fieldset style={{ border: 'none', padding: 0, marginTop: '12px' }}>
                  <legend style={{ fontSize: '12px', fontWeight: '700', marginBottom: '6px' }}>공개할 연락처</legend>
                  {['KAKAO', 'INSTAGRAM'].map(type => (
                    <label key={type} style={{ marginRight: '16px', fontSize: '14px' }}>
                      <input type="radio" name="revealType" value={type} checked={form.revealType === type}
                        onChange={() => setForm(p => ({ ...p, revealType: type }))} /> {REVEAL_LABELS[type]}
                    </label>
                  ))}
                  <p style={{ fontSize: '11px', color: '#a0a0a0', marginTop: '4px' }}>공개 직전 확인창에서 바꿀 수 있어요.</p>
                </fieldset>
              )}
              <p style={{ fontSize: '12px', color: '#a0a0a0', marginTop: '10px' }}>둘 다 비우고 저장하면 연락처가 삭제돼요. 신청하려면 하나 이상 필요해요.</p>
              <EditActions saving={saving} error={cardError} onCancel={cancelEdit} />
            </form>
          }
        />
      </div>

      <BlockList showToast={showToast} />

      {/* 회원 탈퇴 */}
      <div style={{ marginTop: '64px' }}>
        <button onClick={() => { setWithdrawOpen(o => !o); setWithdrawPwd('') }} className="btn btn-outline-dark"
          style={{ fontSize: '12px', color: '#c8102e', borderColor: '#c8102e' }}>
          회원 탈퇴
        </button>
        {withdrawOpen && (
          <div style={{ marginTop: '24px', padding: '24px', border: '1px solid #c8102e', maxWidth: '420px' }}>
            <p style={{ fontSize: '13px', color: '#5a5a5a', lineHeight: 1.7, marginBottom: '16px' }}>
              탈퇴하면 프로필·사진·이메일·생년월일 등 개인정보는 바로 삭제되고,
              <strong> 작성한 글과 댓글이 모두 삭제돼요.</strong> 되돌릴 수 없어요.
            </p>
            <div className="form-group">
              <label>비밀번호 확인</label>
              <input type="password" value={withdrawPwd} onChange={e => setWithdrawPwd(e.target.value)} placeholder="현재 비밀번호" />
            </div>
            <button onClick={handleWithdraw} className="btn btn-outline-dark"
              style={{ fontSize: '12px', color: '#c8102e', borderColor: '#c8102e', marginTop: '16px' }}>
              탈퇴하기
            </button>
          </div>
        )}
      </div>

      {previewOpen && (
        <ProfileModal profile={publicView} title="프로필 미리보기" onClose={() => setPreviewOpen(false)} />
      )}
    </div>
  )
}
