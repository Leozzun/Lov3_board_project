package web.mvc.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import web.mvc.service.EmailSender;

// 로컬 개발용: 메일을 보내지 않고 내용을 로그로 출력 (인증 코드를 로그에서 확인)
@Slf4j
@Component
@Profile("dev")
public class LogEmailSender implements EmailSender {

    @Override
    public void send(String to, String subject, String text, String html) {
        log.info("[DEV 메일] to={} subject={}\n{}", to, subject, text);
    }
}
