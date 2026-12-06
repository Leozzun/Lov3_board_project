-- V9: 회원 사진 최대 6장 (4-4)
-- sort_order 0 = 대표 사진(프로필 사진). 회원이 지워지면 함께 삭제(ON DELETE CASCADE)
-- 기존 member.profile_img를 대표 사진으로 옮김. profile_img 컬럼은 더 쓰지 않고 4단계 마지막에 삭제

CREATE TABLE `member_photo` (
  `photo_id` bigint NOT NULL AUTO_INCREMENT,
  `member_no` bigint NOT NULL,
  `image_key` varchar(255) NOT NULL,
  `sort_order` int NOT NULL,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`photo_id`),
  KEY `idx_member_photo_member` (`member_no`, `sort_order`),
  KEY `idx_member_photo_key` (`image_key`),
  CONSTRAINT `fk_member_photo_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

INSERT INTO `member_photo` (`member_no`, `image_key`, `sort_order`, `reg_date`)
SELECT `member_no`, `profile_img`, 0, NOW(6)
FROM `member`
WHERE `profile_img` IS NOT NULL AND `profile_img` <> '';
