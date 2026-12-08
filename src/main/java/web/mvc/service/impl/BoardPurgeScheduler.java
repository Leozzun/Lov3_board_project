package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import web.mvc.service.BoardService;

// 삭제한 지 30일 지난 게시글 완전 삭제: 매일 새벽 4시 30분 (U3, SPEC 8장)
@Slf4j
@Component
@RequiredArgsConstructor
public class BoardPurgeScheduler {

    private final BoardService boardService;

    @Scheduled(cron = "0 30 4 * * *", zone = "Asia/Seoul")
    public void purge() {
        log.info("삭제 게시글 완전 삭제 {}건", boardService.purgeDeleted());
    }
}
