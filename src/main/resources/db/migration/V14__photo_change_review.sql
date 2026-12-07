-- V14: 본인확인 회원의 대표 사진 변경 확인 (5단계 정책 변경)
-- 배지가 있는 회원의 대표 사진이 승인 때 없던 사진으로 바뀌면 배지는 유지하고 관리자 확인 대기열에 올림
--   같은 사람 → APPROVED (새 사진 키를 member.verified_photo_keys에 추가)
--   다른 사람 → REJECTED + 사유 (배지 해제)
--   확인 전에 대표 사진이 다시 바뀌거나 탈퇴하면 CANCELED

CREATE TABLE `photo_change_review` (
  `review_id` bigint NOT NULL AUTO_INCREMENT,
  `member_no` bigint NOT NULL,
  `new_photo_key` varchar(255) NOT NULL,
  `status` varchar(20) NOT NULL,
  `reject_reason` varchar(30) DEFAULT NULL,
  `request_date` datetime(6) NOT NULL,
  `review_date` datetime(6) DEFAULT NULL,
  `reviewer_no` bigint DEFAULT NULL,
  PRIMARY KEY (`review_id`),
  KEY `idx_photo_change_review_member` (`member_no`, `review_id`),
  KEY `idx_photo_change_review_status` (`status`, `request_date`),
  CONSTRAINT `fk_photo_change_review_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE,
  CONSTRAINT `fk_photo_change_review_reviewer` FOREIGN KEY (`reviewer_no`) REFERENCES `member` (`member_no`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
