package club.muimi.kilink.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

@Configuration
@ConfigurationProperties(prefix = "link")
@Validated
@Setter
@Getter
public class LinkConfig {
    @Size(min = 1, message = "Pool size must be greater than 0.")
    private String pool;
    @Min(value = 1, message = "Link length must be greater than 0.")
    private Integer length;
    @Min(value = 1, message = "Max URL length must be greater than 0.")
    private Integer maxUrlLength;
}
