-- V6: 탈퇴 익명화 (3-4)
-- 1. 탈퇴 시각
-- 2. 가입 차단 이메일: 이용 정지 상태에서 탈퇴(관리자 강제 탈퇴)한 회원의 이메일 해시
--    (만 19세 미만 정지 회원이 탈퇴 후 같은 이메일로 생년월일만 바꿔 재가입하는 것 방지)
--    이메일 원문은 저장하지 않고 SHA-256(소문자·공백 제거한 이메일)만 저장

ALTER TABLE `member`
  ADD COLUMN `withdraw_date` datetime(6) DEFAULT NULL;

CREATE TABLE `blocked_email` (
  `blocked_email_id` bigint NOT NULL AUTO_INCREMENT,
  `email_hash` varchar(64) NOT NULL,
  `block_reason` varchar(50) NOT NULL,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`blocked_email_id`),
  UNIQUE KEY `uk_blocked_email_hash` (`email_hash`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
