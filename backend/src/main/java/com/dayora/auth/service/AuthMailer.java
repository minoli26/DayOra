package com.dayora.auth.service;

import com.dayora.common.config.DayoraProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** Sends auth emails. In dev, emails are caught by Mailpit (http://localhost:8025). */
@Component
public class AuthMailer {

    private static final Logger log = LoggerFactory.getLogger(AuthMailer.class);

    private final JavaMailSender mailSender;
    private final DayoraProperties props;

    public AuthMailer(JavaMailSender mailSender, DayoraProperties props) {
        this.mailSender = mailSender;
        this.props = props;
    }

    @Async
    public void sendPasswordReset(String to, String name, String rawToken) {
        String link = props.frontendUrl() + "/reset-password?token=" + rawToken;
        var msg = new SimpleMailMessage();
        msg.setFrom(props.mail().from());
        msg.setTo(to);
        msg.setSubject("Reset your DayOra password");
        msg.setText("Hi " + name + ",\n\nUse the link below to reset your password. It expires in 30 minutes "
                + "and can be used once.\n\n" + link + "\n\nIf you did not ask for this, ignore this email.");
        try {
            mailSender.send(msg);
        } catch (RuntimeException e) {
            log.warn("Could not send password reset email to {} ({}).", to, e.getMessage());
        }
    }
}
