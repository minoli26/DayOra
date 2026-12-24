package com.dayora.notification.live;

import com.dayora.common.config.DayoraProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.annotation.Order;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

/** STOMP over WebSocket at {@code /ws} with an in-memory broker for per-user queues (E19-07). */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final DayoraProperties props;
    private final StompAuthInterceptor auth;
    private final TaskScheduler heartbeat;
    private final LiveSessions sessions;

    public WebSocketConfig(DayoraProperties props, StompAuthInterceptor auth,
                           @Lazy @Qualifier("messageBrokerTaskScheduler") TaskScheduler heartbeat, LiveSessions sessions) {
        this.props = props;
        this.auth = auth;
        this.heartbeat = heartbeat;
        this.sessions = sessions;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOrigins(props.corsAllowedOrigins().toArray(String[]::new));
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/queue").setHeartbeatValue(new long[]{20_000, 20_000}).setTaskScheduler(heartbeat);
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(auth);
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.setMessageSizeLimit(16 * 1024).setTimeToFirstMessage(15_000)
                .addDecoratorFactory(sessions);
    }

    /** The handshake itself is open; {@link StompAuthInterceptor} checks the token in the CONNECT frame. */
    @Bean
    @Order(1)
    SecurityFilterChain webSocketSecurity(HttpSecurity http) throws Exception {
        return http.securityMatcher("/ws").csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a.anyRequest().permitAll()).build();
    }
}
