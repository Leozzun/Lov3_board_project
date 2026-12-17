package web.mvc.service.impl;

import org.junit.jupiter.api.Test;
import web.mvc.service.BoardCommentService;
import web.mvc.service.BoardService;
import web.mvc.service.ReportService;
import web.mvc.service.RetentionService;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

// U8: 보관 기간 규칙 하나가 실패해도 나머지 규칙은 돈다
class BoardPurgeSchedulerTest {

    @Test
    void 보관_기간_규칙_하나가_실패해도_나머지를_실행한다() {
        RetentionService retention = mock(RetentionService.class);
        given(retention.purgeOldMeetingRecords()).willThrow(new IllegalStateException("db"));
        BoardPurgeScheduler scheduler = new BoardPurgeScheduler(mock(BoardService.class), mock(BoardCommentService.class),
                mock(ReportService.class), retention);

        scheduler.purge();

        verify(retention).purgeOldMeetingRecords();
        verify(retention).purgeWithdrawnBlocks();
        verify(retention).purgeOldEmailVerifications();
        verify(retention).purgeOldBlockedEmails();
        verify(retention).purgeOldRevealLogs();
        verify(retention).purgeWithdrawnAgreements();
        verify(retention).clearWithdrawnStatusReasons();
        verify(retention).purgeOldDailyUsage();
        verify(retention).purgeHandledReports();
        verify(retention).purgeHandledDomainRequests();
        verify(retention).clearPastTimetableShares();
        verify(retention).purgeOldTimetableShareReports();
        verify(retention).purgeOldTimetableShareHidden();
    }
}
