package web.mvc.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import web.mvc.service.impl.SmtpEmailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

// 운영용 메일 발송 구현체가 보내는 사람·받는 사람·제목·본문을 제대로 채우는지 (실제 SMTP 없이)
class SmtpEmailSenderTest {

    @Test
    void 보내는_사람은_메일_계정이고_나머지는_그대로() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        SmtpEmailSender sender = new SmtpEmailSender(mailSender);
        ReflectionTestUtils.setField(sender, "from", "lov3.mail@gmail.com");

        sender.send("user@example.com", "[LOV3] 이메일 인증 코드", "본문");

        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        assertThat(message.getValue().getFrom()).isEqualTo("lov3.mail@gmail.com");
        assertThat(message.getValue().getTo()).containsExactly("user@example.com");
        assertThat(message.getValue().getSubject()).isEqualTo("[LOV3] 이메일 인증 코드");
        assertThat(message.getValue().getText()).isEqualTo("본문");
    }
}
