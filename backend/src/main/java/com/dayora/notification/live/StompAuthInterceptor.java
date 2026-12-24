package com.dayora.notification.live;

import com.dayora.common.security.AuthPrincipal;
import com.dayora.common.security.TokenAuthenticator;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Authenticates STOMP sessions. Browsers can't set headers on the WebSocket handshake, so the access token travels
 * in the CONNECT frame. Clients may only read their own queue and may not send messages.
 */
@Component
public class StompAuthInterceptor implements ChannelInterceptor {

    static final String USER_QUEUE = "/user" + LiveUpdates.DESTINATION;

    private final ObjectProvider<TokenAuthenticator> authenticators;

    public StompAuthInterceptor(ObjectProvider<TokenAuthenticator> authenticators) {
        this.authenticators = authenticators;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor acc = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (acc == null || acc.getCommand() == null) {
            return message;
        }
        StompCommand command = acc.getCommand();
        if (command == StompCommand.CONNECT || command == StompCommand.STOMP) {
            AuthPrincipal p = authenticate(acc.getFirstNativeHeader("Authorization"));
            String name = p.userId().toString();
            acc.setUser(() -> name);
            if (p.sessionId() != null && acc.getSessionAttributes() != null) {
                acc.getSessionAttributes().put(LiveSessions.LOGIN_SESSION, p.sessionId());
            }
        } else if (command == StompCommand.SUBSCRIBE) {
            if (acc.getUser() == null || !USER_QUEUE.equals(acc.getDestination())) {
                throw new MessageDeliveryException("Not allowed to subscribe to " + acc.getDestination());
            }
        } else if (command == StompCommand.SEND) {
            throw new MessageDeliveryException("This channel is read-only");
        }
        return message;
    }

    private AuthPrincipal authenticate(String header) {
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            Optional<AuthPrincipal> p = authenticators.orderedStream().map(a -> a.authenticate(token))
                    .flatMap(Optional::stream).findFirst();
            if (p.isPresent()) {
                return p.get();
            }
        }
        throw new MessageDeliveryException("Please log in");
    }
}
