package web.mvc.service;

import web.mvc.dto.report.ReportReqDto;

public interface ReportService {

    // 신고 (같은 대상 1번). 학교 인증 회원 신고가 기준 수에 닿으면 글·댓글 자동 숨김
    void report(ReportReqDto dto, Long memberNo);

    // 탈퇴: 내가 한 신고, 나를 대상으로 한 신고, 지워진 내 글의 신고 삭제
    void onWithdraw(Long memberNo);

    // 완전 삭제된 글·댓글의 신고 정리 (매일 04:30)
    int purgeOrphans();
}
