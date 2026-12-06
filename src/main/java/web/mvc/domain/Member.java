package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "member")
@Getter @Setter @NoArgsConstructor
public class Member {

    // status 값
    public static final String STATUS_ACTIVE = "ACTIVE";          // 정상
    public static final String STATUS_SUSPENDED = "SUSPENDED";    // 이용 정지 (로그인·API 사용 불가)
    public static final String STATUS_WITHDRAWN = "WITHDRAWN";    // 탈퇴

    // status_reason 값 (정지 이유)
    public static final String REASON_UNDER_AGE = "UNDER_AGE";    // 만 19세 미만
    public static final String REASON_ADMIN = "ADMIN";            // 관리자 처리 (이유를 따로 적지 않은 경우)

    // 탈퇴 회원의 아이디·닉네임 접두어 (withdrawn_<회원번호>). 가입·닉네임 변경 때 이 접두어는 사용 불가
    public static final String WITHDRAWN_PREFIX = "withdrawn_";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_no")
    private Long memberNo;

    @Column(name = "id", unique = true, nullable = false, length = 30)
    private String id;

    @Column(name = "pwd", nullable = false)
    private String pwd;

    @Column(name = "name", nullable = false, length = 20)
    private String name;

    @Column(name = "email", unique = true, length = 50)
    private String email;

    @Column(name = "role", nullable = false)
    private String role;                    // ROLE_USER / ROLE_ADMIN

    // ── 프로필 (기본 공개) ──────────────────────────
    @Column(name = "profile_img")
    private String profileImg;              // 프로필 사진 URL

    // ── 프로필 (매칭 후 공개) ───────────────────────
    @Column(name = "gender", length = 10)
    private String gender;                  // MALE / FEMALE / OTHER

    @Column(name = "age")
    private Integer age;                    // 예전 직접 입력 값. 더 이상 쓰지 않음 (나이는 birthDate로 계산)

    @Column(name = "birth_date")
    private LocalDate birthDate;            // 가입 후 사용자가 수정할 수 없음 (관리자만)

    @Column(name = "introduce", length = 300)
    private String introduce;              // 자기소개

    @Column(name = "status", nullable = false, length = 20)
    private String status = STATUS_ACTIVE;

    @Column(name = "status_reason", length = 50)
    private String statusReason;

    @Column(name = "withdraw_date")
    private LocalDateTime withdrawDate;     // 탈퇴 시각 (탈퇴하면 개인정보는 지우고 이 행은 익명으로 남김)

    @CreationTimestamp
    @Column(name = "reg_date", updatable = false)
    private LocalDateTime regDate;

    // 활동 지역 (읽기용. 저장·삭제는 MemberRegionRepository로)
    @OneToMany(mappedBy = "member")
    private List<MemberRegion> memberRegions = new ArrayList<>();

    // 생년월일을 먼저 입력해야 하는 회원인지 (기존 회원. 관리자 계정은 제외)
    public boolean isBirthDateRequired() {
        return birthDate == null && !"ROLE_ADMIN".equals(role);
    }
}
