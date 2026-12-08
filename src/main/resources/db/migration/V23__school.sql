-- V23: 학교 인증 (UNIV3 U2, 2026-12-09)
-- school: 학교 + 학교 지역(region 재사용). 지우지 않고 active=0으로 "사용 안 함"
-- school_domain: 학교당 여러 도메인. 메일 @ 뒷부분과 정확히 일치할 때만 인정, include_subdomains=1이면 하위 도메인도
-- member: 인증한 학교, 학교를 바꾼(처음 인증한) 시각, 학교 메일 HMAC-SHA256 해시(원문 저장 안 함, 같은 메일 중복 인증 방지), 학과(선택)
-- email_verification: 가입(SIGNUP)과 학교 인증(SCHOOL) 코드를 같은 표에서 구분 (학교 인증은 회원 번호도)
-- blocked_email: 해시 종류 구분 (기존 가입 이메일 SHA-256 / 학교 메일 HMAC). 같은 종류 안에서만 유니크

CREATE TABLE `school` (
  `school_id` bigint NOT NULL AUTO_INCREMENT,
  `school_name` varchar(50) NOT NULL,
  `region_id` bigint NOT NULL,
  `active` tinyint(1) NOT NULL DEFAULT 1,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`school_id`),
  UNIQUE KEY `uk_school_name` (`school_name`),
  KEY `idx_school_region` (`region_id`),
  CONSTRAINT `fk_school_region` FOREIGN KEY (`region_id`) REFERENCES `region` (`region_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `school_domain` (
  `school_domain_id` bigint NOT NULL AUTO_INCREMENT,
  `school_id` bigint NOT NULL,
  `domain` varchar(100) NOT NULL,
  `include_subdomains` tinyint(1) NOT NULL DEFAULT 0,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`school_domain_id`),
  UNIQUE KEY `uk_school_domain` (`domain`),
  KEY `idx_school_domain_school` (`school_id`),
  CONSTRAINT `fk_school_domain_school` FOREIGN KEY (`school_id`) REFERENCES `school` (`school_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

ALTER TABLE `member`
  ADD COLUMN `school_id` bigint NULL,
  ADD COLUMN `school_verified_date` datetime(6) NULL,
  ADD COLUMN `school_email_hash` varchar(64) NULL,
  ADD COLUMN `department` varchar(30) NULL,
  ADD UNIQUE KEY `uk_member_school_email_hash` (`school_email_hash`),
  ADD KEY `idx_member_school` (`school_id`),
  ADD CONSTRAINT `fk_member_school` FOREIGN KEY (`school_id`) REFERENCES `school` (`school_id`);

ALTER TABLE `email_verification`
  ADD COLUMN `purpose` varchar(20) NOT NULL DEFAULT 'SIGNUP',
  ADD COLUMN `member_no` bigint NULL,
  ADD KEY `idx_email_verification_member_reg` (`member_no`, `reg_date`);

ALTER TABLE `blocked_email`
  ADD COLUMN `hash_type` varchar(20) NOT NULL DEFAULT 'EMAIL_SHA256',
  DROP INDEX `uk_blocked_email_hash`,
  ADD UNIQUE KEY `uk_blocked_email_type_hash` (`hash_type`, `email_hash`);
