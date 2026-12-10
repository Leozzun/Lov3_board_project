import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { adminGetVerifications, adminGetPhotoReviews, adminGetReports } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import MemberManager from '../components/admin/MemberManager'
import PlaceExtractor from '../components/admin/PlaceExtractor'
import PlaceManager from '../components/admin/PlaceManager'
import VerificationReview from '../components/admin/VerificationReview'
import PhotoChangeReview from '../components/admin/PhotoChangeReview'
import TagManager from '../components/admin/TagManager'
import SchoolManager from '../components/admin/SchoolManager'
import ReportManager from '../components/admin/ReportManager'
import MeetingManager from '../components/admin/MeetingManager'
import MeetingWarningManager from '../components/admin/MeetingWarningManager'
import { loadFeatures } from '../utils/features'

/**
 * 관리자 탭. 기능을 추가하려면 여기에 한 줄: { key(URL ?tab=), label, Component, countKey(대기 건수 배지, 선택), feature(켜졌을 때만, 선택) }
 * - 첫 번째 탭이 기본 (?tab 없거나 모르는 값)
 * - 대기 건수는 페이지에 들어올 때 한 번 세고, 그 탭에서 처리하면 컴포넌트가 onCount로 다시 알려줌
 */
const TABS = [
  { key: 'members', label: '회원 관리', Component: MemberManager },
  { key: 'schools', label: '학교 관리', Component: SchoolManager },
  { key: 'reports', label: '게시판 신고', Component: ReportManager, countKey: 'reports' },
  { key: 'meetings', label: '미팅 모임', Component: MeetingManager },
  { key: 'meeting-warnings', label: '미팅 경고', Component: MeetingWarningManager },
  { key: 'place-ai', label: 'AI 장소 추출', Component: PlaceExtractor },
  { key: 'places', label: '장소 관리', Component: PlaceManager },
  { key: 'verifications', label: '본인확인 검수', Component: VerificationReview, countKey: 'verifications', feature: 'identityVerification' },
  { key: 'photo-reviews', label: '사진 변경 확인', Component: PhotoChangeReview, countKey: 'photoReviews', feature: 'identityVerification' },
  { key: 'tags', label: '취향 태그', Component: TagManager },
]

// 탭 배지용 대기 건수 (feature: 그 기능이 켜졌을 때만 셈)
const COUNT_LOADERS = {
  reports: { load: () => adminGetReports('PENDING') },
  verifications: { load: adminGetVerifications, feature: 'identityVerification' },
  photoReviews: { load: adminGetPhotoReviews, feature: 'identityVerification' },
}

export default function Admin() {
  const { isAdmin } = useAuth()
  const navigate = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const [toast, setToast] = useState('')
  const [counts, setCounts] = useState({})
  const [features, setFeatures] = useState({})

  const showToast = (msg) => { setToast(msg); setTimeout(() => setToast(''), 3000) }
  const tabs = TABS.filter(t => !t.feature || features[t.feature])
  const current = tabs.find(t => t.key === searchParams.get('tab')) || tabs[0]

  useEffect(() => {
    if (!isAdmin) { navigate('/'); return }
    loadFeatures().then(f => {
      setFeatures(f)
      Object.entries(COUNT_LOADERS).filter(([, c]) => !c.feature || f[c.feature]).forEach(([key, { load }]) =>
        load().then(r => setCounts(c => ({ ...c, [key]: r.data.length }))).catch(() => {}))
    })
  }, [isAdmin])

  const selectTab = (key) => setSearchParams(key === tabs[0].key ? {} : { tab: key })
  const { Component } = current

  return (
    <div className="page">
      {/* Header */}
      <div style={{ background: '#0a0a0a', padding: '100px 0 0' }}>
        <div className="container">
          <p style={{
            fontSize: '11px', fontWeight: '700', letterSpacing: '4px',
            color: 'rgba(255,255,255,0.3)', textTransform: 'uppercase', marginBottom: '20px',
          }}>
            Admin
          </p>
          <h1 style={{
            fontSize: 'clamp(36px, 5vw, 64px)', fontWeight: '800',
            color: '#fff', letterSpacing: '-1.5px', lineHeight: 1.05, marginBottom: '40px',
          }}>
            {current.label}
          </h1>

          {/* 탭 메뉴 (좁은 화면은 가로 스크롤) */}
          <nav role="tablist" aria-label="관리자 메뉴" style={{ display: 'flex', gap: '4px', overflowX: 'auto', WebkitOverflowScrolling: 'touch', scrollbarWidth: 'thin' }}>
            {tabs.map(tab => {
              const active = tab.key === current.key
              const count = tab.countKey ? counts[tab.countKey] : 0
              return (
                <button key={tab.key} type="button" role="tab" aria-selected={active} onClick={() => selectTab(tab.key)}
                  style={{
                    flexShrink: 0, whiteSpace: 'nowrap', padding: '12px 16px', fontSize: '13px', fontWeight: active ? 700 : 500,
                    border: 'none', cursor: 'pointer', background: active ? '#fff' : 'transparent', color: active ? '#0a0a0a' : 'rgba(255,255,255,0.6)',
                  }}>
                  {tab.label}
                  {count > 0 && (
                    <span aria-label={`대기 ${count}건`} style={{ marginLeft: '6px', fontSize: '11px', fontWeight: 700, padding: '1px 6px', borderRadius: '999px', background: '#c8102e', color: '#fff' }}>
                      {count}
                    </span>
                  )}
                </button>
              )
            })}
          </nav>
        </div>
      </div>

      <div className="container" style={{ padding: '48px 40px 80px' }}>
        <Component key={current.key} showToast={showToast}
          onCount={current.countKey ? (n) => setCounts(c => ({ ...c, [current.countKey]: n })) : undefined} />
      </div>

      {toast && <div className="toast">{toast}</div>}
    </div>
  )
}
