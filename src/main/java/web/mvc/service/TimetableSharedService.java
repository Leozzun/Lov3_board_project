package web.mvc.service;

import web.mvc.dto.timetable.ImportReqDto;
import web.mvc.dto.timetable.ImportResDto;
import web.mvc.dto.timetable.SharedListResDto;
import web.mvc.dto.timetable.SharedPreviewResDto;

/**
 * 우리 과 시간표 보기·가져오기 (SPEC 7-6). 같은 학교·학과·학기만
 * key로 받는 메서드는 볼 수 없는 이유(다른 학교·학과·학기, 미인증, 정지, 숨김, 없는 key)를 구분하지 않고 같은 404
 */
public interface TimetableSharedService {

    SharedListResDto getList(Long memberNo, int year, String term);

    SharedPreviewResDto getPreview(Long memberNo, int year, String term, String key);

    ImportResDto importTo(Long memberNo, int year, String term, String key, ImportReqDto dto);
}
