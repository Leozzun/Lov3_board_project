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

    // 이메일 중복 확인 (가입 완료 단계에서만 사용)
    boolean existsByEmail(String email);

    // 같은 사진 키를 다른 회원이 쓰는지 (탈퇴 시 legacy/ 사진 삭제 판단)
    boolean existsByProfileImgAndMemberNoNot(String profileImg, Long memberNo);

}
