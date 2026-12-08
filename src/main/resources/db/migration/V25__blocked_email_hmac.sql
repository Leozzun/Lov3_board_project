-- V25: 가입 차단 목록 해시를 HMAC-SHA256(EmailHasher, EMAIL_HASH_KEY)로 (UNIV3 U2, 2026-12-09)
-- 용도 이름을 해시 앞에 붙여서(blocked-email: / school-email:) 같은 메일이라도 용도별로 해시가 달라짐 → V23의 hash_type 구분은 필요 없어서 되돌림
-- 예전 키 없는 SHA-256 행은 HMAC과 맞지 않으므로 삭제 (운영 0줄, 2026-12-09 사용자 확인)
DELETE FROM `blocked_email`;
ALTER TABLE `blocked_email`
  DROP INDEX `uk_blocked_email_type_hash`,
  DROP COLUMN `hash_type`,
  ADD UNIQUE KEY `uk_blocked_email_hash` (`email_hash`);
