package web.mvc.service;

import web.mvc.domain.Member;

/**
 * 학과 비교값 (U4-7, SPEC 2-6·7-6·9-4). 우리 과 과목 목록과 과팅 매칭이 같은 값을 씀. 학과 비교값은 반드시 여기서만 만듦
 * 순서: ① 목록에서 고른 학과(번호) → ② 별칭(합치기) → ③ 목록 학과와 이름 비교값이 같음 → ④ 기존 규칙(DepartmentKey.of)
 * ①~③은 "d 번호"(공백이 들어 있어 직접 입력한 이름의 비교값과 겹칠 수 없음). 합친 학과는 별칭을 따라 합친 쪽 번호
 * 규칙을 바꾸면 TimetableShareHash.VERSION을 올림 (저장된 시간표 비교값을 서버가 켜질 때 다시 계산)
 */
public interface DepartmentKeyService {

    String LIST_PREFIX = "d ";

    // 학과가 비어 있으면 null. schoolId가 null이면 기존 규칙만
    String keyOf(Long schoolId, Long departmentId, String departmentName);

    default String keyOf(Member member) {
        return keyOf(member.getSchool() == null ? null : member.getSchool().getSchoolId(), member.getDepartmentId(), member.getDepartment());
    }
}
