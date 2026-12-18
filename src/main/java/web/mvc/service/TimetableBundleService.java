package web.mvc.service;

import web.mvc.dto.timetable.BundleListResDto;
import web.mvc.dto.timetable.BundlePreviewResDto;
import web.mvc.dto.timetable.ImportReqDto;
import web.mvc.dto.timetable.ImportResDto;

import java.util.List;

/**
 * 우리 과 시간표(묶음) 보기·가져오기 (SPEC 7-6). 같은 학교·학과·학기에서 나 말고 2명 이상이 넣었거나 관리자가 등록한 것만
 * key로 받는 메서드는 볼 수 없는 이유(다른 학교·학과·학기, 미인증, 정지, 2명 미만, 숨김, 없는 key)를 구분하지 않고 같은 404
 */
public interface TimetableBundleService {

    BundleListResDto getList(Long memberNo, int year, String term);

    // 관리자 화면: 그 학교·학과·학기에서 보이는 묶음 (아무도 빼지 않고 셈, mine은 항상 false)
    List<BundleListResDto.Item> adminList(Long schoolId, int year, String term, String departmentKey);

    BundlePreviewResDto getPreview(Long memberNo, int year, String term, String key);

    ImportResDto importTo(Long memberNo, int year, String term, String key, ImportReqDto dto);
}
