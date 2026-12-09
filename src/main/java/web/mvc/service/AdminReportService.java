package web.mvc.service;

import web.mvc.dto.report.AdminReportResDto;
import web.mvc.dto.report.AnonymousRevealLogResDto;
import web.mvc.dto.report.AnonymousRevealReqDto;
import web.mvc.dto.report.AnonymousRevealResDto;
import web.mvc.dto.report.ReportHandleReqDto;

import java.util.List;

public interface AdminReportService {

    // 신고된 대상 목록 (PENDING = 처리 전, HANDLED = 최근 처리)
    List<AdminReportResDto> getReports(String status);

    // 숨김·복구·삭제·문제 없음 → 그 대상의 처리 전 신고를 모두 처리 완료로
    void handle(ReportHandleReqDto dto, Long adminNo);

    // 신고된 익명 글·댓글의 작성자 확인 (열람 기록 저장)
    AnonymousRevealResDto reveal(AnonymousRevealReqDto dto, Long adminNo);

    List<AnonymousRevealLogResDto> getRevealLogs();
}
