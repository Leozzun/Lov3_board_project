-- V35: 시간표 (UNIV3 U4-1, 2026-12-09, SPEC 7-1·7-5). 나만 보기
-- timetable_semester: 회원·연도·학기(SPRING 1학기 / SUMMER 여름 계절 / FALL 2학기 / WINTER 겨울 계절)마다 1줄, 첫 과목을 넣을 때 만들어짐
-- timetable_course: 과목 (성적은 U4-3에서 컬럼 추가). source = MANUAL(직접) / AI_TEXT / AI_IMAGE (U4-4·U4-5)
-- timetable_course_time: 과목 시간대, 요일 1=월 ~ 7=일, 5분 단위(서버 검사). 빈 시간 계산(U4-2)은 이 표만 읽음
-- 학기를 지우면 과목·시간대도 DB에서 같이 삭제. 탈퇴는 서비스가 학기를 지움 (회원 행은 익명으로 남으므로)
CREATE TABLE `timetable_semester` (
  `timetable_semester_id` bigint NOT NULL AUTO_INCREMENT,
  `member_no` bigint NOT NULL,
  `year` int NOT NULL,
  `term` varchar(10) NOT NULL,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`timetable_semester_id`),
  UNIQUE KEY `uk_timetable_semester` (`member_no`, `year`, `term`),
  CONSTRAINT `fk_timetable_semester_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `timetable_course` (
  `timetable_course_id` bigint NOT NULL AUTO_INCREMENT,
  `timetable_semester_id` bigint NOT NULL,
  `name` varchar(50) NOT NULL,
  `professor` varchar(30) DEFAULT NULL,
  `room` varchar(30) DEFAULT NULL,
  `credit` decimal(3,1) NOT NULL DEFAULT 3.0,
  `major` tinyint(1) NOT NULL DEFAULT 0,
  `color_index` int NOT NULL DEFAULT 0,
  `source` varchar(10) NOT NULL DEFAULT 'MANUAL',
  `reg_date` datetime(6) NOT NULL,
  `mod_date` datetime(6) NOT NULL,
  PRIMARY KEY (`timetable_course_id`),
  KEY `idx_timetable_course_semester` (`timetable_semester_id`),
  CONSTRAINT `fk_timetable_course_semester` FOREIGN KEY (`timetable_semester_id`) REFERENCES `timetable_semester` (`timetable_semester_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `timetable_course_time` (
  `timetable_course_time_id` bigint NOT NULL AUTO_INCREMENT,
  `timetable_course_id` bigint NOT NULL,
  `day_of_week` tinyint NOT NULL,
  `start_time` time NOT NULL,
  `end_time` time NOT NULL,
  PRIMARY KEY (`timetable_course_time_id`),
  KEY `idx_timetable_course_time_course` (`timetable_course_id`),
  CONSTRAINT `fk_timetable_course_time_course` FOREIGN KEY (`timetable_course_id`) REFERENCES `timetable_course` (`timetable_course_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
