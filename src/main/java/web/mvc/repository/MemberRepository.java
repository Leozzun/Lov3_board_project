package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.Member;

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


    // 홈(U6): 역할만 (엔티티를 꺼내지 않음)
    @Query("SELECT m.role FROM Member m WHERE m.memberNo = :memberNo")
    Optional<String> findRoleByMemberNo(@Param("memberNo") Long memberNo);
}
