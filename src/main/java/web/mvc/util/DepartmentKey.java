package web.mvc.util;

import java.text.Normalizer;
import java.util.Locale;

/**
 * 학과 비교값 (우리 과 시간표, SPEC 7-6). 학과는 자유 입력이라 적는 방식이 달라도 같은 학과로 봄
 * - 과목 목록의 학과 비교값은 반드시 이 함수로만 만듦. 학교별 학과 목록이 생기면(V47 예정) 여기만 바꾸고 TimetableShareHash.VERSION을 올림 (저장된 값은 서버가 켜질 때 다시 계산)
 * - 전각·반각 통일, 공백·보이지 않는 글자 제거, 소문자, 끝의 "전공"·"과"·"부" 하나를 뗌 (컴퓨터공학과 = 컴퓨터공학부 = 컴퓨터공학 전공)
 * - 미팅의 같은 과 제외(MeetingMatcher)는 이 값을 쓰지 않음
 */
public final class DepartmentKey {

    private DepartmentKey() {
    }

    static final int MAX_LENGTH = 60;          // timetable_semester.share_department_key
    private static final String[] SUFFIXES = {"전공", "과", "부"};

    // 학과가 비어 있으면 null (우리 과 시간표·과목을 볼 수 없음)
    public static String of(String department) {
        if (department == null) return null;
        String key = Normalizer.normalize(department, Normalizer.Form.NFKC)
                .replaceAll("[\\s\\p{Z}\\p{Cc}\\p{Cf}]+", "").toLowerCase(Locale.ROOT);
        if (key.isEmpty()) return null;
        for (String suffix : SUFFIXES) {
            if (key.endsWith(suffix) && key.length() > suffix.length()) {
                key = key.substring(0, key.length() - suffix.length());
                break;
            }
        }
        return key.codePointCount(0, key.length()) <= MAX_LENGTH ? key : key.substring(0, key.offsetByCodePoints(0, MAX_LENGTH));
    }
}
