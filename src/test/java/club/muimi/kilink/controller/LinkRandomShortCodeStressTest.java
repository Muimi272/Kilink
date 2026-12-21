package club.muimi.kilink.controller;

import club.muimi.kilink.util.RandomShortCodeUtil;
import club.muimi.kilink.util.VisitLogger;
import com.google.common.hash.BloomFilter;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.sql.DataSource;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "link.length=6",
        "kilink.update=false",
        "spring.threads.virtual.enabled=true",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
@DirtiesContext
class LinkRandomShortCodeStressTest {

    private static final int REQUEST_COUNT = Integer.getInteger("kilink.stress.requests", 200_000);
    private static final int CONCURRENCY = Integer.getInteger("kilink.stress.concurrency", 64);
    private static final int PRELOAD_COUNT = Integer.getInteger("kilink.stress.prepopulate", 1_000_000);

    @TempDir
    static Path databaseDirectory;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + databaseDirectory.resolve("kilink.db"));
    }

    @LocalServerPort
    private int port;

    @Autowired
    private RandomShortCodeUtil randomShortCodeUtil;

    @Autowired
    private BloomFilter<String> shortLinkBloomFilter;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @MockitoBean
    private VisitLogger visitLogger;

    @Test
    void handlesMassiveRandomShortCodeRequests() throws Exception {
        long preloadStartedAt = System.nanoTime();
        Set<String> preloadedShortCodes = preloadExistingLinks(PRELOAD_COUNT);
        double preloadSeconds = (System.nanoTime() - preloadStartedAt) / 1_000_000_000.0;

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        List<String> shortCodes = generateShortCodes(REQUEST_COUNT, preloadedShortCodes);
        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENCY);
        long startedAt = System.nanoTime();

        try (HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(5))
                .build()) {
            List<Future<Long>> futures = new ArrayList<>(REQUEST_COUNT);
            for (String shortCode : shortCodes) {
                HttpRequest request = HttpRequest.newBuilder(
                                URI.create("http://127.0.0.1:" + port + "/" + shortCode))
                        .GET()
                        .timeout(Duration.ofSeconds(10))
                        .build();
                futures.add(executor.submit(() -> measureNotFoundRequest(client, request)));
            }

            long[] latenciesNanos = new long[REQUEST_COUNT];
            for (int i = 0; i < futures.size(); i++) {
                latenciesNanos[i] = futures.get(i).get();
            }

            long elapsedNanos = System.nanoTime() - startedAt;
            long databaseLookups = statistics.getPrepareStatementCount();
            Arrays.sort(latenciesNanos);
            double elapsedSeconds = elapsedNanos / 1_000_000_000.0;
            double throughput = REQUEST_COUNT / elapsedSeconds;

            System.out.printf(Locale.ROOT,
                    "Random short-code stress: preloaded %d links in %.3f s, %d requests, concurrency %d, "
                            + "elapsed %.3f s, throughput %.1f req/s, dbFallbacks %d, measuredFpp %.8f, "
                            + "avg %.3f ms, p50 %.3f ms, p95 %.3f ms, p99 %.3f ms, p99.9 %.3f ms, max %.3f ms%n",
                    PRELOAD_COUNT,
                    preloadSeconds,
                    REQUEST_COUNT,
                    CONCURRENCY,
                    elapsedSeconds,
                    throughput,
                    databaseLookups,
                    databaseLookups / (double) REQUEST_COUNT,
                    averageMillis(latenciesNanos),
                    percentileMillis(latenciesNanos, 0.50),
                    percentileMillis(latenciesNanos, 0.95),
                    percentileMillis(latenciesNanos, 0.99),
                    percentileMillis(latenciesNanos, 0.999),
                    latenciesNanos[latenciesNanos.length - 1] / 1_000_000.0);

            assertTrue(elapsedSeconds > 0);
            assertTrue(throughput > 0);
        } finally {
            executor.shutdownNow();
        }
    }

    private Set<String> preloadExistingLinks(int count) throws SQLException {
        Set<String> shortCodes = new HashSet<>((int) (count / 0.75f) + 1);
        long now = System.currentTimeMillis();
        long expirationTime = now + Duration.ofDays(1).toMillis();
        String sql = "INSERT INTO link (created_at, creator_ip, enabled, expiration_time, short_link, target) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            boolean originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                int inserted = 0;
                while (inserted < count) {
                    String shortCode = randomShortCodeUtil.generate();
                    if (!shortCodes.add(shortCode)) {
                        continue;
                    }
                    shortLinkBloomFilter.put(shortCode);

                    statement.setLong(1, now);
                    statement.setString(2, "127.0.0.1");
                    statement.setInt(3, 1);
                    statement.setLong(4, expirationTime);
                    statement.setString(5, shortCode);
                    statement.setString(6, "https://example.com/preloaded/" + inserted);
                    statement.addBatch();
                    inserted++;

                    if (inserted % 10_000 == 0) {
                        statement.executeBatch();
                    }
                }
                statement.executeBatch();
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(originalAutoCommit);
            }
        }
        return shortCodes;
    }

    private long measureNotFoundRequest(HttpClient client, HttpRequest request)
            throws IOException, InterruptedException {
        long startedAt = System.nanoTime();
        HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
        long elapsedNanos = System.nanoTime() - startedAt;

        assertEquals(404, response.statusCode(), "Random short code should not resolve");
        return elapsedNanos;
    }

    private List<String> generateShortCodes(int count, Set<String> existingShortCodes) {
        Set<String> uniqueShortCodes = new HashSet<>((int) (count / 0.75f) + 1);
        List<String> shortCodes = new ArrayList<>(count);
        while (shortCodes.size() < count) {
            String shortCode = randomShortCodeUtil.generate();
            if (!existingShortCodes.contains(shortCode) && uniqueShortCodes.add(shortCode)) {
                shortCodes.add(shortCode);
            }
        }
        return shortCodes;
    }

    private double averageMillis(long[] latenciesNanos) {
        double totalNanos = 0;
        for (long latency : latenciesNanos) {
            totalNanos += latency;
        }
        return totalNanos / latenciesNanos.length / 1_000_000.0;
    }

    private double percentileMillis(long[] sortedLatenciesNanos, double percentile) {
        int index = (int) Math.ceil(percentile * sortedLatenciesNanos.length) - 1;
        int boundedIndex = Math.clamp(index, 0, sortedLatenciesNanos.length - 1);
        return sortedLatenciesNanos[boundedIndex] / 1_000_000.0;
    }
}
