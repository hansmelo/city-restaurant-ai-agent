package com.example.restaurant.infrastructure.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http.csrf(csrf -> csrf.ignoringRequestMatchers("/api/**"))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(
                        auth ->
                                auth.requestMatchers(
                                                "/",
                                                "/index.html",
                                                "/styles.css",
                                                "/app.js",
                                                "/favicon.ico",
                                                "/actuator/health",
                                                "/actuator/info")
                                        .permitAll()
                                        .anyRequest()
                                        .authenticated())
                .httpBasic(
                        basic ->
                                basic.authenticationEntryPoint(
                                        (request, response, authException) -> {
                                            // Avoid browser native popup when called from fetch UI
                                            if (!"XMLHttpRequest"
                                                    .equalsIgnoreCase(
                                                            request.getHeader(
                                                                    "X-Requested-With"))) {
                                                response.setHeader(
                                                        "WWW-Authenticate",
                                                        "Basic realm=\"RestaurantAgent\"");
                                            }
                                            response.sendError(401, authException.getMessage());
                                        }))
                .headers(Customizer.withDefaults())
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    @ConditionalOnMissingBean(UserDetailsService.class)
    public UserDetailsService userDetailsService(
            PasswordEncoder encoder,
            @Value("${app.demo-users.primary-user:foodie}") String primaryUser,
            @Value("${app.demo-users.primary-secret:foodie123}") String primarySecret,
            @Value("${app.demo-users.secondary-user:maria}") String secondaryUser,
            @Value("${app.demo-users.secondary-secret:maria123}") String secondarySecret) {
        UserDetails first =
                User.withUsername(primaryUser)
                        .password(encoder.encode(primarySecret))
                        .roles("USER")
                        .build();
        UserDetails second =
                User.withUsername(secondaryUser)
                        .password(encoder.encode(secondarySecret))
                        .roles("USER")
                        .build();
        return new InMemoryUserDetailsManager(first, second);
    }
}
