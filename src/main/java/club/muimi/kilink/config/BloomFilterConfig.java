package club.muimi.kilink.config;

import club.muimi.kilink.dao.LinkDao;
import com.google.common.hash.BloomFilter;
import com.google.common.hash.Funnels;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

@SuppressWarnings("UnstableApiUsage")
@Configuration
@ConfigurationProperties(prefix = "bloom-filter")
@Validated
@Getter
@Setter
public class BloomFilterConfig {

    @Min(value = 100_000, message = "Expected insertions must be greater than or equal to 100,000.")
    private long expectedInsertions = 1000_000L;

    @DecimalMin(value = "0.0", inclusive = false, message = "False positive probability must be greater than 0.")
    @DecimalMax(value = "1.0", inclusive = false, message = "False positive probability must be less than 1.")
    private double falsePositiveProbability = 0.0001;

    @Bean
    public BloomFilter<String> shortLinkBloomFilter(LinkDao linkDao) {
        return bloomFilterWarmup(linkDao, BloomFilter.create(Funnels.stringFunnel(StandardCharsets.UTF_8), expectedInsertions, falsePositiveProbability));
    }

    public BloomFilter<String> bloomFilterWarmup(LinkDao linkDao, BloomFilter<String> shortLinkBloomFilter) {
        linkDao.findAllShortLinks(LocalDateTime.now()).forEach(shortLinkBloomFilter::put);
        return shortLinkBloomFilter;
    }
}
