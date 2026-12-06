package web.mvc.service;

// 메일 발송 (구현체를 바꿔서 Gmail SMTP → SES 등으로 교체 가능)
// - 운영: SmtpEmailSender (JavaMailSender, spring.mail.* 설정)
// - 로컬(dev): LogEmailSender (메일 대신 로그 출력)
public interface EmailSender {

    // text: 일반 텍스트 본문, html: HTML 본문 (둘 다 담아 보냄 → 메일 앱이 보여줄 수 있는 쪽을 선택)
    void send(String to, String subject, String text, String html);
}
