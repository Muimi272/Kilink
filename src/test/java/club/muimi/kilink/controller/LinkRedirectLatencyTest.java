package club.muimi.kilink.controller;

import club.muimi.kilink.dao.LinkDao;
import club.muimi.kilink.entity.Link;
import com.google.common.hash.BloomFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "link.length=6",
        "kilink.update=false",
        "spring.threads.virtual.enabled=false",
        "spring.task.execution.shutdown.await-termination=true",
        "spring.task.execution.shutdown.await-termination-period=10s"
})
@DirtiesContext
class LinkRedirectLatencyTest {

    private static final String SHORT_CODE = "lat123";
    private static final String TARGET_URL = "https://example.com/articles/redirect-latency";
    private static final int REPEAT_REQUESTS = 20;

    @TempDir
    static Path databaseDirectory;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + databaseDirectory.resolve("kilink.db"));
    }

    @LocalServerPort
    private int port;

    @Autowired
    private LinkDao linkDao;

    @Autowired
    private BloomFilter<String> shortLinkBloomFilter;

    @Autowired
    private ThreadPoolTaskExecutor applicationTaskExecutor;

    @AfterEach
    void finishWritingVisitLogs() {
        applicationTaskExecutor.shutdown();
    }

    @Test
    void measuresTimeToReceiveRedirectLocation() throws IOException, InterruptedException {
        linkDao.save(Link.builder()
                .shortLink(SHORT_CODE)
                .target(TARGET_URL)
                .creatorIp("192.0.2.1")
                .expirationTime(LocalDateTime.now().plusDays(1))
                .build());
        shortLinkBloomFilter.put(SHORT_CODE);

        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/" + SHORT_CODE))
                .GET()
                .timeout(Duration.ofSeconds(10))
                .build();

        try (HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build()) {
            double firstMillis = measureRedirectMillis(client, request);
            double repeatTotalMillis = 0;
            for (int i = 0; i < REPEAT_REQUESTS; i++) {
                repeatTotalMillis += measureRedirectMillis(client, request);
            }

            System.out.printf(Locale.ROOT,
                    "Short-link redirect latency: first request %.3f ms, repeat average %.3f ms (%d requests)%n",
                    firstMillis, repeatTotalMillis / REPEAT_REQUESTS, REPEAT_REQUESTS);
        }
    }

    private double measureRedirectMillis(HttpClient client, HttpRequest request)
            throws IOException, InterruptedException {
        long startedAt = System.nanoTime();
        // The body handler runs when the response headers arrive and discards the body.
        HttpResponse<Long> response = client.send(request,
                headers -> HttpResponse.BodySubscribers.replacing(System.nanoTime()));

        assertEquals(302, response.statusCode());
        assertEquals(TARGET_URL, response.headers().firstValue("Location").orElse(null));
        return (response.body() - startedAt) / 1_000_000.0;
    }
}
