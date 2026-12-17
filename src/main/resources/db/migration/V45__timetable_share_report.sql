-- V45: 공유 시간표 신고·숨김을 묶음(같은 내용) 기준으로 (UNIV3 U4-6, 2026-12-17, SPEC 7-6)
-- 묶음 = 학교·연도·학기·학과 비교값(DepartmentKey)·해시(TimetableShareHash)
-- V44의 신고 표는 학기 행에 붙어 있어서, 신고받은 사람이 시간표를 지우면 신고가 사라지고 고치면 신고가 다른 묶음으로 따라감 → 다시 만듦 (쓰는 코드 없었음)
-- timetable_share_hidden: 숨긴 묶음. 나중에 같은 내용이 새로 공유돼도 숨김. 회원 정보 없음. 해제하면 바로, 아니면 1년 뒤 삭제
--   reason: REPORT(신고 3건) / ADMIN(관리자)
-- timetable_semester.share_hidden_id: 숨길 때 같은 묶음이던 행 (내용을 고쳐도 유지). 숨김 기록이 지워지면 DB가 NULL로 → 고친 사람도 함께 풀림
--   V44의 share_hidden_date를 대신함
-- timetable_share_report: 회원·묶음마다 1번, status PENDING(처리 전) / HANDLED(처리됨). 신고 1년 뒤나 탈퇴 때 삭제
DROP TABLE `timetable_share_report`;

CREATE TABLE `timetable_share_hidden` (
  `timetable_share_hidden_id` bigint NOT NULL AUTO_INCREMENT,
  `school_id` bigint NOT NULL,
  `year` int NOT NULL,
  `term` varchar(10) NOT NULL,
  `department_key` varchar(60) NOT NULL,
  `share_hash` char(64) NOT NULL,
  `reason` varchar(10) NOT NULL,
  `hidden_date` datetime(6) NOT NULL,
  PRIMARY KEY (`timetable_share_hidden_id`),
  UNIQUE KEY `uk_timetable_share_hidden` (`school_id`, `year`, `term`, `department_key`, `share_hash`),
  KEY `idx_timetable_share_hidden_date` (`hidden_date`),
  CONSTRAINT `fk_timetable_share_hidden_school` FOREIGN KEY (`school_id`) REFERENCES `school` (`school_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `timetable_share_report` (
  `timetable_share_report_id` bigint NOT NULL AUTO_INCREMENT,
  `school_id` bigint NOT NULL,
  `year` int NOT NULL,
  `term` varchar(10) NOT NULL,
  `department_key` varchar(60) NOT NULL,
  `share_hash` char(64) NOT NULL,
  `member_no` bigint NOT NULL,
  `status` varchar(10) NOT NULL DEFAULT 'PENDING',
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`timetable_share_report_id`),
  UNIQUE KEY `uk_timetable_share_report` (`school_id`, `year`, `term`, `department_key`, `share_hash`, `member_no`),
  KEY `idx_timetable_share_report_member` (`member_no`),
  KEY `idx_timetable_share_report_reg_date` (`reg_date`),
  CONSTRAINT `fk_timetable_share_report_school` FOREIGN KEY (`school_id`) REFERENCES `school` (`school_id`),
  CONSTRAINT `fk_timetable_share_report_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

ALTER TABLE `timetable_semester`
  DROP COLUMN `share_hidden_date`,
  ADD COLUMN `share_hidden_id` bigint DEFAULT NULL AFTER `share_hash`,
  ADD KEY `idx_timetable_semester_share_hidden` (`share_hidden_id`),
  ADD CONSTRAINT `fk_timetable_semester_share_hidden` FOREIGN KEY (`share_hidden_id`) REFERENCES `timetable_share_hidden` (`timetable_share_hidden_id`) ON DELETE SET NULL;
