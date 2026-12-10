package web.mvc.dto.home;

import web.mvc.dto.board.BoardResDto;
import web.mvc.dto.meeting.MyMeetingResDto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 홈 (U6, SPEC 10). 섹션마다 따로 만들어서 하나가 실패해도 나머지는 내려감 (HomeSection.error)
 * - now: 서버 시각(Asia/Seoul). 지금·다음 수업, 마감까지 남은 시간 계산용
 * - 관리자(학교 없음): popular(전체 인기글)만, 나머지 섹션은 null
 * - 회원: popular = 우리 학교 인기글, latest = 우리 학교 최신글(인기글에 나온 글 제외)
 */
public record HomeResDto(LocalDateTime now, boolean admin,
                         HomeSection<TodayTimetableResDto> timetable,
                         HomeSection<List<MyMeetingResDto>> myMeetings,
                         HomeSection<HomeMeetingsResDto> openMeetings,
                         HomeSection<List<BoardResDto>> popular,
                         HomeSection<List<BoardResDto>> latest) {
}
