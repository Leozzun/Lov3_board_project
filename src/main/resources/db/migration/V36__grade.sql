-- V36: 학점 계산기 (UNIV3 U4-3, 2026-12-09, SPEC 7-4·7-5). 성적은 나만 보기 (남에게 보이는 곳·미팅 매칭에 쓰지 않음)
-- timetable_course.grade: 성적 글자 (4.5: A+ A0 B+ B0 C+ C0 D+ D0 F / 4.3: A+ A0 A- B+ B0 B- C+ C0 C- D+ D0 D- F / P NP), NULL = 수강 중
--   점수는 저장하지 않고 볼 때 만점표로 계산
-- timetable_course.exclude_from_gpa: 계산에서 빼기 (재수강으로 대체된 이전 과목 등, 사용자가 직접 켬)
-- grade_setting: 회원당 1줄, 없으면 기본값(만점 4.5, 졸업 목표 없음)
ALTER TABLE `timetable_course`
  ADD COLUMN `grade` varchar(3) DEFAULT NULL AFTER `major`,
  ADD COLUMN `exclude_from_gpa` tinyint(1) NOT NULL DEFAULT 0 AFTER `grade`;

CREATE TABLE `grade_setting` (
  `member_no` bigint NOT NULL,
  `grade_scale` decimal(2,1) NOT NULL DEFAULT 4.5,
  `graduation_credit` int DEFAULT NULL,
  `mod_date` datetime(6) NOT NULL,
  PRIMARY KEY (`member_no`),
  CONSTRAINT `fk_grade_setting_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
