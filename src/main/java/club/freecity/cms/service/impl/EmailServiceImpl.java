package club.freecity.cms.service.impl;

import club.freecity.cms.service.EmailService;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService {

    /**
     * 邮件为可选能力：未配置 spring.mail.host 时 Spring 不会创建 JavaMailSender，
     * 这里用 ObjectProvider 容忍缺失，保证本地开发不配邮箱也能正常启动。
     */
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    @Value("${spring.mail.username:}")
    private String from;

    @Async
    @Override
    public void sendSimpleMail(String to, String subject, String content) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || from.isBlank()) {
            log.warn("邮件未配置（缺少 spring.mail.host/username），跳过发送: {}", subject);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(content);
            mailSender.send(message);
            log.info("邮件已发送至: {}", to);
        } catch (Exception e) {
            log.error("发送简单邮件失败", e);
        }
    }

    @Async
    @Override
    public void sendHtmlMail(String to, String subject, String content) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || from.isBlank()) {
            log.warn("邮件未配置（缺少 spring.mail.host/username），跳过发送: {}", subject);
            return;
        }
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true);
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(content, true);
            mailSender.send(message);
            log.info("HTML 邮件已发送至: {}", to);
        } catch (MessagingException e) {
            log.error("发送 HTML 邮件失败", e);
        }
    }
}
