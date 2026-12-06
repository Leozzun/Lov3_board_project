package web.mvc.util;

import java.time.LocalDate;
import java.time.Period;

// 만 나이 계산 (생일 당일부터 한 살 더함)
public final class AgeUtil {

    private AgeUtil() {
    }

    // 생년월일이 없으면 null (생년월일 입력 전 기존 회원)
    public static Integer age(LocalDate birthDate, LocalDate today) {
        if (birthDate == null) {
            return null;
        }
        return Period.between(birthDate, today).getYears();
    }

    public static Integer age(LocalDate birthDate) {
        return age(birthDate, LocalDate.now());
    }
}
