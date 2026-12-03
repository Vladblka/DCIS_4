package ru.example.instruments.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.RegexRequestMatcher;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
        @Bean
        public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
        }

        @Bean
        @Order(1)
        public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, ObjectMapper objectMapper)
                throws Exception {
        http.securityMatcher("/api/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/api/**").hasAnyRole("USER", "ADMIN")
                        .requestMatchers("/api/**").hasRole("ADMIN"))
                .httpBasic(Customizer.withDefaults())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) ->
                                writeJson(response, objectMapper, HttpStatus.UNAUTHORIZED,
                                        "Требуется авторизация: передайте логин и пароль (HTTP Basic)"))
                        .accessDeniedHandler((request, response, exception) ->
                                writeJson(response, objectMapper, HttpStatus.FORBIDDEN,
                                        "Недостаточно прав: операция доступна только администратору")));
        return http.build();
        }

        @Bean
        @Order(2)
        public SecurityFilterChain webSecurityFilterChain(HttpSecurity http) throws Exception {
                http.authorizeHttpRequests(auth -> auth
                                .requestMatchers("/login", "/register", "/css/**", "/error").permitAll()
                                .requestMatchers(HttpMethod.GET, "/instruments", "/instruments/search")
                                .hasAnyRole("USER", "ADMIN")
                                .requestMatchers(new RegexRequestMatcher("^/instruments/\\d+$", "GET"))
                                .hasAnyRole("USER", "ADMIN")
                                .requestMatchers("/instruments/**").hasRole("ADMIN")
                                .anyRequest().authenticated())
                        .formLogin(form -> form
                                .loginPage("/login")
                                .defaultSuccessUrl("/", true)
                                .permitAll())
                        .logout(logout -> logout
                                .logoutUrl("/logout")
                                .logoutSuccessUrl("/login?logout")
                                .permitAll());
                return http.build();
        }

        private static void writeJson(HttpServletResponse response, ObjectMapper objectMapper,
                                        HttpStatus status, String message) throws IOException {
                response.setStatus(status.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());

                Map<String, Object> body = new LinkedHashMap<>();
                body.put("status", status.value());
                body.put("error", status.getReasonPhrase());
                body.put("message", message);
                objectMapper.writeValue(response.getWriter(), body);
        }
}
