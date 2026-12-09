-- 가입 화면의 "우리 학교 추가 요청" (로그인 전이라 회원 없음, 2026-12-09: 학교 메일로만 가입)
-- member_no NULL = 가입 전 요청. FK·유니크(domain, member_no)는 그대로 (NULL은 유니크 비교 안 함, 처리 전 같은 도메인 1줄은 코드에서)
ALTER TABLE `school_domain_request` MODIFY `member_no` bigint NULL;
