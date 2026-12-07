package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import web.mvc.domain.IdentityVerification;
import web.mvc.domain.Member;
import web.mvc.domain.MemberPhoto;
import web.mvc.domain.VerificationPose;
import web.mvc.domain.VerificationRejectReason;
import web.mvc.dto.verification.AdminVerificationResDto;
import web.mvc.dto.verification.MyVerificationResDto;
import web.mvc.exception.VerificationException;
import web.mvc.repository.IdentityVerificationRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.service.IdentityVerificationService;
import web.mvc.service.S3FileService;
import web.mvc.util.AgeUtil;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 본인확인 배지 (5단계)
 * - 셀카는 verify/{회원번호}/에 비공개로 저장, 관리자에게만 10분 서명 URL
 * - 승인·거절·만료·취소되면 셀카는 커밋 후 S3에서 삭제하고 결과만 남김
 * - AI 얼굴 비교는 하지 않음 (관리자가 눈으로 비교)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class IdentityVerificationServiceImpl implements IdentityVerificationService {

    static final Duration POSE_VALID = Duration.ofMinutes(30);
    static final Duration REVIEW_LIMIT = Duration.ofDays(7);
    static final int DAILY_LIMIT = 3;
    private static final Duration SELFIE_URL_EXPIRATION = Duration.ofMinutes(10);
    private static final List<String> ACTIVE = List.of(IdentityVerification.STATUS_REQUESTED, IdentityVerification.STATUS_SUBMITTED);

    private final IdentityVerificationRepository verificationRepository;
    private final MemberRepository memberRepository;
    private final S3FileService s3FileService;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    @Override
    public MyVerificationResDto getMyVerification(Long memberNo) {
        Member member = findMember(memberNo);
        IdentityVerification latest = latest(memberNo);
        expireIfPoseTimedOut(latest);
        return toMyResDto(member, latest);
    }

    @Override
    public MyVerificationResDto request(Long memberNo) {
        Member member = findMember(memberNo);
        if (member.getVerifiedDate() != null) {
            throw new VerificationException("이미 본인확인 배지가 있어요.");
        }
        if (member.getPhotos().isEmpty()) {
            throw new VerificationException("대표 사진을 먼저 올려 주세요.");
        }

        IdentityVerification latest = latest(memberNo);
        expireIfPoseTimedOut(latest);
        if (latest != null && IdentityVerification.STATUS_SUBMITTED.equals(latest.getStatus())) {
            throw new VerificationException("검수 중인 신청이 있어요.");
        }
        // 아직 유효한 포즈가 있으면 그대로 (횟수 차감 없음)
        if (latest != null && IdentityVerification.STATUS_REQUESTED.equals(latest.getStatus())) {
            return toMyResDto(member, latest);
        }
        if (todayCount(memberNo) >= DAILY_LIMIT) {
            throw new VerificationException("본인확인 신청은 하루 " + DAILY_LIMIT + "번까지 할 수 있어요. 내일 다시 신청해 주세요.");
        }

        VerificationPose[] poses = VerificationPose.values();
        IdentityVerification verification = new IdentityVerification();
        verification.setMember(member);
        verification.setPoseCode(poses[random.nextInt(poses.length)].name());
        verification.setStatus(IdentityVerification.STATUS_REQUESTED);
        verification.setRequestDate(now());
        return toMyResDto(member, verificationRepository.save(verification));
    }

    // 포즈 시간 초과로 거부할 때도 EXPIRED 상태는 저장되게 (롤백하지 않음)
    @Override
    @Transactional(noRollbackFor = VerificationException.class)
    public MyVerificationResDto submitSelfie(Long memberNo, MultipartFile file) {
        Member member = findMember(memberNo);
        IdentityVerification latest = latest(memberNo);
        if (expireIfPoseTimedOut(latest)) {
            throw new VerificationException("포즈 유효 시간(30분)이 지났어요. 다시 신청해 주세요.");
        }
        if (latest == null || !IdentityVerification.STATUS_REQUESTED.equals(latest.getStatus())) {
            throw new VerificationException("먼저 본인확인을 신청해 주세요.");
        }
        if (member.getPhotos().isEmpty()) {
            throw new VerificationException("대표 사진을 먼저 올려 주세요.");
        }

        latest.setSelfieKey(s3FileService.upload(file, "verify/" + memberNo));
        latest.setMainPhotoKey(mainPhotoKey(member));
        latest.setStatus(IdentityVerification.STATUS_SUBMITTED);
        latest.setSubmitDate(now());
        return toMyResDto(member, latest);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminVerificationResDto> getPending() {
        return verificationRepository.findByStatusOrderBySubmitDateAsc(IdentityVerification.STATUS_SUBMITTED).stream()
                .map(v -> {
                    Member m = v.getMember();
                    return new AdminVerificationResDto(v.getVerificationId(), m.getMemberNo(), m.getName(), m.getGender(),
                            AgeUtil.age(m.getBirthDate()), VerificationPose.valueOf(v.getPoseCode()).getLabel(),
                            s3FileService.getUrl(v.getSelfieKey(), SELFIE_URL_EXPIRATION),
                            s3FileService.getUrl(v.getMainPhotoKey()),
                            m.getPhotos().stream().map(p -> s3FileService.getUrl(p.getImageKey())).toList(),
                            v.getSubmitDate());
                })
                .toList();
    }

    @Override
    public void approve(Long adminNo, Long verificationId) {
        IdentityVerification verification = findSubmitted(verificationId);
        Member member = verification.getMember();
        if (!Objects.equals(mainPhotoKey(member), verification.getMainPhotoKey())) {
            throw new VerificationException("셀카를 올린 뒤 대표 사진이 바뀌었어요.");
        }
        member.setVerifiedDate(now());
        member.setVerifiedPhotoKeys(String.join(",", member.getPhotos().stream().map(MemberPhoto::getImageKey).toList()));
        finish(verification, IdentityVerification.STATUS_APPROVED, null, adminNo);
    }

    @Override
    public void reject(Long adminNo, Long verificationId, String reason) {
        VerificationRejectReason rejectReason;
        try {
            rejectReason = VerificationRejectReason.valueOf(reason == null ? "" : reason);
        } catch (IllegalArgumentException e) {
            throw new VerificationException("거절 사유를 골라 주세요.");
        }
        finish(findSubmitted(verificationId), IdentityVerification.STATUS_REJECTED, rejectReason.name(), adminNo);
    }

    @Override
    public void onMainPhotoChanged(Member member, String newMainKey) {
        for (IdentityVerification v : verificationRepository.findByMember_MemberNoAndStatusIn(member.getMemberNo(),
                List.of(IdentityVerification.STATUS_SUBMITTED))) {
            finish(v, IdentityVerification.STATUS_CANCELED, null, null);
        }
        if (member.getVerifiedDate() != null && (newMainKey == null || !member.getVerifiedPhotoKeyList().contains(newMainKey))) {
            member.setVerifiedDate(null);
            member.setVerifiedPhotoKeys(null);
        }
    }

    @Override
    public void onWithdraw(Member member) {
        for (IdentityVerification v : verificationRepository.findByMember_MemberNoAndStatusIn(member.getMemberNo(), ACTIVE)) {
            finish(v, IdentityVerification.STATUS_CANCELED, null, null);
        }
        member.setVerifiedDate(null);
        member.setVerifiedPhotoKeys(null);
    }

    @Override
    public int expireStale() {
        LocalDateTime now = now();
        List<IdentityVerification> stale = new java.util.ArrayList<>();
        stale.addAll(verificationRepository.findByStatusAndRequestDateBefore(IdentityVerification.STATUS_REQUESTED, now.minus(POSE_VALID)));
        stale.addAll(verificationRepository.findByStatusAndSubmitDateBefore(IdentityVerification.STATUS_SUBMITTED, now.minus(REVIEW_LIMIT)));
        stale.forEach(v -> finish(v, IdentityVerification.STATUS_EXPIRED, null, null));
        return stale.size();
    }

    // ---------- 내부 ----------

    // 처리 끝: 상태 기록, 셀카는 커밋 후 삭제
    private void finish(IdentityVerification v, String status, String rejectReason, Long reviewerNo) {
        v.setStatus(status);
        v.setRejectReason(rejectReason);
        v.setReviewDate(now());
        v.setReviewerNo(reviewerNo);
        if (v.getSelfieKey() != null) {
            s3FileService.deleteAfterCommit(v.getSelfieKey());
            v.setSelfieKey(null);
        }
    }

    // 포즈 30분이 지난 REQUESTED면 EXPIRED로 바꾸고 true
    private boolean expireIfPoseTimedOut(IdentityVerification v) {
        if (v != null && IdentityVerification.STATUS_REQUESTED.equals(v.getStatus())
                && !now().isBefore(v.getRequestDate().plus(POSE_VALID))) {
            finish(v, IdentityVerification.STATUS_EXPIRED, null, null);
            return true;
        }
        return false;
    }

    private MyVerificationResDto toMyResDto(Member member, IdentityVerification latest) {
        long remaining = Math.max(0, DAILY_LIMIT - todayCount(member.getMemberNo()));
        LocalDateTime poseExpire = latest == null ? null : latest.getRequestDate().plus(POSE_VALID);
        return new MyVerificationResDto(member.getVerifiedDate(), latest, poseExpire, remaining);
    }

    private IdentityVerification findSubmitted(Long verificationId) {
        IdentityVerification v = verificationRepository.findById(verificationId)
                .orElseThrow(() -> new VerificationException("신청을 찾을 수 없어요.", HttpStatus.NOT_FOUND));
        if (!IdentityVerification.STATUS_SUBMITTED.equals(v.getStatus())) {
            throw new VerificationException("검수 대기 중인 신청이 아니에요.");
        }
        return v;
    }

    private IdentityVerification latest(Long memberNo) {
        return verificationRepository.findFirstByMember_MemberNoOrderByVerificationIdDesc(memberNo).orElse(null);
    }

    private long todayCount(Long memberNo) {
        return verificationRepository.countByMember_MemberNoAndRequestDateGreaterThanEqual(memberNo, LocalDate.now(clock).atStartOfDay());
    }

    private Member findMember(Long memberNo) {
        return memberRepository.findById(memberNo).orElseThrow(() -> new VerificationException("회원을 찾을 수 없습니다."));
    }

    private static String mainPhotoKey(Member member) {
        return member.getPhotos().isEmpty() ? null : member.getPhotos().get(0).getImageKey();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
