-- V3: 가입 이메일 인증 코드
-- 코드 원문은 저장하지 않고 SHA-256(email:code) 해시만 저장
-- 발송 제한(이메일·IP별 횟수) 조회를 위해 (email, reg_date), (request_ip, reg_date) 인덱스

CREATE TABLE `email_verification` (
  `verification_id` bigint NOT NULL AUTO_INCREMENT,
  `email` varchar(50) NOT NULL,
  `code_hash` varchar(64) NOT NULL,
  `request_ip` varchar(45) NOT NULL,
  `attempt_count` int NOT NULL DEFAULT 0,
  `expire_date` datetime(6) NOT NULL,
  `verified_date` datetime(6) DEFAULT NULL,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`verification_id`),
  KEY `idx_email_verification_email_reg` (`email`, `reg_date`),
  KEY `idx_email_verification_ip_reg` (`request_ip`, `reg_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
