package web.mvc.service;

import web.mvc.dto.meeting.MatchAccessLogResDto;
import web.mvc.dto.meeting.MeetingWarningAdminResDto;
import web.mvc.dto.meeting.NoShowDetailResDto;
import web.mvc.dto.meeting.NoShowSummaryResDto;

import java.util.List;

// 관리자: 미팅 경고·노쇼 신고 (U5-4, SPEC 9-10·9-5-2)
public interface MeetingWarningAdminService {

    // 경고 목록 (최근 300건, 회원 번호를 주면 그 회원만)
    List<MeetingWarningAdminResDto> getWarnings(Long memberNo);

    // 잘못된 경고 취소 → 제한은 다음 조회부터 다시 계산
    MeetingWarningAdminResDto cancelWarning(Long warningId);

    // 노쇼 신고가 들어온 매칭 (숫자만)
    List<NoShowSummaryResDto> getNoShowMatches();

    // 신고가 들어온 매칭 하나 열어 보기 + 열람 기록
    NoShowDetailResDto openNoShowMatch(Long adminNo, Long matchId);

    List<MatchAccessLogResDto> getAccessLogs();
}
