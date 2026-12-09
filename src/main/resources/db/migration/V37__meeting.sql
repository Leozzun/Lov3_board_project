-- V37: 미팅 모임 (UNIV3 U5-1, 2026-12-10, SPEC 9-2)
-- meeting: 형태(2:2·3:3·4:4)마다 주 1개 풀. kind = DEPT(과팅, 학교 1개) / SCHOOL(학팅, 학교 2개 이상)
--   status = DRAFT(자동 생성·관리자 등록) → OPEN(승인, 모집 중) → CLOSED(마감) → DONE(끝), 승인 안 된 채 마감 지난 초안·관리자 취소 = CANCELED
--   end_at = 만나는 시각 + 2시간(설정값, 노쇼 신고 기준). week_start = 만나는 날이 속한 주의 월요일 (한 사람 한 주에 하나, U5-2)
--   auto_key = 과팅 자동 생성 모임의 중복 방지 키 'DEPT:{school_id}:{team_size}:{week_start}' (학팅·관리자 등록은 NULL, UNIQUE는 NULL 여러 개 허용)
--   reg_member_no = 등록한 관리자 (자동 생성이면 NULL). 관리자가 탈퇴해도 모임은 남게 FK 없음
-- meeting_school: 모임에 들어가는 학교 (과팅 1개, 학팅 2개 이상)
-- school.meeting_enabled: 관리자가 켠 학교만 매주 과팅 초안 생성 (기본 꺼짐)
CREATE TABLE `meeting` (
  `meeting_id` bigint NOT NULL AUTO_INCREMENT,
  `kind` varchar(10) NOT NULL,
  `team_size` int NOT NULL,
  `meet_at` datetime(6) NOT NULL,
  `end_at` datetime(6) NOT NULL,
  `apply_start` datetime(6) DEFAULT NULL,
  `apply_end` datetime(6) NOT NULL,
  `week_start` date NOT NULL,
  `gender_cap` int NOT NULL,
  `intro` varchar(500) DEFAULT NULL,
  `status` varchar(10) NOT NULL DEFAULT 'DRAFT',
  `auto_key` varchar(50) DEFAULT NULL,
  `reg_member_no` bigint DEFAULT NULL,
  `reg_date` datetime(6) NOT NULL,
  `mod_date` datetime(6) NOT NULL,
  PRIMARY KEY (`meeting_id`),
  UNIQUE KEY `uk_meeting_auto_key` (`auto_key`),
  KEY `idx_meeting_status_apply_end` (`status`, `apply_end`),
  KEY `idx_meeting_week` (`week_start`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `meeting_school` (
  `meeting_id` bigint NOT NULL,
  `school_id` bigint NOT NULL,
  PRIMARY KEY (`meeting_id`, `school_id`),
  KEY `idx_meeting_school_school` (`school_id`),
  CONSTRAINT `fk_meeting_school_meeting` FOREIGN KEY (`meeting_id`) REFERENCES `meeting` (`meeting_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_meeting_school_school` FOREIGN KEY (`school_id`) REFERENCES `school` (`school_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

ALTER TABLE `school` ADD COLUMN `meeting_enabled` tinyint(1) NOT NULL DEFAULT 0;
