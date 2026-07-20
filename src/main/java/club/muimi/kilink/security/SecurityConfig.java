package club.muimi.kilink.security;

import club.muimi.kilink.config.LinkConfig;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final LinkConfig linkConfig;
    private final CustomAccessDeniedHandler accessDeniedHandler;

    public SecurityConfig(LinkConfig linkConfig, CustomAccessDeniedHandler accessDeniedHandler) {
        this.linkConfig = linkConfig;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests((requests) -> requests
                        .requestMatchers("/css/**", "/js/**", "/images/**", "/fonts/**", "/error").permitAll()
                        .requestMatchers("/", "/home", "/backLogin", "/new", "/{shortLink:[a-zA-Z0-9]{" + linkConfig.getLength() + "}}").permitAll()
                        .requestMatchers("/back", "/back/**").hasRole("ADMIN")
                        .anyRequest().denyAll()
                )
                .exceptionHandling(exception -> exception
                        .accessDeniedHandler(accessDeniedHandler)
                        .authenticationEntryPoint((request, response, authException) -> response.setStatus(HttpServletResponse.SC_NOT_FOUND))
                )
                .formLogin((form) -> form
                        .loginPage("/backLogin")
                        .defaultSuccessUrl("/back/dashboard", true)
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/backLogin?logout")
                        .permitAll()
                )
                .csrf(csrf -> csrf
                        .ignoringRequestMatchers("/new", "/{shortLink:[a-zA-Z0-9]{" + linkConfig.getLength() + "}}"));

        return http.build();
    }


    @Bean
    public BCryptPasswordEncoder bCryptPasswordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
