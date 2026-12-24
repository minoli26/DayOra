package com.dayora.notification.live;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.springframework.http.MediaType;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E19-07 over a real WebSocket connection. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LiveUpdatesIT extends AbstractIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private LiveUpdates live;

    private StompSession connect(String authorization) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new MappingJackson2MessageConverter());
        StompHeaders headers = new StompHeaders();
        if (authorization != null) {
            headers.add("Authorization", authorization);
        }
        return client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), headers,
                new StompSessionHandlerAdapter() { }).get(10, TimeUnit.SECONDS);
    }

    @Test
    void deliversOnlyTheUsersOwnUpdates() throws Exception {
        TestUser me = TestUsers.register(mvc);
        TestUser other = TestUsers.register(mvc);
        BlockingQueue<JsonNode> received = new LinkedBlockingQueue<>();
        StompSession session = connect("Bearer " + me.accessToken());
        session.subscribe("/user/queue/updates", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return JsonNode.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                received.add((JsonNode) payload);
            }
        });
        // the subscription is asynchronous: publish until the first message arrives
        JsonNode first = null;
        for (int i = 0; i < 20 && first == null; i++) {
            live.publish(other.id(), "SECRET", "not yours");
            live.publish(me.id(), "FINANCE", null);
            first = received.poll(500, TimeUnit.MILLISECONDS);
        }
        assertThat(first).isNotNull();
        assertThat(first.get("type").asText()).isEqualTo("FINANCE");
        assertThat(received).noneMatch(m -> "SECRET".equals(m.get("type").asText()));
        session.disconnect();
    }

    @Test
    void loggingOutClosesTheLiveConnectionOfThatSession() throws Exception {
        TestUser me = TestUsers.register(mvc);
        StompSession session = connect("Bearer " + me.accessToken());
        assertThat(session.isConnected()).isTrue();
        mvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON)
                .content(TestUsers.json(Map.of("refreshToken", me.refreshToken())))).andExpect(status().isNoContent());
        for (int i = 0; i < 50 && session.isConnected(); i++) {
            Thread.sleep(100);
        }
        assertThat(session.isConnected()).isFalse();
    }

    @Test
    void refusesConnectionsWithoutAValidToken() {
        assertThatThrownBy(() -> connect(null)).isInstanceOf(Exception.class);
        assertThatThrownBy(() -> connect("Bearer nonsense")).isInstanceOf(Exception.class);
    }
}
