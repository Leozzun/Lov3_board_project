package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import web.mvc.domain.Place;

import java.util.List;

public interface PlaceRepository extends JpaRepository<Place, Long> {

    // 장소명으로 검색
    List<Place> findByPlaceNameContaining(String keyword);

    // 같은 사진 키를 장소가 쓰는지 (탈퇴 시 legacy/ 사진 삭제 판단)
    boolean existsByPlaceImg(String placeImg);
}
