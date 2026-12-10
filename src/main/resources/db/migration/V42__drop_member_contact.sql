-- V42: 개인 연락처 기능 삭제 (UNIV3 U5-5, 2026-12-10, SPEC 9-5)
-- 미팅은 대표가 만든 카카오 오픈채팅방으로 만나므로(U5-3) 회원별 카카오톡·인스타그램 ID 저장(V11 member_contact)을 없앰
-- member_contact를 참조하는 표는 없음 (member_contact → member FK만 있음, 표와 함께 사라짐)
-- 운영 적용 전 반드시 member_contact 덤프 백업 (DEPLOY_ENV 28장). 글·프로필의 연락처 유도 차단(ContactPatternChecker)은 별개 기능이라 그대로
DROP TABLE `member_contact`;
