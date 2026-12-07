-- V11: 연락처 (4-3)
-- member_contact: 회원과 1:1. 카카오톡 ID·인스타그램 ID는 AES-256-GCM 암호문("v1:" + base64(IV + 암호문))
--   reveal_type: 둘 다 입력했을 때 기본으로 공개할 연락처 (KAKAO / INSTAGRAM). 실제 공개는 5·6장에서 확인 후
--   연락처를 모두 지우면 행 삭제. 회원이 지워지면 함께 삭제(ON DELETE CASCADE)

CREATE TABLE `member_contact` (
  `member_no` bigint NOT NULL,
  `kakao_id` varchar(255) DEFAULT NULL,
  `instagram_id` varchar(255) DEFAULT NULL,
  `reveal_type` varchar(20) NOT NULL,
  `update_date` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`member_no`),
  CONSTRAINT `fk_member_contact_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
