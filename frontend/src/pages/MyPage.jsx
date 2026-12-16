import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  getMyInfo, updateMyInfo, saveMyPhotos, saveMyTags, getMyVerification, withdrawMyAccount, getMyBoards,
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
import Segmented from '../components/ui/Segmented'
import Toast, { useToast } from '../components/ui/Toast'
import Icon from '../components/Icon'
import { useConfirm } from '../components/ui/ConfirmDialog'


// 2026-12-16 B안: 검은 큰 헤더·큰 제목 없이 바로 "내 프로필 / 내 게시글" 세그먼트. 로그아웃은 맨 위 프로필 카드의 "프로필 미리보기" 옆 검정 버튼
// 프로필 탭 (UNIV3: 하단 탭 "프로필" /mypage, 2026-12-09 "마이페이지"에서 이름 변경. 학교 인증은 내 프로필 탭의 카드(U2), 차단·알림은 이후 단계에서 추가)
const tabs = [
  { key: 'profile',  label: '내 프로필' },
  { key: 'boards',   label: '내 게시글' },
]

export default function MyPage() {
  const { member, logout } = useAuth()
  const navigate = useNavigate()
  const [activeTab, setActiveTab] = useState('profile')
  const [toast, showToast] = useToast()

  // 화면이 바뀌어도 남아 있는 Navbar가 state.toast를 3초 보여줌 (위쪽 바 로그아웃이 하던 안내, U6)
  const handleLogout = () => { logout(); navigate('/', { state: { toast: '로그아웃 되었습니다' } }) }

  return (
    <div className="page">
      <div className="container mp-page">
        <Segmented label="프로필 메뉴" items={tabs} value={activeTab} onChange={setActiveTab} />

        {/* Content */}
        {activeTab === 'boards' && <MyBoardsTab />}
        {activeTab === 'profile' && (
          <ProfileTab showToast={showToast} onLogout={handleLogout} />
        )}
      </div>

      <Toast message={toast} />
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
    <div className="ui-card" style={{ padding: '32px 20px', textAlign: 'center' }}>
      <p className="ui-meta" style={{ margin: 0, fontSize: 'var(--fs-15)' }}>작성한 게시글이 없어요</p>
    </div>
  )

  return (
    <ul className="ui-card mp-boards" aria-label="내 게시글">
      {boards.map(board => (
        <li key={board.boardId}>
          <Link to={`/boards/${board.boardId}`} className="mp-board-row"
            onClick={e => { if (board.hidden) e.preventDefault() }}   // 숨겨진 글은 관리자만 열 수 있음
          >
            <span style={{ minWidth: 0 }}>
              <span className="mp-board-title">{board.title}</span>
              <span className="ui-meta" style={{ display: 'block', fontSize: 'var(--fs-12)', marginTop: '2px' }}>
                {board.regDate?.slice(0, 10)} · 조회 {board.viewCount || 0}
                {board.hidden && <b className="board-hidden" style={{ marginLeft: '6px' }}>신고로 숨겨짐</b>}
              </span>
            </span>
            <Icon name="chevron" size={16} />
          </Link>
        </li>
      ))}
    </ul>
  )
}

