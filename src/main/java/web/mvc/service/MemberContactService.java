package web.mvc.service;

import web.mvc.dto.contact.ContactReqDto;
import web.mvc.dto.contact.ContactResDto;

public interface MemberContactService {

    // 내 연락처 (없으면 모든 값 null)
    ContactResDto getMyContact(Long memberNo);

    // 보낸 항목만 수정. 모두 지우면 행 삭제
    ContactResDto updateMyContact(Long memberNo, ContactReqDto dto);
}
