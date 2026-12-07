import { useState } from 'react'

// 본인확인 배지 (관리자가 포즈 셀카와 프로필 사진을 비교해 승인)
export function VerifiedBadge() {
  return (
    <span title="관리자가 셀카로 본인임을 확인했어요"
      style={{ marginLeft: '8px', fontSize: '11px', fontWeight: '700', padding: '3px 8px', background: '#0a0a0a', color: '#fff', verticalAlign: 'middle', letterSpacing: 0 }}>
      ✓ 본인확인
    </span>
  )
}

export const genderLabel = (g) => g === 'MALE' ? '남성' : g === 'FEMALE' ? '여성' : g === 'OTHER' ? '기타' : null

/**
 * 다른 사람에게 보이는 프로필 (게시글 작성자, 신청한 사람, 내 프로필 미리보기 공통)
 * - profile: 서버의 회원 공개 응답 (name, gender, age, regions, photos(URL 목록), introduce)
 *   비로그인이면 photos·introduce가 없음 → 사진 대신 이름 첫 글자 + 로그인 안내
 * - 위 큰 사진은 보기 전용, 아래 사진을 누르면 위 사진이 바뀜
 * - 4-2: 한 줄 메시지(headline), 취향 태그(tags)가 오면 표시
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
      <div className="photo-frame" style={{ maxWidth: '320px', margin: '0 auto' }}>
        {main ? (
          <img src={main} alt={`${profile?.name} 사진`} />
        ) : (
          <div style={{ width: '100%', height: '100%', display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', background: '#0a0a0a' }}>
            <span style={{ fontSize: '56px', color: '#fff', fontWeight: '700' }}>{profile?.name?.[0]}</span>
            {!loggedInView && (
              <span style={{ fontSize: '12px', color: 'rgba(255,255,255,0.6)', marginTop: '12px' }}>로그인하면 사진을 볼 수 있어요</span>
            )}
          </div>
        )}
      </div>

      {/* 사진 목록 */}
      {photos.length > 1 && (
        <div style={{ display: 'flex', gap: '6px', justifyContent: 'center', marginTop: '10px', flexWrap: 'wrap' }}>
          {photos.map((url, i) => (
            <button key={url + i} type="button" onClick={() => setSelected(i)} aria-label={`${i + 1}번째 사진 보기`}
              style={{ width: '44px', padding: 0, border: `2px solid ${i === selected ? '#0a0a0a' : 'transparent'}`, background: 'none', cursor: 'pointer' }}>
              <div className="photo-frame"><img src={url} alt="" /></div>
            </button>
          ))}
        </div>
      )}

      {/* 정보 */}
      <div style={{ textAlign: 'center', marginTop: '20px' }}>
        <h2 style={{ fontSize: '22px', fontWeight: '800', letterSpacing: '-0.5px' }}>
          {profile?.name}
          {profile?.verified && <VerifiedBadge />}
        </h2>
        {meta && <p style={{ fontSize: '14px', color: '#5a5a5a', marginTop: '4px' }}>{meta}</p>}
        {profile?.headline && <p style={{ fontSize: '14px', marginTop: '10px' }}>{profile.headline}</p>}
        {profile?.regions?.length > 0 && (
          <div style={{ display: 'flex', gap: '6px', justifyContent: 'center', flexWrap: 'wrap', marginTop: '12px' }}>
            {profile.regions.map(r => (
              <span key={r} style={{ fontSize: '12px', padding: '4px 10px', background: '#f0f0f0', color: '#5a5a5a' }}>{r}</span>
            ))}
          </div>
        )}
      </div>

      {loggedInView && (
        <div style={{ borderTop: '1px solid #e8e8e8', marginTop: '24px', paddingTop: '20px' }}>
          <p style={{ fontSize: '11px', fontWeight: '700', letterSpacing: '1.5px', color: '#a0a0a0', marginBottom: '8px' }}>자기소개</p>
          <p style={{ fontSize: '14px', lineHeight: 1.7, whiteSpace: 'pre-wrap', color: profile?.introduce ? '#0a0a0a' : '#a0a0a0' }}>
            {profile?.introduce || '아직 자기소개가 없어요'}
          </p>
          {profile?.tags?.length > 0 && (
            <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginTop: '16px' }}>
              {profile.tags.map(t => <span key={t} style={{ fontSize: '12px', padding: '4px 10px', border: '1px solid #e0e0e0' }}>{t}</span>)}
            </div>
          )}
        </div>
      )}
    </div>
  )
}
