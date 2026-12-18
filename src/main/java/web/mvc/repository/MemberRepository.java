package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;
import web.mvc.domain.Member;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 회원 레포지토리
 * JpaRepository를 상속받으면 기본 CRUD 메서드가 자동 생성됨
 * (save, findById, findAll, deleteById 등)
 */
public interface MemberRepository extends JpaRepository<Member, Long> {

    // ID로 회원 조회 (로그인)
    Optional<Member> findById(String id);

    // ID 존재 여부 확인 (중복체크)
    boolean existsById(String id);

    // 닉네임 중복 확인 (가입)
    boolean existsByName(String name);

    // 닉네임 중복 확인 (내 정보 수정: 나 자신은 제외)
    boolean existsByNameAndMemberNoNot(String name, Long memberNo);

    // 같은 학교 메일을 다른 계정이 인증했는지 (학교 메일 HMAC 해시)
    boolean existsBySchoolEmailHashAndMemberNoNot(String schoolEmailHash, Long memberNo);

    // 가입 코드 받기 전: 이 학교 메일로 인증한 계정이 있는지
    boolean existsBySchoolEmailHash(String schoolEmailHash);

    // 학교별 인증 회원 수 (관리자 학교 관리)
    long countBySchool_SchoolId(Long schoolId);

    // 이메일 중복 확인 (가입 완료 단계에서만 사용)
    boolean existsByEmail(String email);


    // 회원 행 잠금 (과목 목록, SPEC 7-6): 같은 회원의 시간표·학과·학교 변경을 차례로 처리. 없는 회원이면 null
    // 네이티브 쿼리라 실행 전에 밀린 변경(바꾼 학과 등)이 먼저 저장되고, 함께 조회되는 school 행은 잠그지 않음
    @Query(value = "SELECT member_no FROM member WHERE member_no = :memberNo FOR UPDATE", nativeQuery = true)
    Long lockByMemberNo(@Param("memberNo") Long memberNo);

    // 홈(U6): 역할만 (엔티티를 꺼내지 않음)
    // 관리자 합치기 화면: 그 학교 회원이 직접 입력한 학과 이름 (목록에서 고르지 않음, 탈퇴 제외)
    @Query("SELECT m.department FROM Member m WHERE m.school.schoolId = :schoolId AND m.department IS NOT NULL AND m.departmentId IS NULL AND m.status <> 'WITHDRAWN'")
    List<String> findFreeTextDepartments(@Param("schoolId") Long schoolId);

    @Query("SELECT m.role FROM Member m WHERE m.memberNo = :memberNo")
    Optional<String> findRoleByMemberNo(@Param("memberNo") Long memberNo);

    // 보관 기간 (U8): cutoff보다 이전에 탈퇴한 회원의 정지 이유 비우기 (회원 번호·탈퇴 시각은 남김)
    @Modifying
    @Query("UPDATE Member m SET m.statusReason = NULL WHERE m.status = 'WITHDRAWN' AND m.withdrawDate < :cutoff AND m.statusReason IS NOT NULL")
    int clearStatusReasonOfWithdrawnBefore(@Param("cutoff") LocalDateTime cutoff);
}
