package web.mvc.service;

import web.mvc.dto.timetable.ParseTextResDto;
import web.mvc.dto.timetable.ParseUsageResDto;

// 시간표 글 붙여넣기 → AI 초안 (U4-4, SPEC 7-1·7-5). 저장하지 않음 (저장은 TimetableService.addCourses)
public interface TimetableParseService {

    ParseTextResDto parseText(Long memberNo, String text);

    ParseUsageResDto usage(Long memberNo);
}
