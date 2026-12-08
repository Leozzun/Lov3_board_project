-- V29: 댓글·답글 + 익명 번호 (UNIV3 U3-2, 2026-12-09)
-- 답글은 1단계: parent_board_comment_id는 항상 최상위 댓글 (답글에 답하면 같은 댓글 아래)
-- status: ACTIVE / HIDDEN(신고 자동 숨김, U3-4) / DELETED(본인·관리자 삭제, 30일 보관 뒤 완전 삭제. 답글이 남아 있으면 내용만 비우고 "삭제된 댓글" 자리로)
-- 글이 완전 삭제되면 댓글·익명 번호도 같이 삭제 (ON DELETE CASCADE)
CREATE TABLE `board_comment` (
  `board_comment_id` bigint NOT NULL AUTO_INCREMENT,
  `board_id` bigint NOT NULL,
  `member_no` bigint NOT NULL,
  `parent_board_comment_id` bigint DEFAULT NULL,
  `content` varchar(1000) NOT NULL,
  `anonymous` tinyint(1) NOT NULL DEFAULT 0,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `reg_date` datetime(6) NOT NULL,
  `delete_date` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`board_comment_id`),
  KEY `idx_board_comment_board` (`board_id`, `board_comment_id`),
  KEY `idx_board_comment_member` (`member_no`),
  KEY `idx_board_comment_delete` (`status`, `delete_date`),
  CONSTRAINT `fk_board_comment_board` FOREIGN KEY (`board_id`) REFERENCES `board` (`board_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_board_comment_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`),
  CONSTRAINT `fk_board_comment_parent` FOREIGN KEY (`parent_board_comment_id`) REFERENCES `board_comment` (`board_comment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- 같은 글 안의 익명 번호 (익명1·익명2…, 한 번 받으면 그 글에서는 고정). 글쓴이는 번호 없이 "글쓴이"
CREATE TABLE `board_anonymous` (
  `board_anonymous_id` bigint NOT NULL AUTO_INCREMENT,
  `board_id` bigint NOT NULL,
  `member_no` bigint NOT NULL,
  `anonymous_no` int NOT NULL,
  PRIMARY KEY (`board_anonymous_id`),
  UNIQUE KEY `uk_board_anonymous_member` (`board_id`, `member_no`),
  UNIQUE KEY `uk_board_anonymous_no` (`board_id`, `anonymous_no`),
  CONSTRAINT `fk_board_anonymous_board` FOREIGN KEY (`board_id`) REFERENCES `board` (`board_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_board_anonymous_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- 글 목록에 댓글 수 (보이는 댓글만)
ALTER TABLE `board` ADD COLUMN `comment_count` int NOT NULL DEFAULT 0;
