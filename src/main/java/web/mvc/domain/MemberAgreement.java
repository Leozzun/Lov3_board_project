package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 약관 동의 기록 (가입 시 약관 종류마다 1행, 약관이 바뀌면 새 버전으로 다시 동의받아 행 추가)
@Entity
@Table(name = "member_agreement")
@Getter @Setter @NoArgsConstructor
public class MemberAgreement {

    // agreement_type 값
    public static final String TERMS_OF_SERVICE = "TERMS_OF_SERVICE";        // 서비스 이용약관
    public static final String PRIVACY_COLLECTION = "PRIVACY_COLLECTION";    // 개인정보 수집·이용
    public static final String OVERSEAS_TRANSFER = "OVERSEAS_TRANSFER";      // 개인정보 국외 이전
    public static final String AGE_14 = "AGE_14";                            // "만 14세 이상입니다" 본인 확인 (2026-12-09)
    public static final String TIMETABLE_PHOTO_AI = "TIMETABLE_PHOTO_AI";    // 시간표 사진 AI 인식 동의 (U4-5, 처음 한 번)
    public static final String TIMETABLE_SHARE = "TIMETABLE_SHARE";          // 시간표 공유 동의 (U4-6, 공유를 켤 때)

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "agreement_id")
    private Long agreementId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_no", nullable = false)
    private Member member;

    @Column(name = "agreement_type", nullable = false, length = 30)
    private String agreementType;

    @Column(name = "agreement_version", nullable = false, length = 20)
    private String agreementVersion;       // application.properties의 agreement.version.*

    @Column(name = "agree_date", nullable = false)
    private LocalDateTime agreeDate;
}
