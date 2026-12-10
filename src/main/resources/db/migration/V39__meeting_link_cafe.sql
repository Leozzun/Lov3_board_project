-- V39: 미팅 대표·오픈채팅 링크·카페·경고 (UNIV3 U5-3, 2026-12-10, SPEC 9-5·9-7·9-10)
-- school.google_place_id: 학교 위치 (관리자 학교 관리에서 이름으로 검색해 고름). place_id만 저장, 좌표·이름은 볼 때 조회 (Google 약관)
-- meeting_cafe: 모임별 추천 카페 place_id (승인할 때 Nearby Search 1회, 같은 학교·같은 주 모임은 같은 3곳). 이름·주소·사진은 저장하지 않음
-- meeting_match 추가 칸
--   open_chat_url: 대표가 올린 카카오 오픈채팅 링크 (https://open.kakao.com/ 만), link_date: 올린 시각 (올리면 status CONFIRMED)
--   cafe_place_id: 대표가 고른 카페 (추천 3곳 또는 카페 검색), place_id만
--   cancel_reason: LINK_MISSED(마감까지 링크 없음) / ...(U5-4: MEMBER_CANCELED 등), cancel_date
-- meeting_match_member.leader_ack_date: 대표가 대표 안내 창에서 "확인"을 누른 시각 (대표 행만)
-- meeting_warning: 미팅 경고. reason = LINK_MISSED(1회) / LATE_CANCEL(1회) / NO_SHOW(2회), U5-3은 LINK_MISSED만 쌓음
--   90일 안 경고 합이 3회 이상이면 30일 신청 제한 (적용·관리자 화면은 U5-4), canceled_date = 관리자가 잘못된 경고를 취소한 시각
ALTER TABLE `school`
  ADD COLUMN `google_place_id` varchar(255) DEFAULT NULL AFTER `meeting_enabled`;

CREATE TABLE `meeting_cafe` (
  `meeting_id` bigint NOT NULL,
  `sort_order` int NOT NULL,
  `google_place_id` varchar(255) NOT NULL,
  PRIMARY KEY (`meeting_id`, `sort_order`),
  CONSTRAINT `fk_meeting_cafe_meeting` FOREIGN KEY (`meeting_id`) REFERENCES `meeting` (`meeting_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

ALTER TABLE `meeting_match`
  ADD COLUMN `open_chat_url` varchar(255) DEFAULT NULL AFTER `link_deadline`,
  ADD COLUMN `link_date` datetime(6) DEFAULT NULL AFTER `open_chat_url`,
  ADD COLUMN `cafe_place_id` varchar(255) DEFAULT NULL AFTER `link_date`,
  ADD COLUMN `cancel_reason` varchar(20) DEFAULT NULL AFTER `cafe_place_id`,
  ADD COLUMN `cancel_date` datetime(6) DEFAULT NULL AFTER `cancel_reason`;

ALTER TABLE `meeting_match_member`
  ADD COLUMN `leader_ack_date` datetime(6) DEFAULT NULL AFTER `team`;

CREATE TABLE `meeting_warning` (
  `meeting_warning_id` bigint NOT NULL AUTO_INCREMENT,
  `member_no` bigint NOT NULL,
  `reason` varchar(20) NOT NULL,
  `count` int NOT NULL,
  `meeting_match_id` bigint DEFAULT NULL,
  `reg_date` datetime(6) NOT NULL,
  `canceled_date` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`meeting_warning_id`),
  UNIQUE KEY `uk_meeting_warning_member_match_reason` (`member_no`, `meeting_match_id`, `reason`),
  KEY `idx_meeting_warning_member_date` (`member_no`, `reg_date`),
  CONSTRAINT `fk_meeting_warning_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`),
  CONSTRAINT `fk_meeting_warning_match` FOREIGN KEY (`meeting_match_id`) REFERENCES `meeting_match` (`meeting_match_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
