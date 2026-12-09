package web.mvc.dto.meeting;

import java.util.List;
import java.util.Map;

// 관리자 숫자 화면 (운영도): 개인 신청자 목록 없이 숫자만. 개인 열람은 신고 처리 때 그 매칭만 (U5-4, 열람 기록)
public record MeetingAdminStatsResDto(long waitingMale, long waitingFemale, List<MeetingStatsResDto.Group> waitingGroups,
                                      Map<String, Long> applications, Map<String, Long> matches) {
}
