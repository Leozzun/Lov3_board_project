-- V13: 본인확인 배지 (5단계)
-- member.verified_date: 배지 승인 시각 (null = 배지 없음)
-- member.verified_photo_keys: 승인 시점의 사진 키 목록(쉼표 구분). 대표 사진이 이 목록에 있던 사진으로 바뀌면 배지 유지, 새 사진이 대표가 되면 해제
-- identity_verification: 신청 기록. 셀카는 검수·만료·취소되면 S3에서 지우고 selfie_key를 비움 (결과·시각·처리 관리자만 남김)
--   status: REQUESTED(포즈 받음, 30분) → SUBMITTED(셀카 올림, 최대 7일) → APPROVED / REJECTED, 그 밖에 EXPIRED / CANCELED

ALTER TABLE `member`
  ADD COLUMN `verified_date` datetime(6) DEFAULT NULL,
  ADD COLUMN `verified_photo_keys` varchar(2000) DEFAULT NULL;

CREATE TABLE `identity_verification` (
  `verification_id` bigint NOT NULL AUTO_INCREMENT,
  `member_no` bigint NOT NULL,
  `pose_code` varchar(30) NOT NULL,
  `selfie_key` varchar(255) DEFAULT NULL,
  `main_photo_key` varchar(255) DEFAULT NULL,
  `status` varchar(20) NOT NULL,
  `reject_reason` varchar(30) DEFAULT NULL,
  `request_date` datetime(6) NOT NULL,
  `submit_date` datetime(6) DEFAULT NULL,
  `review_date` datetime(6) DEFAULT NULL,
  `reviewer_no` bigint DEFAULT NULL,
  PRIMARY KEY (`verification_id`),
  KEY `idx_identity_verification_member` (`member_no`, `verification_id`),
  KEY `idx_identity_verification_status` (`status`, `submit_date`),
  CONSTRAINT `fk_identity_verification_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE,
  CONSTRAINT `fk_identity_verification_reviewer` FOREIGN KEY (`reviewer_no`) REFERENCES `member` (`member_no`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
