-- V28: 게시판 종류 + 학교 + 익명 + 삭제 상태 (UNIV3 U3-1, 2026-12-09)
-- board_type: FREE(자유) / SECRET(비밀, 항상 익명) / INFO(정보) / MEETING_REVIEW(과팅 후기)
-- school_id: 우리 학교 게시판이면 학교, NULL이면 전체 게시판(자유만). 기존 글은 전체 자유로
-- status: ACTIVE / HIDDEN(신고 자동 숨김, U3-4) / DELETED(본인·관리자 삭제, delete_date 기준 30일 뒤 완전 삭제)
-- 장소 연결(place_id)은 U1에서 끊었고 여기서 삭제 (FK 이름은 V1 baseline 그대로)
ALTER TABLE `board`
  DROP FOREIGN KEY `FKd1vst92ujsp42m7ocm6970qi9`,
  DROP INDEX `FKd1vst92ujsp42m7ocm6970qi9`,
  DROP COLUMN `place_id`,
  ADD COLUMN `board_type` varchar(20) NOT NULL DEFAULT 'FREE',
  ADD COLUMN `school_id` bigint DEFAULT NULL,
  ADD COLUMN `anonymous` tinyint(1) NOT NULL DEFAULT 0,
  ADD COLUMN `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  ADD COLUMN `delete_date` datetime(6) DEFAULT NULL,
  ADD KEY `idx_board_list` (`school_id`, `board_type`, `status`, `board_id`),
  ADD KEY `idx_board_delete` (`status`, `delete_date`),
  ADD CONSTRAINT `fk_board_school` FOREIGN KEY (`school_id`) REFERENCES `school` (`school_id`);
