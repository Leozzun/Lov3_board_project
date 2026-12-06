-- V5: 회원 상태 (3-3)
-- status: ACTIVE(정상) / SUSPENDED(이용 정지) / WITHDRAWN(탈퇴, 처리 방식은 3-4)
-- status_reason: 정지 이유 (UNDER_AGE = 만 19세 미만, ADMIN = 관리자 처리 등)
-- 기존 회원은 모두 ACTIVE

ALTER TABLE `member`
  ADD COLUMN `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  ADD COLUMN `status_reason` varchar(50) DEFAULT NULL;
