-- V30: 답글 FK에 ON DELETE CASCADE (UNIV3 U3-2, 2026-12-09)
-- V29에서는 답글 → 원 댓글 FK에 삭제 규칙이 없어서, 글을 완전 삭제할 때(board → board_comment CASCADE) 원 댓글이 답글보다 먼저 지워지면 막힘
-- V29는 로컬 DB에 이미 적용돼서 고치지 않고 여기서 FK만 다시 만듦. 앱은 답글이 있는 댓글을 따로 지우지 않음(내용만 비움)
-- 같은 이름의 FK는 ALTER 한 번에 지우고 다시 만들 수 없어서(MySQL 1826) 두 문장으로
ALTER TABLE `board_comment` DROP FOREIGN KEY `fk_board_comment_parent`;
ALTER TABLE `board_comment`
  ADD CONSTRAINT `fk_board_comment_parent` FOREIGN KEY (`parent_board_comment_id`) REFERENCES `board_comment` (`board_comment_id`) ON DELETE CASCADE;
