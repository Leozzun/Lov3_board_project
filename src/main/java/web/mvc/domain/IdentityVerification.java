package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 본인확인 신청 (포즈 셀카 → 관리자 검수). 셀카 원본은 처리가 끝나면 지우고 결과만 남김
@Entity
@Table(name = "identity_verification")
@Getter @Setter @NoArgsConstructor
public class IdentityVerification {

    public static final String STATUS_REQUESTED = "REQUESTED";   // 포즈 받음 (30분 안에 셀카)
    public static final String STATUS_SUBMITTED = "SUBMITTED";   // 셀카 올림, 검수 대기 (최대 7일)
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_EXPIRED = "EXPIRED";       // 포즈 30분·검수 7일 초과
    public static final String STATUS_CANCELED = "CANCELED";     // 검수 중 대표 사진 변경, 탈퇴

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "verification_id")
    private Long verificationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_no", nullable = false)
    private Member member;

    @Column(name = "pose_code", nullable = false, length = 30)
    private String poseCode;

    @Column(name = "selfie_key")
    private String selfieKey;              // verify/{회원번호}/{UUID}.jpg, 처리 후 null

    @Column(name = "main_photo_key")
    private String mainPhotoKey;           // 셀카를 올릴 때의 대표 사진 (관리자가 비교한 사진)

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "reject_reason", length = 30)
    private String rejectReason;

    @Column(name = "request_date", nullable = false)
    private LocalDateTime requestDate;

    @Column(name = "submit_date")
    private LocalDateTime submitDate;

    @Column(name = "review_date")
    private LocalDateTime reviewDate;

    @Column(name = "reviewer_no")
    private Long reviewerNo;               // 처리한 관리자
}
