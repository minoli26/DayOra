package com.dayora.notification.delivery;

import com.dayora.common.config.DayoraProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Plain-text notification emails (E19-04). In dev they land in Mailpit. */
@Component
public class NotificationMailer {

    private static final Logger log = LoggerFactory.getLogger(NotificationMailer.class);

    private final JavaMailSender sender;
    private final DayoraProperties props;

    public NotificationMailer(JavaMailSender sender, DayoraProperties props) {
        this.sender = sender;
        this.props = props;
    }

    /** @return false when the mail server refused it */
    public boolean send(String to, String subject, String body, String link) {
        var msg = new SimpleMailMessage();
        msg.setFrom(props.mail().from());
        msg.setTo(to);
        msg.setSubject(subject.replaceAll("[\\r\\n]+", " "));
        msg.setText(body + "\n\nOpen DayOra: " + props.frontendUrl() + (link == null ? "" : link)
                + "\n\nYou can change which emails you get at " + props.frontendUrl() + "/notifications?tab=settings");
        try {
            sender.send(msg);
            return true;
        } catch (RuntimeException e) {
            log.warn("Could not send notification email ({})", e.getMessage());
            return false;
        }
    }
}
