package com.yavor.server.notification.api;

public interface NotificationApi {

    void sendVerificationEmail(String recipient, String code, long expirationMinutes);

    void sendPasswordResetEmail(String recipient, String code, long expirationMinutes);
}
