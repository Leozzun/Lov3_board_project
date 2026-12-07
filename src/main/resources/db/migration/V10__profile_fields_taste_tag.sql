-- V10: 프로필 항목 확장 (4-2)
-- member: 한 줄 메시지(공개, 40자), 원하는 데이트(본인만, 200자), 자기소개 300 → 500자 (늘리기만 하므로 기존 값 영향 없음)
-- taste_tag: 취향 태그 목록 (관리자가 추가·이름 변경·숨김·순서 변경, 삭제 대신 숨김 → 이미 고른 회원 데이터는 유지)
-- member_taste_tag: 회원이 고른 태그 최대 5개. 순수 연결 테이블이라 회원이 지워지면 함께 삭제(ON DELETE CASCADE)

ALTER TABLE `member`
  ADD COLUMN `headline` varchar(40) DEFAULT NULL,
  ADD COLUMN `wanted_date` varchar(200) DEFAULT NULL,
  MODIFY COLUMN `introduce` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci DEFAULT NULL;

CREATE TABLE `taste_tag` (
  `tag_id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(20) NOT NULL,
  `sort_order` int NOT NULL,
  `active` bit(1) NOT NULL DEFAULT b'1',
  PRIMARY KEY (`tag_id`),
  UNIQUE KEY `uk_taste_tag_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `member_taste_tag` (
  `member_taste_tag_id` bigint NOT NULL AUTO_INCREMENT,
  `member_no` bigint NOT NULL,
  `tag_id` bigint NOT NULL,
  PRIMARY KEY (`member_taste_tag_id`),
  UNIQUE KEY `uk_member_taste_tag` (`member_no`, `tag_id`),
  KEY `idx_member_taste_tag_tag` (`tag_id`),
  CONSTRAINT `fk_member_taste_tag_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE,
  CONSTRAINT `fk_member_taste_tag_tag` FOREIGN KEY (`tag_id`) REFERENCES `taste_tag` (`tag_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

INSERT INTO `taste_tag` (`name`, `sort_order`) VALUES
  ('카페', 1), ('맛집', 2), ('전시', 3), ('공연', 4), ('산책', 5), ('한강', 6),
  ('등산', 7), ('운동', 8), ('영화', 9), ('독서', 10), ('사진', 11), ('드라이브', 12),
  ('여행', 13), ('보드게임', 14), ('술 한잔', 15), ('술 안 마심', 16), ('조용한 곳', 17), ('액티비티', 18);
