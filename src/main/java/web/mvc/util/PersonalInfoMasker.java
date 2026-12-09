package web.mvc.util;

import java.util.regex.Pattern;

/**
 * AI로 보내기 전에 개인정보 가리기 (순수 함수, U4-4 시간표 글 붙여넣기)
 * - 메일 → [메일], 전화번호(010-1234-5678 / 010 1234 5678 / 01012345678 / 02-123-4567) → [전화], 7자리 이상 숫자(학번 등) → [숫자]
 * - 시각·시각 범위(09:00-10:15), 날짜(2026-03-02), 짧은 숫자(학점 3, 강의실 101)는 그대로
 */
public final class PersonalInfoMasker {

    private PersonalInfoMasker() {
    }

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    // 휴대폰 01X + 3~4 + 4, 지역번호 0X(X) + 3~4 + 4. 사이에 하이픈·공백·점 하나까지
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)(?:01[016789]|0[2-6]\\d?)[-\\s.]?\\d{3,4}[-\\s.]?\\d{4}(?!\\d)");
    private static final Pattern LONG_NUMBER = Pattern.compile("\\d{7,}");

    public static String mask(String text) {
        if (text == null) return null;
        String t = EMAIL.matcher(text).replaceAll("[메일]");
        t = PHONE.matcher(t).replaceAll("[전화]");
        return LONG_NUMBER.matcher(t).replaceAll("[숫자]");
    }
}
