-- V44: 시간표 공유 + 과목 검색 (UNIV3 U4-6, 2026-12-17, SPEC 7-6)
-- 공유 내용을 따로 복사해 두지 않음: 학기 행에 "공유 중" 표시만 붙이고 목록은 원본을 읽음
--   → 공유 끄기·시간표 삭제·탈퇴 때 사용 인원이 저절로 줄어듦
-- timetable_semester
--   member_no: NULL = 관리자가 등록한 학과 시간표 (회원 것은 항상 값이 있음)
--   share_school_id·share_department(화면용)·share_department_key(비교값, DepartmentKey)·share_hash(TimetableShareHash): 공유 중일 때만, 아니면 NULL
--   share_hidden_date: 관리자·신고로 숨긴 시각 (내용을 고쳐도 유지), share_title: 관리자 등록분 제목 ("1학년 A반")
--   chk: 회원 행은 제목 없음, 관리자 행은 제목·학교·학과 필수
--   uk_timetable_semester_admin: 같은 제목 중복 등록 막기 (회원 행은 제목이 NULL이라 안 걸림)
-- timetable_share_setting: 회원당 1줄, 없으면 아직 안 물어봄
-- timetable_share_report: 공유 시간표 신고 (회원·학기마다 1번, 1년 뒤 삭제)
ALTER TABLE `timetable_semester`
  MODIFY COLUMN `member_no` bigint DEFAULT NULL,
  ADD COLUMN `share_school_id` bigint DEFAULT NULL,
  ADD COLUMN `share_department` varchar(30) DEFAULT NULL,
  ADD COLUMN `share_department_key` varchar(60) DEFAULT NULL,
  ADD COLUMN `share_hash` char(64) DEFAULT NULL,
  ADD COLUMN `share_hidden_date` datetime(6) DEFAULT NULL,
  ADD COLUMN `share_title` varchar(30) DEFAULT NULL,
  ADD KEY `idx_timetable_semester_share` (`share_school_id`, `year`, `term`, `share_department_key`, `share_hash`),
  ADD UNIQUE KEY `uk_timetable_semester_admin` (`share_school_id`, `year`, `term`, `share_department_key`, `share_title`),
  ADD CONSTRAINT `fk_timetable_semester_share_school` FOREIGN KEY (`share_school_id`) REFERENCES `school` (`school_id`),
  ADD CONSTRAINT `chk_timetable_semester_owner` CHECK (
    (`member_no` IS NOT NULL AND `share_title` IS NULL)
    OR (`member_no` IS NULL AND `share_title` IS NOT NULL AND `share_school_id` IS NOT NULL AND `share_department_key` IS NOT NULL));

CREATE TABLE `timetable_share_setting` (
  `member_no` bigint NOT NULL,
  `shared` tinyint(1) NOT NULL,
  `mod_date` datetime(6) NOT NULL,
  PRIMARY KEY (`member_no`),
  CONSTRAINT `fk_timetable_share_setting_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `timetable_share_report` (
  `timetable_semester_id` bigint NOT NULL,
  `member_no` bigint NOT NULL,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`timetable_semester_id`, `member_no`),
  KEY `idx_timetable_share_report_member` (`member_no`),
  KEY `idx_timetable_share_report_reg_date` (`reg_date`),
  CONSTRAINT `fk_timetable_share_report_semester` FOREIGN KEY (`timetable_semester_id`) REFERENCES `timetable_semester` (`timetable_semester_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_timetable_share_report_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
