package web.mvc.service;

import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import web.mvc.service.impl.SmtpEmailSender;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

// 운영용 메일 발송 구현체: 보내는 사람 이름 UNIV3, 텍스트 + HTML 멀티파트 (실제 SMTP 없이)
class SmtpEmailSenderTest {

    @Test
    void 보내는_사람은_UNIV3_이름의_메일_계정이고_텍스트와_HTML을_함께_보낸다() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        given(mailSender.createMimeMessage()).willReturn(new MimeMessage(Session.getInstance(new Properties())));
        SmtpEmailSender sender = new SmtpEmailSender(mailSender);
        ReflectionTestUtils.setField(sender, "from", "lov3.mail@gmail.com");

        sender.send("user@example.com", "[UNIV3] 회원가입 이메일 인증 코드", "텍스트 본문 123456", "<p>HTML 본문 123456</p>");

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage message = captor.getValue();
        message.saveChanges();

        InternetAddress from = (InternetAddress) message.getFrom()[0];
        assertThat(from.getAddress()).isEqualTo("lov3.mail@gmail.com");
        assertThat(from.getPersonal()).isEqualTo("UNIV3");
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("user@example.com");
        assertThat(message.getSubject()).isEqualTo("[UNIV3] 회원가입 이메일 인증 코드");

        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        message.writeTo(raw);
        String mime = raw.toString(StandardCharsets.UTF_8);
        assertThat(mime).contains("multipart/alternative").contains("text/plain").contains("text/html");
    }
}
