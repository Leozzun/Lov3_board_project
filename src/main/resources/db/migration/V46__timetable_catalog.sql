-- V46: 시간표 공유를 걷어내고 "우리 과 시간표·과목 목록"으로 (UNIV3 U4-6, 2026-12-18 방향 변경, SPEC 7-6)
-- 회원이 켜는 공유·신고가 없어짐. 같은 과목(시간표)을 2명 이상이 넣었을 때만 회원 정보 없이 목록에 씀. 따로 집계하지 않고 볼 때마다 원본에서 셈
-- 지우는 것 (V44·V45, 운영에 나간 적 없음): timetable_share_report(신고), timetable_share_setting(공유 켬·끔), timetable_share_hidden·share_hidden_id(신고·숨김), 공유 동의 기록
-- timetable_catalog_setting: 회원당 1줄, 없으면 안내를 아직 안 봄 → 목록에 안 셈. notice_date = 안내를 본 시각, excluded = 내 과목을 과목 목록에 쓰지 않기
-- timetable_catalog_hidden: 관리자가 숨긴 것. kind BUNDLE(시간표 묶음, 학과마다) / COURSE(과목, 학교 전체라 department_key는 빈 글)
--   content_key = share_hash 또는 course_key, key_version = 비교값 규칙 번호(다시 계산할 때 새 값으로 옮기고 옛 기록은 지움), summary = 관리자 화면용 과목 이름. 회원 정보 없음. 해제하면 바로, 아니면 1년 뒤 삭제
-- timetable_semester.share_*: 목록에 셀 학기의 표시 (컬럼 이름은 V44 그대로). share_key_version = 비교값을 만든 규칙 번호(TimetableShareHash.VERSION), 지금과 다르면 서버가 켜질 때 다시 계산
-- timetable_course.name_key: 검색용 과목 이름(공백·대소문자 통일), course_key: 이름+시간 비교값 (연락처가 있으면 NULL → 안 셈). 학기에 표시가 있을 때만 씀
DROP TABLE `timetable_share_report`;
DROP TABLE `timetable_share_setting`;

ALTER TABLE `timetable_semester`
  DROP FOREIGN KEY `fk_timetable_semester_share_hidden`,
  DROP KEY `idx_timetable_semester_share_hidden`,
  DROP COLUMN `share_hidden_id`,
  ADD COLUMN `share_key_version` int DEFAULT NULL AFTER `share_hash`;

DROP TABLE `timetable_share_hidden`;

-- 공유에 동의해서 붙은 표시와 동의 기록은 새 안내와 다른 것이라 지움 (안내를 보면 다시 붙음). 관리자 등록분(member_no NULL)은 그대로 두고 비교값만 다시 계산
UPDATE `timetable_semester` SET `share_school_id` = NULL, `share_department` = NULL, `share_department_key` = NULL, `share_hash` = NULL WHERE `member_no` IS NOT NULL;
UPDATE `timetable_course` SET `source` = 'CATALOG' WHERE `source` = 'SHARED';
DELETE FROM `member_agreement` WHERE `agreement_type` = 'TIMETABLE_SHARE';

ALTER TABLE `timetable_course`
  ADD COLUMN `name_key` varchar(60) DEFAULT NULL AFTER `name`,
  ADD COLUMN `course_key` char(64) DEFAULT NULL AFTER `name_key`,
  ADD KEY `idx_timetable_course_catalog` (`timetable_semester_id`, `course_key`, `name_key`);

CREATE TABLE `timetable_catalog_setting` (
  `member_no` bigint NOT NULL,
  `excluded` tinyint(1) NOT NULL DEFAULT 0,
  `notice_date` datetime(6) NOT NULL,
  `mod_date` datetime(6) NOT NULL,
  PRIMARY KEY (`member_no`),
  CONSTRAINT `fk_timetable_catalog_setting_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `timetable_catalog_hidden` (
  `timetable_catalog_hidden_id` bigint NOT NULL AUTO_INCREMENT,
  `kind` varchar(10) NOT NULL,
  `school_id` bigint NOT NULL,
  `year` int NOT NULL,
  `term` varchar(10) NOT NULL,
  `department_key` varchar(60) NOT NULL DEFAULT '',
  `content_key` char(64) NOT NULL,
  `key_version` int NOT NULL,
  `summary` varchar(200) NOT NULL,
  `hidden_date` datetime(6) NOT NULL,
  PRIMARY KEY (`timetable_catalog_hidden_id`),
  UNIQUE KEY `uk_timetable_catalog_hidden` (`school_id`, `year`, `term`, `kind`, `department_key`, `content_key`),
  KEY `idx_timetable_catalog_hidden_date` (`hidden_date`),
  CONSTRAINT `fk_timetable_catalog_hidden_school` FOREIGN KEY (`school_id`) REFERENCES `school` (`school_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
