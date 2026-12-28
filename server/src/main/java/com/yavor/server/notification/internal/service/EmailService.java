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
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Service
public class EmailService implements NotificationApi {

    private static final DateTimeFormatter DEADLINE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm 'UTC'", Locale.ENGLISH)
            .withZone(ZoneOffset.UTC);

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

    @Override
    public void sendTaskAssignmentEmail(String recipient, String teamName, String taskTitle, Instant dueAt, String tasksLink) {
        sendTaskEmail(recipient, teamName, taskTitle, dueAt, tasksLink, "New task assignment", "A task has been assigned to you.");
    }

    @Override
    public void sendTaskDeadlineChangedEmail(String recipient, String teamName, String taskTitle, Instant dueAt, String tasksLink) {
        sendTaskEmail(recipient, teamName, taskTitle, dueAt, tasksLink, "Task deadline changed",
                dueAt == null ? "The deadline for your task has been removed." : "The deadline for your task has changed.");
    }

    @Override
    public void sendUpcomingDeadlineEmail(String recipient, String teamName, String taskTitle, Instant dueAt, String tasksLink) {
        sendTaskEmail(recipient, teamName, taskTitle, dueAt, tasksLink, "Upcoming task deadline", "Your assigned task is approaching its deadline.");
    }

    @Override
    public void sendOverdueTaskEmail(String recipient, String teamName, String taskTitle, Instant dueAt, String tasksLink) {
        sendTaskEmail(recipient, teamName, taskTitle, dueAt, tasksLink, "Overdue task", "Your assigned task is overdue and has not been completed.");
    }

    private void sendTaskEmail(String recipient, String teamName, String taskTitle, Instant dueAt, String tasksLink, String heading, String description) {
        String content = loadTemplate("templates/task-notification.html")
                .replace("{{HEADING}}", heading)
                .replace("{{DESCRIPTION}}", description)
                .replace("{{TEAM_NAME}}", HtmlUtils.htmlEscape(teamName))
                .replace("{{TASK_TITLE}}", HtmlUtils.htmlEscape(taskTitle))
                .replace("{{DUE_AT}}", dueAt == null ? "No deadline" : DEADLINE_FORMAT.format(dueAt))
                .replace("{{TASKS_LINK}}", HtmlUtils.htmlEscape(tasksLink));

        sendHtmlEmail(recipient, "TMS - " + heading, content);
    }

    private void sendCodeEmail(String recipient, String code, long expirationMinutes, String subject, String templatePath) {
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
