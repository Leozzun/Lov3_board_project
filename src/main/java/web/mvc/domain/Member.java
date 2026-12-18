package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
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
    public static final String REASON_UNDER_AGE = "UNDER_AGE";    // 만 14세 미만 (UNIV3. LOV3 때는 19세)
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

    @Column(name = "name", length = 20)
    private String name;                    // 닉네임. 가입 직후에는 없음(온보딩 첫 단계에서 정함, V34)

    @Column(name = "email", unique = true, length = 50)
    private String email;

    @Column(name = "role", nullable = false)
    private String role;                    // ROLE_USER / ROLE_ADMIN

    // ── 프로필 (매칭 후 공개) ───────────────────────
    @Column(name = "gender", length = 10)
    private String gender;                  // MALE / FEMALE / OTHER

    @Column(name = "birth_date")
    private LocalDate birthDate;            // 가입·온보딩에서는 받지 않음. 과팅·학팅 첫 참여 때 받아 만 19세 확인(U5). 사용자는 수정 불가(관리자만)

    @Column(name = "introduce", length = 500)
    private String introduce;              // 자기소개 (로그인 사용자에게 공개)

    @Column(name = "headline", length = 40)
    private String headline;               // 한 줄 메시지 (공개)

    @Column(name = "verified_date")
    private LocalDateTime verifiedDate;     // 본인확인 배지 승인 시각 (null = 배지 없음)

    @Column(name = "verified_photo_keys", length = 2000)
    private String verifiedPhotoKeys;       // 승인 시점의 사진 키(쉼표 구분). 이 중 하나가 대표면 배지 유지

    // ── 학교 인증 (UNIV3 U2) ──
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "school_id")
    private School school;                  // 인증한 학교 (null = 학교 인증 전). 로그인 응답에도 쓰여서 함께 조회

    @Column(name = "school_verified_date")
    private LocalDateTime schoolVerifiedDate;   // 이 학교로 처음 인증한(학교를 바꾼) 시각. 학교 변경은 이 시각부터 30일 뒤

    @Column(name = "school_email_hash", unique = true, length = 64)
    private String schoolEmailHash;         // 학교 메일 HMAC-SHA256 (원문 저장 안 함). 같은 학교 메일로 여러 계정 인증 방지

    @Column(name = "department", length = 50)
    private String department;              // 학과 (선택. 비어 있으면 과팅 "같은 과 제외" 미적용). 목록에서 고르면 그 학과의 공식 이름

    @Column(name = "department_id")
    private Long departmentId;              // 학교 학과 목록에서 고른 학과 (U4-7, V47). 직접 입력이면 null, 학교를 바꾸면 null

    @Column(name = "status", nullable = false, length = 20)
    private String status = STATUS_ACTIVE;

    @Column(name = "status_reason", length = 50)
    private String statusReason;

    @Column(name = "withdraw_date")
    private LocalDateTime withdrawDate;     // 탈퇴 시각 (탈퇴하면 개인정보는 지우고 이 행은 익명으로 남김)

    @CreationTimestamp
    @Column(name = "reg_date", updatable = false)
    private LocalDateTime regDate;

    // 사진 최대 6장, 첫 번째가 대표 사진 (읽기용. 저장·삭제는 MemberPhotoRepository로)
    @OneToMany(mappedBy = "member")
    @OrderBy("sortOrder ASC")
    private List<MemberPhoto> photos = new ArrayList<>();

    // 취향 태그 최대 5개 (읽기용. 저장·삭제는 MemberTasteTagRepository로)
    @OneToMany(mappedBy = "member")
    private List<MemberTasteTag> memberTasteTags = new ArrayList<>();

    public boolean isSchoolVerified() {
        return school != null;
    }

    // 승인 시점의 사진 키 목록
    public List<String> getVerifiedPhotoKeyList() {
        return verifiedPhotoKeys == null || verifiedPhotoKeys.isBlank() ? List.of() : List.of(verifiedPhotoKeys.split(","));
    }

    // 보이는(숨기지 않은) 취향 태그, 태그 순서대로
    public List<TasteTag> getActiveTags() {
        return memberTasteTags.stream()
                .map(MemberTasteTag::getTag)
                .filter(TasteTag::isActive)
                .sorted(Comparator.comparingInt(TasteTag::getSortOrder))
                .toList();
    }

    // 온보딩 필수 단계 값 (닉네임 → 성별, 2026-12-09: 생년월일 단계 삭제)
    public static final String STEP_NAME = "NAME";
    public static final String STEP_GENDER = "GENDER";

    // 닉네임을 먼저 정해야 하는 회원인지 (가입 직후. 관리자 계정은 제외). 서버는 이 경우 쓰기 요청을 막음
    public boolean isNameRequired() {
        return name == null && !"ROLE_ADMIN".equals(role);
    }

    // 아직 안 한 온보딩 필수 단계 (순서대로). 관리자 계정은 없음
    // 성별은 화면에서만 막고, 서버는 과팅 참여 같은 기능에서 각자 확인
    public List<String> getOnboardingSteps() {
        List<String> steps = new ArrayList<>();
        if ("ROLE_ADMIN".equals(role)) {
            return steps;
        }
        if (name == null) steps.add(STEP_NAME);
        if (gender == null) steps.add(STEP_GENDER);       // 기존 OTHER 회원은 성별이 있는 것으로 봄 (관리자만 수정)
        return steps;
    }
}
