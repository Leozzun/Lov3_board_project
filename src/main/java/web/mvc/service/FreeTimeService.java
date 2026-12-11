package web.mvc.service;

import web.mvc.dto.timetable.FreeTimeResDto;

import web.mvc.util.SemesterCalendar;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 빈 시간 (U4-2, SPEC 7-3). 시간표 시간대만 읽고 과목 내용은 꺼내지 않음
 * 남의 빈 시간은 API로 내보내지 않음: freeTimeOf는 내 화면용, hasClassAt은 서버 안(미팅 신청·매칭)에서만 부름
 */
public interface FreeTimeService {

    // 내 학기 빈 시간 (30분 칸 단위)
    FreeTimeResDto freeTimeOf(Long memberNo, int year, String term);

    // 그 시각부터 minutes 동안 수업이 있는지 (실제 시작·끝 시각으로 비교, 칸 반올림 없음). 학기는 날짜로 정함(설정값 기간)
    ClassCheck hasClassAt(Long memberNo, LocalDateTime start, int minutes);

    // 미팅 경고용: 모임 시각부터 설정한 길이(timetable.meeting-check-minutes, 기본 2시간) 동안
    ClassCheck hasClassAtMeeting(Long memberNo, LocalDateTime start);

    // 모집 중 목록용 (U6-a): 모임 시각 여러 개를 한 번에. 학기마다 시간표 확인·시간대 조회를 한 번씩만 (모임 수와 무관, N+1 없음)
    // 값: true 수업 있음 / false 없음 / null 그 학기 시간표 없음. 겹침 기준은 hasClassAtMeeting과 같음
    Map<LocalDateTime, Boolean> classAtMeetings(Long memberNo, Collection<LocalDateTime> starts);

    // 날짜가 실제로 속한 학기 (계절학기 포함, 설정값 timetable.term.*). 홈 오늘 시간표(U6)도 같은 기준
    SemesterCalendar.YearTerm termOf(LocalDate date);

    // hasTimetable=false면 그 학기 시간표를 안 넣은 것 → 경고하지 않음
    record ClassCheck(boolean hasTimetable, boolean hasClass) {
    }
}
