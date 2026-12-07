package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 본인확인 회원의 새 대표 사진 확인 (승인 때 사진과 같은 사람인지 관리자가 비교). 확인 중에도 배지는 유지
@Entity
@Table(name = "photo_change_review")
@Getter @Setter @NoArgsConstructor
public class PhotoChangeReview {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";   // 같은 사람 → 새 사진을 승인 사진 목록에 추가
    public static final String STATUS_REJECTED = "REJECTED";   // 다른 사람 → 배지 해제
    public static final String STATUS_CANCELED = "CANCELED";   // 확인 전에 대표 사진이 다시 바뀜, 탈퇴

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "review_id")
    private Long reviewId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_no", nullable = false)
    private Member member;

    @Column(name = "new_photo_key", nullable = false)
    private String newPhotoKey;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "reject_reason", length = 30)
    private String rejectReason;

    @Column(name = "request_date", nullable = false)
    private LocalDateTime requestDate;

    @Column(name = "review_date")
    private LocalDateTime reviewDate;

    @Column(name = "reviewer_no")
    private Long reviewerNo;
}
