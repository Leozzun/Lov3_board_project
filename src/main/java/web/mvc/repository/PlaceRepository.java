package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.Place;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PlaceRepository extends JpaRepository<Place, Long> {

    // 장소명으로 검색
    List<Place> findByPlaceNameContaining(String keyword);

    // 장소 탭 목록: 이름(선택)·지역(여러 개, 선택)·카테고리(선택), 최근 등록순 (reg_date 없는 예전 장소는 뒤, 같으면 id 큰 순)
    // regionIds가 비면 JPQL IN ()이 안 되므로 anyRegion 플래그로 지역 조건을 끔
    @Query("""
            SELECT p FROM Place p LEFT JOIN FETCH p.region
            WHERE (:keyword IS NULL OR p.placeName LIKE CONCAT('%', :keyword, '%'))
              AND (:anyRegion = true OR p.region.regionId IN :regionIds)
              AND (:category IS NULL OR p.placeCategory = :category)
            ORDER BY CASE WHEN p.regDate IS NULL THEN 1 ELSE 0 END, p.regDate DESC, p.placeId DESC""")
    List<Place> findForList(@Param("keyword") String keyword, @Param("anyRegion") boolean anyRegion,
                            @Param("regionIds") Collection<Long> regionIds, @Param("category") String category);

    // 같은 사진 키를 장소가 쓰는지 (탈퇴 시 legacy/ 사진 삭제 판단)
    boolean existsByPlaceImg(String placeImg);

    // Google place_id로 이미 등록된 장소 (확정 시 재사용, 후보에 "이미 등록됨" 표시)
    Optional<Place> findByGooglePlaceId(String googlePlaceId);

    List<Place> findByGooglePlaceIdIn(Collection<String> googlePlaceIds);
}
