package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import web.mvc.domain.Place;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PlaceRepository extends JpaRepository<Place, Long> {

    // 장소명으로 검색
    List<Place> findByPlaceNameContaining(String keyword);

    // 같은 사진 키를 장소가 쓰는지 (탈퇴 시 legacy/ 사진 삭제 판단)
    boolean existsByPlaceImg(String placeImg);

    // Google place_id로 이미 등록된 장소 (확정 시 재사용, 후보에 "이미 등록됨" 표시)
    Optional<Place> findByGooglePlaceId(String googlePlaceId);

    List<Place> findByGooglePlaceIdIn(Collection<String> googlePlaceIds);
}
