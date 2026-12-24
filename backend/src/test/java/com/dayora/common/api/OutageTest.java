package com.dayora.common.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dayora.common.config.CacheConfig;
import com.dayora.common.config.DayoraProperties;
import io.lettuce.core.RedisClient;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLTransientConnectionException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

/** What users notice when the database or Redis is away: a quick and clear answer. */
class OutageTest {

    @RestController
    static class Broken {
        @GetMapping("/transaction")
        String transaction() {
            throw new CannotCreateTransactionException("no connection",
                    new SQLTransientConnectionException("jdbc:postgresql://secret-host"));
        }

        @GetMapping("/query")
        String query() {
            throw new DataAccessResourceFailureException("connection lost: secret-host");
        }
    }

    @Test
    void aBrowserThatLeftIsNotAnError() {
        var gone = new AsyncRequestNotUsableException("flush failed", new IOException("Broken pipe"));
        assertThat(new GlobalExceptionHandler().handleUnexpected(gone, new MockHttpServletRequest("GET", "/api/today"))).isNull();
    }

    @Test
    void databaseAwayIsA503WithoutDetails() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new Broken()).setControllerAdvice(new GlobalExceptionHandler()).build();
        for (String path : new String[] {"/transaction", "/query"}) {
            String body = mvc.perform(get(path)).andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value("TEMPORARILY_UNAVAILABLE")).andReturn().getResponse().getContentAsString();
            assertThat(body).doesNotContain("secret-host");
        }
    }

    /** A connection that worked and then broke: commands must not wait for the two-second timeout. */
    @Test
    void redisAwayFailsAtOnce() throws Exception {
        try (FakeRedis server = new FakeRedis()) {
            new ApplicationContextRunner()
                    .withConfiguration(AutoConfigurations.of(RedisAutoConfiguration.class))
                    .withUserConfiguration(CacheConfig.class)
                    .withBean(DayoraProperties.class, () -> Mockito.mock(DayoraProperties.class))
                    .withPropertyValues("spring.data.redis.host=127.0.0.1", "spring.data.redis.port=" + server.port(),
                            "spring.data.redis.timeout=2s")
                    .run(context -> {
                        assertThat(context).hasSingleBean(LettuceConnectionFactory.class);
                        assertThat(context.getBean(LettuceConnectionFactory.class).getNativeClient())
                                .isInstanceOf(RedisClient.class);
                        StringRedisTemplate redis = context.getBean(StringRedisTemplate.class);
                        assertThat(redis.hasKey("a")).isTrue();
                        server.close();
                        Thread.sleep(300);
                        long start = System.nanoTime();
                        for (int i = 0; i < 5; i++) {
                            assertThat(org.assertj.core.api.Assertions.catchThrowable(() -> redis.hasKey("a"))).isNotNull();
                        }
                        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(1));
                    });
        }
    }

    /** Knows just enough of the Redis protocol: errors for the handshake extras, 1 for EXISTS. */
    static class FakeRedis implements AutoCloseable {
        private final ServerSocket server = new ServerSocket(0);
        private volatile Socket client;

        FakeRedis() throws IOException {
            Thread.ofVirtual().start(() -> {
                try {
                    while (true) {
                        client = server.accept();
                        Socket s = client;
                        Thread.ofVirtual().start(() -> serve(s));
                    }
                } catch (IOException closed) {
                    // the test is over
                }
            });
        }

        int port() {
            return server.getLocalPort();
        }

        private static void serve(Socket s) {
            try (s) {
                InputStream in = s.getInputStream();
                while (true) {
                    String count = line(in);
                    if (count == null) {
                        return;
                    }
                    String name = "";
                    for (int i = 0; i < Integer.parseInt(count.substring(1)); i++) {
                        int length = Integer.parseInt(line(in).substring(1));
                        String word = new String(in.readNBytes(length), StandardCharsets.UTF_8);
                        in.readNBytes(2);
                        name = i == 0 ? word : name;
                    }
                    s.getOutputStream().write(switch (name.toUpperCase()) {
                        case "EXISTS" -> ":1\r\n".getBytes();
                        case "PING" -> "+PONG\r\n".getBytes();
                        case "HELLO", "CLIENT" -> "-ERR unknown command\r\n".getBytes();
                        default -> "+OK\r\n".getBytes();
                    });
                }
            } catch (IOException gone) {
                // closed by the test
            }
        }

        private static String line(InputStream in) throws IOException {
            StringBuilder b = new StringBuilder();
            for (int c = in.read(); c != '\r'; c = in.read()) {
                if (c < 0) {
                    return null;
                }
                b.append((char) c);
            }
            in.read();
            return b.toString();
        }

        @Override
        public void close() throws IOException {
            server.close();
            if (client != null) {
                client.close();
            }
        }
    }
}
