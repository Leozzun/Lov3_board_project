package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import web.mvc.domain.IdentityVerification;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface IdentityVerificationRepository extends JpaRepository<IdentityVerification, Long> {

    // 회원의 가장 최근 신청
    Optional<IdentityVerification> findFirstByMember_MemberNoOrderByVerificationIdDesc(Long memberNo);

    // 하루 신청 횟수
    long countByMember_MemberNoAndRequestDateGreaterThanEqual(Long memberNo, LocalDateTime since);

    // 관리자 검수 대기 (먼저 올린 순)
    List<IdentityVerification> findByStatusOrderBySubmitDateAsc(String status);

    // 회원의 진행 중 신청 (REQUESTED, SUBMITTED)
    List<IdentityVerification> findByMember_MemberNoAndStatusIn(Long memberNo, Collection<String> statuses);

    // 만료 대상
    List<IdentityVerification> findByStatusAndSubmitDateBefore(String status, LocalDateTime before);

    List<IdentityVerification> findByStatusAndRequestDateBefore(String status, LocalDateTime before);
}
