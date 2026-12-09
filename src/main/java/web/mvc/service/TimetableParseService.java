package web.mvc.service;

import web.mvc.dto.timetable.ParseTextResDto;
import web.mvc.dto.timetable.ParseUsageResDto;
import web.mvc.dto.timetable.PhotoUsageResDto;

// 시간표 글 붙여넣기(U4-4)·사진(U4-5) → AI 초안 (SPEC 7-1·7-2·7-5). 저장하지 않음 (저장은 TimetableService.addCourses)
public interface TimetableParseService {

    ParseTextResDto parseText(Long memberNo, String text);

    ParseUsageResDto usage(Long memberNo);

    // 사진 → 초안. 사진은 메모리에서만 줄여서 보내고 버림 (S3·DB·로그 없음). 동의 기록이 없으면 400
    ParseTextResDto parseImage(Long memberNo, byte[] image);

    PhotoUsageResDto photoUsage(Long memberNo);

    // 시간표 사진 AI 인식 동의 (처음 한 번, member_agreement TIMETABLE_PHOTO_AI)
    void consentPhoto(Long memberNo);
}