/* ── 프로필 탭 ── */
// 카드마다 톱니로 자기 항목만 수정 (PUT /members/my는 보낸 항목만 바꿈), 사진은 누를 때마다 바로 저장
function ProfileTab({ showToast, onLogout }) {
  const [confirmEl, confirm] = useConfirm()
  const [info, setInfo] = useState(null)
  const [editingCard, setEditingCard] = useState(null)   // 'account' | 'public' | 'intro' | 'tags' | null (한 번에 하나)
  const [form, setForm] = useState({})
  const [saving, setSaving] = useState(false)
  const [cardError, setCardError] = useState('')
  const [previewOpen, setPreviewOpen] = useState(false)
  const navigate = useNavigate()

  useEffect(() => { getMyInfo().then(r => setInfo(r.data)) }, [])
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
    return confirm({ title: '대표 사진을 바꿀까요?', message: '대표 사진을 바꾸면 검수 중인 본인확인 신청이 취소돼요.', confirmLabel: '바꾸기' })
  }

  // 탈퇴: 비밀번호 재확인 → 익명화 (개인정보·글·댓글 삭제, 남는 기록과 기간은 개인정보처리방침 5항)
  const [withdrawOpen, setWithdrawOpen] = useState(false)
  const [withdrawPwd, setWithdrawPwd] = useState('')

  const handleWithdraw = async () => {
    if (!withdrawPwd) { showToast('비밀번호를 입력해 주세요'); return }
    if (!(await confirm({ title: '정말 탈퇴할까요?', message: '개인정보와 작성한 글·댓글이 삭제되고 되돌릴 수 없어요. 일부 기록은 개인정보처리방침에 적힌 기간 동안 남아요.', confirmLabel: '탈퇴하기', danger: true }))) return
    try {
      await withdrawMyAccount(withdrawPwd)
      onLogout()
      navigate('/')
    } catch (err) {
      showToast(err.response?.data?.message || '탈퇴에 실패했습니다')
    }
  }

  if (!info) return <div className="loading">불러오는 중</div>

  // 다른 사람에게 보이는 모습 = 로그인한 사용자가 받는 공개 프로필 (아이디·이메일·생년월일 제외)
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
    <div className="mp-stack">
      {confirmEl}
      {/* 맨 위: 대표 사진(보기 전용) + 닉네임 */}
      <div className="ui-card mp-head">
        <div className="photo-frame mp-head-photo">
          {info.profileImg ? (
            <img src={info.profileImg} alt="대표 사진" />
          ) : (
            <div style={{ width: '100%', height: '100%', background: 'var(--c-avatar)', color: 'var(--c-sub3)', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
              <Icon name="person" size={40} />
            </div>
          )}
        </div>
        <div>
          <p style={{ fontSize: 'var(--fs-22)', fontWeight: 'var(--fw-title)', letterSpacing: '-0.4px', margin: 0 }}>{info.name}{info.schoolVerified && <VerifiedBadge size={22} schoolName={info.schoolName} />}</p>
          {meta && <p className="ui-meta" style={{ fontSize: 'var(--fs-14)', margin: '4px 0 0' }}>{meta}</p>}
        </div>
        {/* 2026-12-16: 미리보기·로그아웃을 프로필 카드 안에 나란히 (검정 바탕·흰 글자, 같은 높이, 좁은 화면에서도 한 줄) */}
        <div className="mp-head-actions">
          <button type="button" onClick={() => setPreviewOpen(true)} className="ui-btn primary sm">프로필 미리보기</button>
          <button type="button" onClick={onLogout} className="ui-btn primary sm">로그아웃</button>
        </div>
      </div>

      {/* 사진 */}
      <section className="ui-card mp-card">
        <h3 className="mp-h3">사진</h3>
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
                <label htmlFor="my-current-pwd">현재 비밀번호</label>
                <input id="my-current-pwd" type="password" value={form.currentPwd || ''} required style={inputStyle}
                  onChange={e => setForm(p => ({ ...p, currentPwd: e.target.value }))} />
              </div>
              <div className="form-group" style={{ marginTop: '12px' }}>
                <label htmlFor="my-new-pwd">새 비밀번호</label>
                <input id="my-new-pwd" type="password" value={form.pwd || ''} required placeholder="8~64자, 영문과 숫자 포함" style={inputStyle}
                  onChange={e => setForm(p => ({ ...p, pwd: e.target.value }))} />
              </div>
              <p style={{ fontSize: '12px', color: 'var(--c-sub2)', marginTop: '10px' }}>이메일·생년월일은 바꿀 수 없어요.</p>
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
                <label htmlFor="my-name">닉네임</label>
                <input id="my-name" value={form.name || ''} required maxLength={10} placeholder="2~10자" style={inputStyle}
                  onChange={e => setForm(p => ({ ...p, name: e.target.value }))} />
              </div>
              <p style={{ fontSize: '12px', color: 'var(--c-sub2)', marginTop: '10px' }}>성별·나이는 바꿀 수 없어요.</p>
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
                <label htmlFor="my-headline">한 줄 메시지 <span style={{ fontWeight: 400, color: 'var(--c-sub2)' }}>(로그인하지 않은 사람에게도 보여요)</span></label>
                <input id="my-headline" value={form.headline || ''} maxLength={40} placeholder="예: 주말엔 전시 보러 가요" style={inputStyle}
                  onChange={e => setForm(p => ({ ...p, headline: e.target.value }))} />
                <p style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', textAlign: 'right', marginTop: '4px' }}>{(form.headline || '').length}/40</p>
              </div>
              <div className="form-group" style={{ marginTop: '8px' }}>
                <label htmlFor="my-introduce">자기소개</label>
                <textarea id="my-introduce" value={form.introduce || ''} maxLength={500} placeholder="간단한 자기소개를 입력하세요"
                  style={{ minHeight: '120px', marginTop: '6px' }}
                  onChange={e => setForm(p => ({ ...p, introduce: e.target.value }))} />
                <p style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', textAlign: 'right', marginTop: '4px' }}>{(form.introduce || '').length}/500</p>
              </div>
              <p style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>전화번호, 이메일, 카카오톡·인스타그램 아이디, 링크는 적을 수 없어요.</p>
              <EditActions saving={saving} error={cardError} onCancel={cancelEdit} />
            </form>
          }
        />

        {identityOn && (
          <VerificationCard verification={verification} hasPhoto={(info.photos || []).length > 0}
            onChange={setVerification} showToast={showToast} />
        )}
      </div>

      {/* 2026-12-16: 취향 태그 + 차단한 계정 2열(같은 높이), 360px 미만 1열. 태그 수정 중에는 태그 카드만 한 줄 전체 */}
      <div className="mp-pair">
        <ProfileSection title="취향 태그" className={editingCard === 'tags' ? 'mp-pair-wide' : undefined} note="로그인한 사람에게 보여요"
          editing={editingCard === 'tags'} onEdit={() => startEdit('tags')}
          view={info.tags?.length ? (
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '6px' }}>
              {info.tags.map(t => <span key={t.tagId} className="ui-chip" style={{ cursor: 'default' }}>{t.name}</span>)}
            </div>
          ) : <p className="ui-meta" style={{ margin: 0 }}>없어요</p>}
          edit={
            <form onSubmit={e => saveCard(e, form.tagIds, '취향 태그를 저장했습니다', saveMyTags)}>
              <TagSelector value={form.tagIds || []} onChange={ids => setForm(p => ({ ...p, tagIds: ids }))} disabled={saving} />
              <EditActions saving={saving} error={cardError} onCancel={cancelEdit} />
            </form>
          }
        />
        <BlockList showToast={showToast} />
      </div>

      {/* 회원 탈퇴 */}
      <section className="ui-card mp-card" aria-labelledby="withdraw-title">
        <h3 id="withdraw-title" className="mp-h3" style={{ marginBottom: '4px' }}>회원 탈퇴</h3>
        <p className="ui-meta" style={{ margin: '0 0 12px' }}>탈퇴하면 되돌릴 수 없어요.</p>
        <button type="button" onClick={() => { setWithdrawOpen(o => !o); setWithdrawPwd('') }} className="ui-btn danger-soft sm" aria-expanded={withdrawOpen}>
          회원 탈퇴
        </button>
        {withdrawOpen && (
          <div className="ui-warn" style={{ marginTop: '14px' }}>
            <p style={{ fontSize: 'var(--fs-14)', color: 'var(--c-sub1)', lineHeight: 1.7, margin: '0 0 12px' }}>
              탈퇴하면 프로필·사진·이메일·생년월일 등 개인정보와 <strong>작성한 글·댓글이 바로 삭제돼요.</strong> 답글이 달린 댓글은 내용 없이 자리만 남아요.
              미팅 기록 등 일부 기록은 정해진 기간 보관한 뒤 지워요(<Link to="/privacy">개인정보처리방침</Link> 5항). 되돌릴 수 없어요.
            </p>
            <div className="form-group">
              <label htmlFor="withdraw-pwd">비밀번호 확인</label>
              <input id="withdraw-pwd" type="password" value={withdrawPwd} onChange={e => setWithdrawPwd(e.target.value)} placeholder="현재 비밀번호" />
            </div>
            <button type="button" onClick={handleWithdraw} className="ui-btn danger" style={{ marginTop: '12px' }}>
              탈퇴하기
            </button>
          </div>
        )}
      </section>

      {previewOpen && (
        <ProfileModal profile={publicView} title="프로필 미리보기" onClose={() => setPreviewOpen(false)} />
      )}
    </div>
  )
}
