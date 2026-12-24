package com.yavor.server.notification.internal.service;

import com.yavor.server.exception.custom.EmailDeliveryException;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class EmailServiceTests {

    private JavaMailSender mailSender;
    private EmailService emailService;
    private MimeMessage message;

    @BeforeEach
    void setUp() {
        mailSender = mock(JavaMailSender.class);
        emailService = new EmailService(mailSender, "sender@example.com");
        message = new MimeMessage(Session.getInstance(new Properties()));

        when(mailSender.createMimeMessage()).thenReturn(message);
    }

    @Test
    void sendsVerificationEmailWithCodeAndExpiration() throws Exception {
        emailService.sendVerificationEmail("user@example.com", "123456", 10);

        verify(mailSender).send(message);

        assertThat(message.getFrom()[0].toString()).isEqualTo("sender@example.com");
        assertThat(message.getRecipients(Message.RecipientType.TO)[0].toString()).isEqualTo("user@example.com");
        assertThat(message.getSubject()).isEqualTo("TMS - Verify your email");
        assertThat(message.getContent().toString())
                .contains("Verify your email address", "123456", "10 minutes")
                .doesNotContain("{{CODE}}", "{{EXPIRATION_MINUTES}}");
    }

    @Test
    void sendsPasswordResetEmailWithCodeAndExpiration() throws Exception {
        emailService.sendPasswordResetEmail("user@example.com", "654321", 10);

        verify(mailSender).send(message);

        assertThat(message.getRecipients(Message.RecipientType.TO)[0].toString()).isEqualTo("user@example.com");
        assertThat(message.getSubject()).isEqualTo("TMS - Reset your password");
        assertThat(message.getContent().toString())
                .contains("Reset your password", "654321", "10 minutes")
                .doesNotContain("{{CODE}}", "{{EXPIRATION_MINUTES}}");
    }

    @Test
    void sendsTeamInvitationEmailWithEscapedContentAndLink() throws Exception {
        emailService.sendTeamInvitationEmail(
                "user@example.com", "Team <Project>", "Test & User", "http://localhost:5173/invitations?token=example", 7
        );

        verify(mailSender).send(message);

        assertThat(message.getRecipients(Message.RecipientType.TO)[0].toString()).isEqualTo("user@example.com");
        assertThat(message.getSubject()).isEqualTo("TMS - Team invitation");
        assertThat(message.getContent().toString())
                .contains("Team &lt;Project&gt;", "Test &amp; User", "http://localhost:5173/invitations?token=example", "7 days")
                .doesNotContain("{{TEAM_NAME}}", "{{INVITER_NAME}}", "{{INVITATION_LINK}}", "{{EXPIRATION_DAYS}}");
    }

    @Test
    void throwsServiceUnavailableWhenEmailDeliveryFails() {
        MailSendException mailException = new MailSendException("SMTP unavailable");
        doThrow(mailException).when(mailSender).send(message);

        EmailDeliveryException exception = assertThrows(
                EmailDeliveryException.class,
                () -> emailService.sendVerificationEmail("user@example.com", "123456", 10)
        );

        assertThat(exception.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(exception.getCause()).isSameAs(mailException);
    }
}
