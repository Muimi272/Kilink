package club.muimi.kilink.config;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

@Configuration
@ConfigurationProperties(prefix = "log")
@Validated
@Setter
@Getter
public class LogConfig {
    @Min(value = 1, message = "Visit Log Retention Days should be a positive integer")
    private Integer visitLogRetentionDays;
    @Min(value = 1, message = "Create Log Retention Days should be a positive integer")
    private Integer createLogRetentionDays;
}
