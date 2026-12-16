package com.collegedesk.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
public class EmailService {
    private final ObjectProvider<JavaMailSender> sender;
    private final String from;
    private final String frontendUrl;

    public EmailService(ObjectProvider<JavaMailSender> sender,
                        @Value("${app.mail.from}") String from,
                        @Value("${app.frontend-url}") String frontendUrl) {
        this.sender = sender;
        this.from = from;
        this.frontendUrl = frontendUrl;
    }

    /** Sends in the background so response time does not reveal whether the email exists. */
    public void sendPasswordReset(String to, String token) {
        String link = frontendUrl + "/index.html#reset=" + token;
        CompletableFuture.runAsync(() -> {
            JavaMailSender s = sender.getIfAvailable();
            if (s == null) {
                log.info("Mail is not configured. Password reset link for {}: {}", to, link);
                return;
            }
            try {
                SimpleMailMessage m = new SimpleMailMessage();
                m.setFrom(from);
                m.setTo(to);
                m.setSubject("CollegeDesk password reset");
                m.setText("Open this link within 30 minutes to set a new password:\n" + link
                        + "\n\nIf you did not ask for this, you can ignore this email.");
                s.send(m);
            } catch (Exception e) {
                log.warn("Could not send email ({}). Reset link for {}: {}", e.getMessage(), to, link);
            }
        });
    }
}
