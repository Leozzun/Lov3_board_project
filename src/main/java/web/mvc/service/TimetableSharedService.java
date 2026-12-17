package web.mvc.service;

import web.mvc.dto.timetable.ImportReqDto;
import web.mvc.dto.timetable.ImportResDto;
import web.mvc.dto.timetable.SharedListResDto;
import web.mvc.dto.timetable.SharedPreviewResDto;

/**
 * 공유된 시간표 보기·가져오기 (SPEC 7-6). 같은 학교·학과·학기만
 * key로 받는 메서드는 볼 수 없는 이유(다른 학교·학과·학기, 미인증, 정지, 숨김, 없는 key)를 구분하지 않고 같은 404
 */
public interface TimetableSharedService {

    SharedListResDto getList(Long memberNo, int year, String term);

    SharedPreviewResDto getPreview(Long memberNo, int year, String term, String key);

    ImportResDto importTo(Long memberNo, int year, String term, String key, ImportReqDto dto);

    // 신고: 회원당 묶음마다 1번(409), 내가 쓰는 시간표는 안 됨(400). 처리 전 신고 3건이면 숨김 (관리자 등록분이 있는 묶음은 신고만 쌓임)
    void report(Long memberNo, int year, String term, String key);

    // 숨김 해제 (관리자, 화면은 6단계): 숨김 기록을 지우고 처리 전 신고를 모두 처리됨으로. 같이 숨겨졌던 사람은 내용을 고쳤어도 함께 풀림
    void unhide(Long hiddenId);
}
