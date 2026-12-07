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

    // ── 프로필 (매칭 후 공개) ───────────────────────
    @Column(name = "gender", length = 10)
    private String gender;                  // MALE / FEMALE / OTHER

    @Column(name = "age")
    private Integer age;                    // 예전 직접 입력 값. 더 이상 쓰지 않음 (나이는 birthDate로 계산)

    @Column(name = "birth_date")
    private LocalDate birthDate;            // 가입 후 사용자가 수정할 수 없음 (관리자만)

    @Column(name = "introduce", length = 500)
    private String introduce;              // 자기소개 (로그인 사용자에게 공개)

    @Column(name = "headline", length = 40)
    private String headline;               // 한 줄 메시지 (공개)

    @Column(name = "wanted_date", length = 200)
    private String wantedDate;             // 원하는 데이트 (본인만. 오늘의 코스·그룹 조합 AI에 사용)

    @Column(name = "verified_date")
    private LocalDateTime verifiedDate;     // 본인확인 배지 승인 시각 (null = 배지 없음)

    @Column(name = "verified_photo_keys", length = 2000)
    private String verifiedPhotoKeys;       // 승인 시점의 사진 키(쉼표 구분). 이 중 하나가 대표면 배지 유지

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

    // 사진 최대 6장, 첫 번째가 대표 사진 (읽기용. 저장·삭제는 MemberPhotoRepository로)
    @OneToMany(mappedBy = "member")
    @OrderBy("sortOrder ASC")
    private List<MemberPhoto> photos = new ArrayList<>();

    // 취향 태그 최대 5개 (읽기용. 저장·삭제는 MemberTasteTagRepository로)
    @OneToMany(mappedBy = "member")
    private List<MemberTasteTag> memberTasteTags = new ArrayList<>();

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

    // 온보딩 필수 단계 값
    public static final String STEP_BIRTH_DATE = "BIRTH_DATE";
    public static final String STEP_GENDER = "GENDER";
    public static final String STEP_REGION = "REGION";

    // 생년월일을 먼저 입력해야 하는 회원인지 (기존 회원. 관리자 계정은 제외). 서버는 이 경우 쓰기 요청을 막음
    public boolean isBirthDateRequired() {
        return birthDate == null && !"ROLE_ADMIN".equals(role);
    }

    // 아직 안 한 온보딩 필수 단계 (순서대로). 관리자 계정은 없음
    // 성별·지역은 화면에서만 막고, 서버는 코스 신청 같은 기능에서 각자 확인
    public List<String> getOnboardingSteps() {
        List<String> steps = new ArrayList<>();
        if ("ROLE_ADMIN".equals(role)) {
            return steps;
        }
        if (birthDate == null) steps.add(STEP_BIRTH_DATE);
        if (gender == null) steps.add(STEP_GENDER);       // 기존 OTHER 회원은 성별이 있는 것으로 봄 (관리자만 수정)
        if (memberRegions.isEmpty()) steps.add(STEP_REGION);
        return steps;
    }
}
