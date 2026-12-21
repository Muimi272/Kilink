package club.muimi.kilink.config;

import club.muimi.kilink.util.RandomShortCodeUtil;
import com.google.common.hash.BloomFilter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLongArray;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SuppressWarnings("UnstableApiUsage")
@SpringBootTest(properties = {
        "server.address=127.0.0.1",
        "kilink.update=false"
})
@DirtiesContext
class BloomFilterFalsePositiveStressTest {

    private static final int PROBE_COUNT = Integer.getInteger("kilink.bloom.probes", 2_000_000);
    private static final int TRUE_POSITIVE_SAMPLE_INTERVAL = 100;

    @TempDir
    static Path databaseDirectory;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + databaseDirectory.resolve("kilink.db"));
    }

    @Autowired
    private BloomFilter<String> shortLinkBloomFilter;

    @Autowired
    private RandomShortCodeUtil randomShortCodeUtil;

    @Autowired
    private BloomFilterConfig bloomFilterConfig;

    @Test
    void measuresFalsePositiveRateAtConfiguredCapacity() throws ReflectiveOperationException {
        long expectedInsertions = bloomFilterConfig.getExpectedInsertions();
        double configuredFpp = bloomFilterConfig.getFalsePositiveProbability();

        Set<String> inserted = new HashSet<>((int) (expectedInsertions / 0.75f) + 1);
        while (inserted.size() < expectedInsertions) {
            inserted.add(randomShortCodeUtil.generate());
        }

        long putStartedAt = System.nanoTime();
        for (String shortCode : inserted) {
            shortLinkBloomFilter.put(shortCode);
        }
        long putElapsedNanos = System.nanoTime() - putStartedAt;

        String[] probes = new String[PROBE_COUNT];
        for (int i = 0; i < PROBE_COUNT; ) {
            String shortCode = randomShortCodeUtil.generate();
            if (!inserted.contains(shortCode)) {
                probes[i++] = shortCode;
            }
        }

        int warmupCount = Math.min(100_000, PROBE_COUNT);
        int warmupFalsePositives = 0;
        for (int i = 0; i < warmupCount; i++) {
            if (shortLinkBloomFilter.mightContain(probes[i])) {
                warmupFalsePositives++;
            }
        }

        long queryStartedAt = System.nanoTime();
        long falsePositives = 0;
        for (String shortCode : probes) {
            if (shortLinkBloomFilter.mightContain(shortCode)) {
                falsePositives++;
            }
        }
        long queryElapsedNanos = System.nanoTime() - queryStartedAt;

        long truePositiveChecks = 0;
        long missedInserted = 0;
        int index = 0;
        for (String shortCode : inserted) {
            if (index++ % TRUE_POSITIVE_SAMPLE_INTERVAL == 0) {
                truePositiveChecks++;
                if (!shortLinkBloomFilter.mightContain(shortCode)) {
                    missedInserted++;
                }
            }
        }

        long filterBytes = bitArrayBytes(shortLinkBloomFilter);
        double bitsPerElement = filterBytes * 8.0 / expectedInsertions;
        double measuredFpp = falsePositives / (double) PROBE_COUNT;
        double querySeconds = queryElapsedNanos / 1_000_000_000.0;
        double[] interval = wilsonInterval(falsePositives);

        System.out.printf(Locale.ROOT,
                "BLOOM_BENCH configuredFpp=%.8f expectedInsertions=%d probes=%d filterBytes=%d "
                        + "bitsPerElement=%.3f insertMs=%.3f queryMs=%.3f queryThroughput=%.0f/s "
                        + "falsePositives=%d measuredFpp=%.8f ci95=[%.8f,%.8f] "
                        + "warmupFalsePositives=%d truePositiveChecks=%d missedInserted=%d%n",
                configuredFpp,
                expectedInsertions,
                PROBE_COUNT,
                filterBytes,
                bitsPerElement,
                putElapsedNanos / 1_000_000.0,
                queryElapsedNanos / 1_000_000.0,
                PROBE_COUNT / querySeconds,
                falsePositives,
                measuredFpp,
                interval[0],
                interval[1],
                warmupFalsePositives,
                truePositiveChecks,
                missedInserted);

        assertEquals(0, missedInserted, "Bloom filter must never reject an inserted short code");
    }


    private long bitArrayBytes(BloomFilter<?> filter) throws ReflectiveOperationException {
        Field bitsField = BloomFilter.class.getDeclaredField("bits");
        bitsField.setAccessible(true);
        Object bitArray = bitsField.get(filter);
        Field dataField = bitArray.getClass().getDeclaredField("data");
        dataField.setAccessible(true);
        return (long) ((AtomicLongArray) dataField.get(bitArray)).length() * Long.BYTES;
    }

    private double[] wilsonInterval(long successes) {
        double z = 1.96;
        double p = successes / (double) BloomFilterFalsePositiveStressTest.PROBE_COUNT;
        double zSquared = z * z;
        double denominator = 1 + zSquared / (long) BloomFilterFalsePositiveStressTest.PROBE_COUNT;
        double center = (p + zSquared / (2.0 * (long) BloomFilterFalsePositiveStressTest.PROBE_COUNT)) / denominator;
        double margin = z * Math.sqrt((p * (1 - p) + zSquared / (4.0 * (long) BloomFilterFalsePositiveStressTest.PROBE_COUNT)) / (long) BloomFilterFalsePositiveStressTest.PROBE_COUNT) / denominator;
        return new double[]{Math.max(0, center - margin), Math.min(1, center + margin)};
    }
}
