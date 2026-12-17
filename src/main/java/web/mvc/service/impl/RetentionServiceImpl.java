package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.repository.AnonymousRevealLogRepository;
import web.mvc.repository.BlockedEmailRepository;
import web.mvc.repository.EmailVerificationRepository;
import web.mvc.repository.MeetingApplicationRepository;
import web.mvc.repository.MeetingMatchAccessLogRepository;
import web.mvc.repository.MeetingMatchRepository;
import web.mvc.repository.MeetingNoShowReportRepository;
import web.mvc.repository.MeetingWarningRepository;
import web.mvc.repository.MemberAgreementRepository;
import web.mvc.repository.MemberBlockRepository;
import web.mvc.repository.MemberDailyUsageRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.ReportRepository;
import web.mvc.repository.SchoolDomainRequestRepository;
import web.mvc.repository.TimetableSemesterRepository;
import web.mvc.repository.TimetableShareHiddenRepository;
import web.mvc.repository.TimetableShareReportRepository;
import web.mvc.domain.TimetableSemester;
import web.mvc.service.RetentionService;
import web.mvc.util.SemesterCalendar;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

// 익명 번호(board_anonymous)는 지우지 않음: 지우면 그 글의 다음 번호(가장 큰 번호 + 1)가 재사용될 수 있음. 탈퇴 회원 행은 익명화돼 누군지 알 수 없음
// 기준 시각보다 "이전"인 행만 지움 (딱 기준 시각인 행은 다음 날 지움). 기간은 개인정보처리방침(/privacy)과 같아야 함
@Service
@RequiredArgsConstructor
public class RetentionServiceImpl implements RetentionService {

    static final int RECORD_KEEP_YEARS = 1;           // 미팅 기록·가입 차단·익명 확인 기록·처리한 신고·탈퇴 후 동의 기록·정지 이유
    static final int EMAIL_VERIFICATION_KEEP_HOURS = 24;
    static final int DAILY_USAGE_KEEP_DAYS = 30;
    static final int DOMAIN_REQUEST_KEEP_DAYS = 90;

    private final MeetingMatchAccessLogRepository accessLogRepository;
    private final MeetingWarningRepository warningRepository;
    private final MeetingNoShowReportRepository noShowReportRepository;
    private final MeetingApplicationRepository applicationRepository;
    private final MeetingMatchRepository matchRepository;
    private final MemberBlockRepository memberBlockRepository;
    private final EmailVerificationRepository emailVerificationRepository;
    private final BlockedEmailRepository blockedEmailRepository;
    private final AnonymousRevealLogRepository revealLogRepository;
    private final MemberAgreementRepository memberAgreementRepository;
    private final MemberRepository memberRepository;
    private final MemberDailyUsageRepository memberDailyUsageRepository;
    private final ReportRepository reportRepository;
    private final SchoolDomainRequestRepository schoolDomainRequestRepository;
    private final TimetableSemesterRepository timetableSemesterRepository;
    private final TimetableShareReportRepository timetableShareReportRepository;
    private final TimetableShareHiddenRepository timetableShareHiddenRepository;
    private final Clock clock;

    private LocalDateTime yearAgo() {
        return LocalDateTime.now(clock).minusYears(RECORD_KEEP_YEARS);
    }

    @Override
    @Transactional
    public int purgeOldMeetingRecords() {
        LocalDateTime cutoff = yearAgo();
        // 매칭을 가리키는 행부터 (경고·신청은 매칭 삭제 시 NULL이 되므로 먼저 지움, 노쇼·멤버는 CASCADE지만 건수를 세려고 먼저)
        return accessLogRepository.deleteOfOldMatches(cutoff)
                + warningRepository.deleteOld(cutoff)
                + noShowReportRepository.deleteOfOldMatches(cutoff)
                + applicationRepository.deleteOfOldMeetings(cutoff)
                + matchRepository.deleteMembersOfOldMatches(cutoff)
                + matchRepository.deleteOld(cutoff);
    }

    @Override
    @Transactional
    public int purgeWithdrawnBlocks() {
        return memberBlockRepository.deleteOfWithdrawn();
    }

    @Override
    @Transactional
    public int purgeOldEmailVerifications() {
        return emailVerificationRepository.deleteCreatedBefore(LocalDateTime.now(clock).minusHours(EMAIL_VERIFICATION_KEEP_HOURS));
    }

    @Override
    @Transactional
    public int purgeOldBlockedEmails() {
        return blockedEmailRepository.deleteOld(yearAgo());
    }

    @Override
    @Transactional
    public int purgeOldRevealLogs() {
        return revealLogRepository.deleteOld(yearAgo());
    }

    @Override
    @Transactional
    public int purgeWithdrawnAgreements() {
        return memberAgreementRepository.deleteOfWithdrawnBefore(yearAgo());
    }

    @Override
    @Transactional
    public int clearWithdrawnStatusReasons() {
        return memberRepository.clearStatusReasonOfWithdrawnBefore(yearAgo());
    }

    @Override
    @Transactional
    public int purgeOldDailyUsage() {
        return memberDailyUsageRepository.deleteBefore(LocalDate.now(clock).minusDays(DAILY_USAGE_KEEP_DAYS));
    }

    @Override
    @Transactional
    public int purgeHandledReports() {
        return reportRepository.deleteHandledBefore(yearAgo());
    }

    @Override
    @Transactional
    public int purgeHandledDomainRequests() {
        return schoolDomainRequestRepository.deleteHandledBefore(LocalDateTime.now(clock).minusDays(DOMAIN_REQUEST_KEEP_DAYS));
    }

    @Override
    @Transactional
    public int clearPastTimetableShares() {
        SemesterCalendar.YearTerm current = SemesterCalendar.currentOf(LocalDate.now(clock));
        return timetableSemesterRepository.clearPastShares(current.year(),
                TimetableSemester.TERMS.subList(0, TimetableSemester.TERMS.indexOf(current.term())));
    }

    @Override
    @Transactional
    public int purgeOldTimetableShareReports() {
        return timetableShareReportRepository.deleteOld(yearAgo());
    }

    @Override
    @Transactional
    public int purgeOldTimetableShareHidden() {
        return timetableShareHiddenRepository.deleteOld(yearAgo());
    }
}
