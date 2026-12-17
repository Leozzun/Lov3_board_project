package web.mvc.util;

import org.junit.jupiter.api.Test;
import web.mvc.domain.TimetableCourse;
import web.mvc.domain.TimetableCourseTime;
import web.mvc.util.CatalogCourse.Owner;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 여러 회원이 넣은 같은 과목을 하나로 (SPEC 7-6)
class CatalogCourseTest {

    private static TimetableCourse course(String name, String professor, String room, String credit, int startHour) {
        TimetableCourse c = new TimetableCourse();
        c.setName(name);
        c.setProfessor(professor);
        c.setRoom(room);
        c.setCredit(new BigDecimal(credit));
        TimetableCourseTime t = new TimetableCourseTime();
        t.setDayOfWeek(1);
        t.setStartTime(LocalTime.of(startHour, 0));
        t.setEndTime(LocalTime.of(startHour, 50));
        c.getTimes().add(t);
        return c;
    }

    private static Owner member(TimetableCourse... courses) {
        return new Owner(false, List.of(courses));
    }

    private static CatalogCourse one(Owner... owners) {
        List<CatalogCourse> list = CatalogCourse.ofBundle(List.of(owners), true);
        assertThat(list).hasSize(1);
        return list.get(0);
    }

    @Test
    void 두_명이_같은_값만_채우고_많은_쪽을_고르고_비기면_비움() {
        Owner kim = member(course("실습", "김교수", "101", "3.0", 9));
        Owner park = member(course("실습", "박교수", null, "2.0", 9));
        assertThat(one(kim, park).professor()).isNull();
        assertThat(one(kim, park).credit()).isNull();
        assertThat(one(kim, park, kim).professor()).isEqualTo("김교수");
        assertThat(one(kim, park, kim).credit()).isEqualByComparingTo("3");
        assertThat(one(kim, park, kim, park).professor()).isNull();                            // 2:2
        assertThat(one(kim, park, kim, park).room()).isEqualTo("101");                         // 안 적은 사람은 표가 아님
        assertThat(one(kim, park, kim, park, kim).professor()).isEqualTo("김교수");               // 3:2
    }

    @Test
    void 이름은_많이_쓴_표기이고_한_사람이_나눠_넣은_과목은_한_표() {
        assertThat(one(member(course("자료 구조", null, null, "3.0", 9)), member(course("자료구조", null, null, "3.0", 9)), member(course("자료구조", null, null, "3.0", 9))).name()).isEqualTo("자료구조");

        Owner split = member(course("실습", "김교수", "101", "1.0", 9), course("실습", "김교수", "102", "2.0", 10));
        CatalogCourse alone = one(split, member(course("실습", "박교수", "103", "1.0", 9)));
        assertThat(alone.professor()).isNull();                                                 // 두 줄이어도 한 사람
        CatalogCourse c = one(split, split);
        assertThat(c.professor()).isEqualTo("김교수");
        assertThat(c.room()).isNull();                                                          // 한 사람 안에서 다르면 없음
        assertThat(c.credit()).isEqualByComparingTo("3");                                       // 나눠 넣은 학점은 합침
        assertThat(c.times()).hasSize(1);                                                       // 10분 쉬는 시간은 하나로
        assertThat(c.times().get(0).getEndTime()).isEqualTo(LocalTime.of(10, 50));
    }

    @Test
    void 관리자_등록분이_있으면_그_값_그대로() {
        Owner admin = new Owner(true, List.of(course("실습", "학과교수", null, "1.0", 9)));
        Owner kim = member(course("실습", "김교수", "101", "3.0", 9));
        CatalogCourse c = one(kim, kim, admin);
        assertThat(c.professor()).isEqualTo("학과교수");
        assertThat(c.room()).isNull();
        assertThat(c.credit()).isEqualByComparingTo("1");
    }
}
