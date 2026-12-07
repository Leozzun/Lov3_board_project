package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import web.mvc.domain.PhotoChangeReview;

import java.util.List;
import java.util.Optional;

public interface PhotoChangeReviewRepository extends JpaRepository<PhotoChangeReview, Long> {

    List<PhotoChangeReview> findByMember_MemberNoAndStatus(Long memberNo, String status);

    // 관리자 대기열 (먼저 올라온 순)
    List<PhotoChangeReview> findByStatusOrderByRequestDateAsc(String status);

    // 회원의 가장 최근 확인 (본인확인 카드 표시용)
    Optional<PhotoChangeReview> findFirstByMember_MemberNoOrderByReviewIdDesc(Long memberNo);
}
