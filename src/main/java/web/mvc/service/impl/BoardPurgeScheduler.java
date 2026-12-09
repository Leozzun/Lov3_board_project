package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import web.mvc.service.BoardCommentService;
import web.mvc.service.BoardService;
import web.mvc.service.ReportService;

// 삭제한 지 30일 지난 게시글·댓글 정리 + 어제까지의 조회수 중복 확인 기록 삭제 + 지워진 글·댓글의 신고 정리: 매일 새벽 4시 30분 (U3, SPEC 8장). 글이 지워지면 그 글 댓글은 DB에서 같이 삭제
@Slf4j
@Component
@RequiredArgsConstructor
public class BoardPurgeScheduler {

    private final BoardService boardService;
    private final BoardCommentService boardCommentService;
    private final ReportService reportService;

    @Scheduled(cron = "0 30 4 * * *", zone = "Asia/Seoul")
    public void purge() {
        log.info("삭제 게시글 완전 삭제 {}건, 삭제 댓글 정리 {}건, 지난 조회 기록 삭제 {}건, 지워진 글·댓글의 신고 정리 {}건",
                boardService.purgeDeleted(), boardCommentService.purgeDeleted(), boardService.purgeOldViews(), reportService.purgeOrphans());
    }
}
