package com.yavor.server.notification.internal.service;

import com.yavor.server.exception.custom.EmailDeliveryException;
import com.yavor.server.notification.api.NotificationApi;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@Service
public class EmailService implements NotificationApi {

    private final JavaMailSender mailSender;
    private final String sender;

    public EmailService(JavaMailSender mailSender, @Value("${spring.mail.username}") String sender) {
        this.mailSender = mailSender;
        this.sender = sender;
    }

    @Override
    public void sendVerificationEmail(String recipient, String code, long expirationMinutes) {
        sendCodeEmail(
                recipient,
                code,
                expirationMinutes,
                "TMS - Verify your email",
                "templates/email-verification.html"
        );
    }

    @Override
    public void sendPasswordResetEmail(String recipient, String code, long expirationMinutes) {
        sendCodeEmail(
                recipient,
                code,
                expirationMinutes,
                "TMS - Reset your password",
                "templates/password-reset.html"
        );
    }

    @Override
    public void sendTeamInvitationEmail(String recipient, String teamName, String inviterName, String invitationLink, long expirationDays) {
        String content = loadTemplate("templates/team-invitation.html")
                .replace("{{TEAM_NAME}}", HtmlUtils.htmlEscape(teamName))
                .replace("{{INVITER_NAME}}", HtmlUtils.htmlEscape(inviterName))
                .replace("{{INVITATION_LINK}}", HtmlUtils.htmlEscape(invitationLink))
                .replace("{{EXPIRATION_DAYS}}", String.valueOf(expirationDays));

        sendHtmlEmail(recipient, "TMS - Team invitation", content);
    }

    private void sendCodeEmail(String recipient,String code,long expirationMinutes,String subject,String templatePath) {
        String content = loadTemplate(templatePath)
                .replace("{{CODE}}", HtmlUtils.htmlEscape(code))
                .replace("{{EXPIRATION_MINUTES}}", String.valueOf(expirationMinutes));

        sendHtmlEmail(recipient, subject, content);
    }

    private void sendHtmlEmail(String recipient, String subject, String content) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());

            helper.setFrom(sender);
            helper.setTo(recipient);
            helper.setSubject(subject);
            helper.setText(content, true);

            mailSender.send(message);
        } catch (MessagingException | MailException exception) {
            throw new EmailDeliveryException("Unable to send email. Please try again later.", exception);
        }
    }

    private String loadTemplate(String path) {
        ClassPathResource resource = new ClassPathResource(path);

        try (InputStream inputStream = resource.getInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new EmailDeliveryException("Unable to send email. Please try again later.", exception);
        }
    }
}
