package com.dayora.notification.live;

import com.dayora.common.security.SessionsRevoked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;
import org.springframework.web.socket.handler.WebSocketHandlerDecoratorFactory;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The open live connections of this instance, so that they can be closed when their login session ends. */
@Component
public class LiveSessions implements WebSocketHandlerDecoratorFactory {

    /** Attribute with the id of the login session, set once the CONNECT frame was accepted. */
    static final String LOGIN_SESSION = "dayora.login-session";
    private static final Logger log = LoggerFactory.getLogger(LiveSessions.class);

    private final Map<String, WebSocketSession> open = new ConcurrentHashMap<>();

    @Override
    public WebSocketHandler decorate(WebSocketHandler handler) {
        return new WebSocketHandlerDecorator(handler) {
            @Override
            public void afterConnectionEstablished(WebSocketSession session) throws Exception {
                open.put(session.getId(), session);
                super.afterConnectionEstablished(session);
            }

            @Override
            public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
                open.remove(session.getId());
                super.afterConnectionClosed(session, status);
            }
        };
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onRevoked(SessionsRevoked event) {
        for (WebSocketSession s : open.values()) {
            Object login = s.getAttributes().get(LOGIN_SESSION);
            if (login != null && event.sessionIds().contains(login)) {
                try {
                    s.close(CloseStatus.POLICY_VIOLATION.withReason("Logged out"));
                } catch (IOException | RuntimeException ex) {
                    log.debug("Live connection was already closing: {}", ex.toString());
                }
            }
        }
    }
}
