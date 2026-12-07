package web.mvc.service;

import org.springframework.web.multipart.MultipartFile;
import web.mvc.domain.Member;
import web.mvc.dto.verification.AdminPhotoReviewResDto;
import web.mvc.dto.verification.AdminVerificationResDto;
import web.mvc.dto.verification.MyVerificationResDto;

import java.util.List;

public interface IdentityVerificationService {

    // ---------- 사용자 ----------

    MyVerificationResDto getMyVerification(Long memberNo);

    // 신청: 무작위 포즈 제시 (30분 유효, 하루 3번)
    MyVerificationResDto request(Long memberNo);

    // 포즈 셀카 올리기 → 검수 대기
    MyVerificationResDto submitSelfie(Long memberNo, MultipartFile file);

    // ---------- 관리자 ----------

    List<AdminVerificationResDto> getPending();

    void approve(Long adminNo, Long verificationId);

    void reject(Long adminNo, Long verificationId, String reason);

    // 대표 사진 변경 확인: 같은 사람 → 새 사진을 승인 사진에 추가, 다른 사람 → 배지 해제 + 사유
    List<AdminPhotoReviewResDto> getPendingPhotoReviews();

    void approvePhotoChange(Long adminNo, Long reviewId);

    void rejectPhotoChange(Long adminNo, Long reviewId, String reason);

    // ---------- 다른 기능에서 호출 (호출한 쪽 트랜잭션 안에서) ----------

    // 대표 사진이 바뀜: 검수 중 신청 취소, 배지가 있고 승인 때 없던 사진이 대표가 되면 관리자 확인 대기열 (배지 유지)
    void onMainPhotoChanged(Member member, String newMainKey);

    // 탈퇴: 진행 중 신청 취소(셀카 삭제), 배지 해제
    void onWithdraw(Member member);

    // 만료: 포즈 30분 지난 신청, 7일 동안 검수 안 된 셀카 (스케줄러가 하루 1번). 처리한 건수 반환
    int expireStale();
}
