package club.muimi.kilink.config;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

@Configuration
@ConfigurationProperties(prefix = "caffeine")
@Validated
@Getter
@Setter
public class CaffeineConfig {

    @Min(value = 0, message = "Rate cache time must be a non-negative integer.")
    private Integer rateCacheTime;
    @Min(value = 0, message = "Rate cache size must be a non-negative integer.")
    private Integer rateCacheSize;
    @Min(value = 0, message = "Limit rate must be a non-negative integer.")
    private Integer limitRate;

    @Min(value = 0, message = "Hot link cache time must be a non-negative integer.")
    private Integer hotLinkCacheTime;
    @Min(value = 0, message = "Hot link cache size must be a non-negative integer.")
    private Integer hotLinkCacheSize;
}
