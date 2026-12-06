-- V4: 가입 입력 확장 (3-2)
-- 1. 생년월일 (기존 회원은 NULL → 다음 로그인 때 입력, 3-3)
-- 2. 닉네임(name) 중복 불가 (2026-12-06 운영·로컬 모두 중복 0명 확인 후 적용)
-- 3. 이메일 인증 후 발급하는 일회용 가입 토큰 (해시만 저장, 사용 시각 기록)
-- 4. 약관 동의 기록 (종류·버전·동의 시각)

ALTER TABLE `member`
  ADD COLUMN `birth_date` date DEFAULT NULL,
  ADD CONSTRAINT `uk_member_name` UNIQUE (`name`);

ALTER TABLE `email_verification`
  ADD COLUMN `signup_token_hash` varchar(64) DEFAULT NULL,
  ADD COLUMN `token_used_date` datetime(6) DEFAULT NULL,
  ADD CONSTRAINT `uk_email_verification_signup_token` UNIQUE (`signup_token_hash`);

CREATE TABLE `member_agreement` (
  `agreement_id` bigint NOT NULL AUTO_INCREMENT,
  `member_no` bigint NOT NULL,
  `agreement_type` varchar(30) NOT NULL,
  `agreement_version` varchar(20) NOT NULL,
  `agree_date` datetime(6) NOT NULL,
  PRIMARY KEY (`agreement_id`),
  KEY `idx_member_agreement_member` (`member_no`),
  CONSTRAINT `fk_member_agreement_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
