package web.mvc.dto.verification;

import lombok.Getter;
import web.mvc.domain.IdentityVerification;
import web.mvc.domain.VerificationPose;
import web.mvc.domain.VerificationRejectReason;

import java.time.LocalDateTime;

// 내 본인확인 상태 (셀카 키·URL은 넣지 않음)
@Getter
public class MyVerificationResDto {

    private final boolean verified;              // 배지 있음
    private final LocalDateTime verifiedDate;
    private final String status;                 // 최근 신청 상태 (없으면 null)
    private final String pose;                   // REQUESTED일 때 포즈 안내
    private final LocalDateTime poseExpireDate;  // REQUESTED일 때 셀카 마감 시각
    private final String rejectReason;           // REJECTED일 때 사유 문구
    private final long remainingToday;           // 오늘 남은 신청 횟수

    public MyVerificationResDto(LocalDateTime verifiedDate, IdentityVerification latest, LocalDateTime poseExpireDate, long remainingToday) {
        this.verified = verifiedDate != null;
        this.verifiedDate = verifiedDate;
        this.status = latest == null ? null : latest.getStatus();
        boolean requested = latest != null && IdentityVerification.STATUS_REQUESTED.equals(latest.getStatus());
        this.pose = requested ? VerificationPose.valueOf(latest.getPoseCode()).getLabel() : null;
        this.poseExpireDate = requested ? poseExpireDate : null;
        this.rejectReason = latest != null && latest.getRejectReason() != null
                ? VerificationRejectReason.valueOf(latest.getRejectReason()).getLabel() : null;
        this.remainingToday = remainingToday;
    }
}
