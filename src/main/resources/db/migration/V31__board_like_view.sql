-- V31: 공감(글·댓글) + 조회수 하루 1번 (UNIV3 U3-3, 2026-12-09)
-- 공감: 한 사람 한 번 (유니크 키), 공감 수는 board.like_count / board_comment.like_count에 바로 반영
-- 조회: 같은 회원·같은 글·같은 날 1줄. 오늘 이전 기록은 매일 04:30에 삭제 (하루치만 남음)
-- 글·댓글이 완전 삭제되면 공감·조회 기록도 같이 삭제 (ON DELETE CASCADE)
ALTER TABLE `board` ADD COLUMN `like_count` int NOT NULL DEFAULT 0;
ALTER TABLE `board_comment` ADD COLUMN `like_count` int NOT NULL DEFAULT 0;

CREATE TABLE `board_like` (
  `board_like_id` bigint NOT NULL AUTO_INCREMENT,
  `board_id` bigint NOT NULL,
  `member_no` bigint NOT NULL,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`board_like_id`),
  UNIQUE KEY `uk_board_like` (`board_id`, `member_no`),
  KEY `idx_board_like_member` (`member_no`),
  CONSTRAINT `fk_board_like_board` FOREIGN KEY (`board_id`) REFERENCES `board` (`board_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_board_like_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `board_comment_like` (
  `board_comment_like_id` bigint NOT NULL AUTO_INCREMENT,
  `board_comment_id` bigint NOT NULL,
  `member_no` bigint NOT NULL,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`board_comment_like_id`),
  UNIQUE KEY `uk_board_comment_like` (`board_comment_id`, `member_no`),
  KEY `idx_board_comment_like_member` (`member_no`),
  CONSTRAINT `fk_board_comment_like_comment` FOREIGN KEY (`board_comment_id`) REFERENCES `board_comment` (`board_comment_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_board_comment_like_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `board_view` (
  `board_view_id` bigint NOT NULL AUTO_INCREMENT,
  `board_id` bigint NOT NULL,
  `member_no` bigint NOT NULL,
  `view_date` date NOT NULL,
  PRIMARY KEY (`board_view_id`),
  UNIQUE KEY `uk_board_view` (`board_id`, `member_no`, `view_date`),
  KEY `idx_board_view_date` (`view_date`),
  CONSTRAINT `fk_board_view_board` FOREIGN KEY (`board_id`) REFERENCES `board` (`board_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_board_view_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
