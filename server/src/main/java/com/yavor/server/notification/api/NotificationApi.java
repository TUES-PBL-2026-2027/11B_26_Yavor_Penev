package com.yavor.server.notification.api;

public interface NotificationApi {

    void sendVerificationEmail(String recipient, String code, long expirationMinutes);

    void sendPasswordResetEmail(String recipient, String code, long expirationMinutes);
    void sendTeamInvitationEmail(String recipient, String teamName, String inviterName, String invitationLink, long expirationDays);
}
