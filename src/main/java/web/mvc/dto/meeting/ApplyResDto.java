package web.mvc.dto.meeting;

// 신청 결과. classNotice = CLASS(모임 시각에 수업 있음, 경고만) / NO_TIMETABLE(그 학기 시간표 없음, 안내 한 줄) / null
public record ApplyResDto(Long applicationId, String status, Long matchId, String classNotice) {
}
