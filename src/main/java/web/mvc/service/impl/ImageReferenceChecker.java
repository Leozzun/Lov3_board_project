package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import web.mvc.repository.MemberPhotoRepository;
import web.mvc.repository.PlaceRepository;

/**
 * 사진 키를 지워도 되는지 판단 (회원 사진·장소 사진 공통)
 * - profile/·place/ 키는 업로드마다 새 UUID라 한 곳에서만 쓰므로 항상 삭제 가능
 * - legacy/ 키는 예전 파일명을 그대로 써서 여러 회원·장소가 같은 파일을 가리킬 수 있음 → 아무도 안 쓸 때만 삭제
 */
@Component
@RequiredArgsConstructor
public class ImageReferenceChecker {

    private final MemberPhotoRepository memberPhotoRepository;
    private final PlaceRepository placeRepository;

    // 이 회원의 사진에서 빠진 키를 지워도 되는지
    public boolean canDeleteMemberPhoto(String key, Long memberNo) {
        if (!key.startsWith("legacy/")) {
            return true;
        }
        return !memberPhotoRepository.existsByImageKeyAndMember_MemberNoNot(key, memberNo)
                && !placeRepository.existsByPlaceImg(key);
    }

    // 이 장소에서 빠진 키를 지워도 되는지 (장소 쪽 갱신이 먼저 반영된 뒤 호출)
    public boolean canDeletePlaceImage(String key) {
        if (!key.startsWith("legacy/")) {
            return true;
        }
        return !memberPhotoRepository.existsByImageKey(key) && !placeRepository.existsByPlaceImg(key);
    }
}
