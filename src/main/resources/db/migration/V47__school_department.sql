-- V47: 학교별 학과 목록 (UNIV3 U4-7, 2026-12-18). 학과 입력칸에서 내 학교 학과를 골라 넣고, 직접 입력도 그대로 받음
-- school_department: 학교의 학과 한 줄. name_key = 비교값(DepartmentKey, 학교 안에서 하나). source PUBLIC(공공데이터 적재) / ADMIN(관리자 추가)
--   hidden = 목록·검색에서 뺌(이미 고른 회원은 그대로). academy_major_code·last_seen_date = 대학알리미 학과코드와 마지막으로 공시에 보인 날(매년 갱신할 때 맞추기용)
-- school_department_alias: 직접 입력한 학과 이름(비교값) → 목록 학과. 관리자 "합치기"가 한 줄씩 넣음
-- school.academy_code: 대학알리미 학교코드 (매년 갱신할 때 학교 이름 대신 맞추기용, 없으면 NULL)
-- member.department_id: 목록에서 고른 학과 (직접 입력이면 NULL, 이름은 member.department에 그대로)
-- meeting_application.department_key: 신청 당시 학과 비교값. 과팅 매칭은 이 값으로 묶음 (예전 신청은 배포 때 채움)
-- 학과 이름 칸 30 → 50자 (공식 학과명이 최대 46자): member·meeting_application·timetable_semester.share_department
CREATE TABLE `school_department` (
  `school_department_id` bigint NOT NULL AUTO_INCREMENT,
  `school_id` bigint NOT NULL,
  `department_name` varchar(50) NOT NULL,
  `name_key` varchar(60) NOT NULL,
  `source` varchar(10) NOT NULL,
  `hidden` tinyint(1) NOT NULL DEFAULT 0,
  `academy_major_code` varchar(20) DEFAULT NULL,
  `last_seen_date` date DEFAULT NULL,
  `reg_date` datetime(6) NOT NULL,
  `mod_date` datetime(6) NOT NULL,
  PRIMARY KEY (`school_department_id`),
  UNIQUE KEY `uk_school_department_key` (`school_id`, `name_key`),
  KEY `idx_school_department_code` (`school_id`, `academy_major_code`),
  CONSTRAINT `fk_school_department_school` FOREIGN KEY (`school_id`) REFERENCES `school` (`school_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `school_department_alias` (
  `school_department_alias_id` bigint NOT NULL AUTO_INCREMENT,
  `school_id` bigint NOT NULL,
  `alias_key` varchar(60) NOT NULL,
  `school_department_id` bigint NOT NULL,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`school_department_alias_id`),
  UNIQUE KEY `uk_school_department_alias` (`school_id`, `alias_key`),
  KEY `idx_school_department_alias_department` (`school_department_id`),
  CONSTRAINT `fk_school_department_alias_school` FOREIGN KEY (`school_id`) REFERENCES `school` (`school_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_school_department_alias_department` FOREIGN KEY (`school_department_id`) REFERENCES `school_department` (`school_department_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

ALTER TABLE `school`
  ADD COLUMN `academy_code` varchar(20) DEFAULT NULL,
  ADD UNIQUE KEY `uk_school_academy_code` (`academy_code`);

ALTER TABLE `member`
  MODIFY COLUMN `department` varchar(50) NULL,
  ADD COLUMN `department_id` bigint DEFAULT NULL AFTER `department`,
  ADD KEY `idx_member_department` (`department_id`),
  ADD CONSTRAINT `fk_member_department` FOREIGN KEY (`department_id`) REFERENCES `school_department` (`school_department_id`) ON DELETE SET NULL;

ALTER TABLE `meeting_application`
  MODIFY COLUMN `department` varchar(50) DEFAULT NULL,
  ADD COLUMN `department_key` varchar(60) DEFAULT NULL AFTER `department`;

ALTER TABLE `timetable_semester`
  MODIFY COLUMN `share_department` varchar(50) DEFAULT NULL;
