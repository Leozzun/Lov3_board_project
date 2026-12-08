package web.mvc.service.impl;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import web.mvc.service.EmailSender;

import java.io.UnsupportedEncodingException;

// 실제 메일 발송 (dev 프로필 제외). 서버 설정은 application-prod.properties의 spring.mail.*
// 보내는 사람: "UNIV3 <메일 계정>", 본문: 텍스트 + HTML (multipart/alternative)
@Component
@Profile("!dev")
@RequiredArgsConstructor
public class SmtpEmailSender implements EmailSender {

    private static final String SENDER_NAME = "UNIV3";

    private final JavaMailSender mailSender;

    // Gmail은 보내는 주소가 로그인 계정과 같아야 함 (이름만 UNIV3로 표시)
    @Value("${spring.mail.username}")
    private String from;

    @Override
    public void send(String to, String subject, String text, String html) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(new InternetAddress(from, SENDER_NAME, "UTF-8"));
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(text, html);
            mailSender.send(message);
        } catch (MessagingException | UnsupportedEncodingException e) {
            // 서비스에서 MailException으로 한 번에 처리하도록 변환
            throw new MailPreparationException("메일 작성 실패", e);
        }
    }
}
