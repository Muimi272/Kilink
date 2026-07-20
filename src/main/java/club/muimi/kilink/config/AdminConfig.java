package club.muimi.kilink.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

@Configuration
@ConfigurationProperties(prefix = "kilink")
@Validated
@Setter
@Getter
public class AdminConfig {
    @NotBlank(message = "Admin username is blank.")
    private String username;
    @NotBlank(message = "Admin password is blank.")
    @Size(min = 6, message = "Password is too short.")
    private String password;
    private boolean update = false;
}
