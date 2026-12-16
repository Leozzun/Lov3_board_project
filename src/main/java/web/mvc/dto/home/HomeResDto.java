package web.mvc.dto.home;

import web.mvc.dto.board.BoardResDto;
import web.mvc.dto.meeting.MyMeetingResDto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 홈 (U6, SPEC 10). 섹션마다 따로 만들어서 하나가 실패해도 나머지는 내려감 (HomeSection.error)
 * - now: 서버 시각(Asia/Seoul). 지금·다음 수업, 마감까지 남은 시간 계산용
 * - 관리자(학교 없음): popular(전체 인기글)만, 나머지 섹션은 null
 * - 관리자가 ?schoolId로 학교를 고르면(2026-12-16) viewSchool + 그 학교의 openMeetings(공강 표시 없음)·popular·boardPreview. myMeetings는 계속 null
 * - 회원: profile(본인 프로필 줄), boardPreview(우리 학교 게시판 종류별 최신 글 + 24시간 새 글 수), popular(우리 학교 인기글 3개)
 */
public record HomeResDto(LocalDateTime now, boolean admin,
                         HomeSection<HomeProfileResDto> profile,
                         HomeSection<TodayTimetableResDto> timetable,
                         HomeSection<List<MyMeetingResDto>> myMeetings,
                         HomeSection<HomeMeetingsResDto> openMeetings,
                         HomeSection<List<BoardResDto>> popular,
                         HomeSection<List<BoardPreviewResDto>> boardPreview,
                         HomeViewSchoolResDto viewSchool) {
}
