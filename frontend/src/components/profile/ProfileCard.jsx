import { useState } from 'react'
import VerifiedBadge from './VerifiedBadge'
import Icon from '../Icon'

export const genderLabel = (g) => g === 'MALE' ? '남성' : g === 'FEMALE' ? '여성' : g === 'OTHER' ? '기타' : null

/**
 * 다른 사람에게 보이는 프로필 (게시글 작성자, 신청한 사람, 내 프로필 미리보기 공통)
 * - profile: 서버의 회원 공개 응답 (name, gender, age, photos(URL 목록), introduce)
 *   비로그인이면 photos·introduce가 없음 → 사진 대신 이름 첫 글자 + 로그인 안내
 * - 위 큰 사진은 보기 전용, 아래 사진을 누르면 위 사진이 바뀜
 * - 4-2: 한 줄 메시지(headline), 취향 태그(tags)가 오면 표시
 * - 대표 사진은 화면 높이의 40%까지만 (.profile-main-photo): 어떤 화면에서도 소개·태그까지 한 화면에 보이게 (2026-12-09)
 */
export default function ProfileCard({ profile }) {
  const photos = profile?.photos || []
  const [selected, setSelected] = useState(0)
  const main = photos[Math.min(selected, photos.length - 1)]
  const loggedInView = Array.isArray(profile?.photos)
  const meta = [genderLabel(profile?.gender), profile?.age != null ? `${profile.age}세` : null].filter(Boolean).join(' · ')

  return (
    <div>
      {/* 대표(선택한) 사진 */}
      <div className="photo-frame profile-main-photo">
        {main ? (
          <img src={main} alt={`${profile?.name} 사진`} />
        ) : (
          <div style={{ width: '100%', height: '100%', display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', background: 'var(--c-avatar)', color: 'var(--c-sub3)' }}>
            <Icon name="person" size={56} />
            {!loggedInView && (
              <span style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', marginTop: '12px' }}>로그인하면 사진을 볼 수 있어요</span>
            )}
          </div>
        )}
      </div>

      {/* 사진 목록 */}
      {photos.length > 1 && (
        <div style={{ display: 'flex', gap: '6px', justifyContent: 'center', marginTop: '8px', flexWrap: 'wrap' }}>
          {photos.map((url, i) => (
            <button key={url + i} type="button" onClick={() => setSelected(i)} aria-label={`${i + 1}번째 사진 보기`}
              style={{ width: '36px', minHeight: '44px', padding: 0, border: `2px solid ${i === selected ? 'var(--c-text)' : 'transparent'}`, borderRadius: '8px', overflow: 'hidden', background: 'none', cursor: 'pointer' }}>
              <div className="photo-frame"><img src={url} alt="" /></div>
            </button>
          ))}
        </div>
      )}

      {/* 정보 */}
      <div style={{ textAlign: 'center', marginTop: '12px' }}>
        <h2 style={{ fontSize: 'var(--fs-20)', fontWeight: 'var(--fw-title)', letterSpacing: '-0.4px' }}>
          {profile?.name}
          {profile?.verified && <VerifiedBadge size={18} schoolName={profile.schoolName} />}
        </h2>
        {meta && <p style={{ fontSize: '14px', color: 'var(--c-sub2)', marginTop: '4px' }}>{meta}</p>}
        {profile?.headline && <p style={{ fontSize: '14px', marginTop: '6px' }}>{profile.headline}</p>}
      </div>

      {loggedInView && (
        <div className="ui-card sm" style={{ marginTop: '14px', padding: '14px' }}>
          <p style={{ fontSize: 'var(--fs-13)', fontWeight: 'var(--fw-strong)', color: 'var(--c-sub2)', marginBottom: '6px' }}>자기소개</p>
          <p style={{ fontSize: '14px', lineHeight: 1.7, whiteSpace: 'pre-wrap', color: profile?.introduce ? 'var(--c-text)' : 'var(--c-sub2)' }}>
            {profile?.introduce || '아직 자기소개가 없어요'}
          </p>
          {profile?.tags?.length > 0 && (
            <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginTop: '10px' }}>
              {profile.tags.map(t => <span key={t} className="ui-chip" style={{ cursor: 'default' }}>{t}</span>)}
            </div>
          )}
        </div>
      )}
    </div>
  )
}
