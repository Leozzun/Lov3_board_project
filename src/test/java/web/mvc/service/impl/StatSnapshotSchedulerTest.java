package web.mvc.service.impl;

import org.junit.jupiter.api.Test;
import web.mvc.service.StatSnapshotService;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

// U8: 켜질 때는 어제 집계가 없을 때만 채우고, 집계가 실패해도 서버는 그대로
class StatSnapshotSchedulerTest {

    private final StatSnapshotService service = mock(StatSnapshotService.class);

    @Test
    void 켜질_때_어제_집계가_없을_때만_채운다() {
        StatSnapshotScheduler scheduler = new StatSnapshotScheduler(service, true);
        given(service.isUpToDate()).willReturn(true, false);
        scheduler.onStart();
        verify(service, never()).snapshot();
        scheduler.onStart();
        verify(service, times(1)).snapshot();
    }

    @Test
    void 설정으로_끄면_아무것도_안_한다() {
        new StatSnapshotScheduler(service, false).onStart();
        verifyNoInteractions(service);
    }

    @Test
    void 실패해도_예외를_던지지_않는다() {
        StatSnapshotScheduler scheduler = new StatSnapshotScheduler(service, true);
        given(service.isUpToDate()).willThrow(new IllegalStateException());
        given(service.snapshot()).willThrow(new IllegalStateException());
        assertThatCode(scheduler::onStart).doesNotThrowAnyException();
        assertThatCode(scheduler::daily).doesNotThrowAnyException();
    }
}
