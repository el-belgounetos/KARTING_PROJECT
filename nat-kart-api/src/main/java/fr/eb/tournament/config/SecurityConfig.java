package fr.eb.tournament.config;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * One administration account, checked at each request (HTTP Basic, no session).
 * Everything is closed except the public list below: a new endpoint is protected until it is added here.
 */
@Configuration
public class SecurityConfig {

    public static final String ADMIN_USERNAME = "admin";
    public static final String ADMIN_ROLE = "ADMIN";
    public static final int MIN_PASSWORD_LENGTH = 8;
    /** BCrypt does not read further. */
    public static final int MAX_PASSWORD_BYTES = 72;

    /** Read only, for the public screens: none of them returns an age or an e-mail address. */
    private static final String[] PUBLIC_READS = {
            "/api/ranks",
            "/api/excel",
            "/api/disciplines",
            "/api/disciplines/active",
            // An <img> tag cannot send the password; the image holds only the address of the ranking.
            "/api/admin/qrcode",
            "/images/**",
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/v3/api-docs",
            "/v3/api-docs/**"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver,
            @Value("${cors.allowed-origin-patterns}") String[] allowedOriginPatterns,
            @Value("${cors.max-age-seconds:3600}") long corsMaxAgeSeconds) throws Exception {

        // The answer is written by GlobalExceptionHandler, like any other error. It has no WWW-Authenticate
        // header: the browser never keeps the password, so another site cannot make it send a request.
        AuthenticationEntryPoint refused = (request, response, exception) ->
                exceptionResolver.resolveException(request, response, null, exception);

        return http
                .cors(cors -> cors.configurationSource(corsSource(allowedOriginPatterns, corsMaxAgeSeconds)))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.authenticationEntryPoint(refused))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(refused))
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_READS).permitAll()
                        .anyRequest().hasRole(ADMIN_ROLE))
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public UserDetailsService adminAccount(
            @Value("${admin.password:}") String password,
            PasswordEncoder passwordEncoder) {
        requireUsablePassword(password);
        return new InMemoryUserDetailsManager(User.withUsername(ADMIN_USERNAME)
                .password(passwordEncoder.encode(password))
                .roles(ADMIN_ROLE)
                .build());
    }

    static void requireUsablePassword(String password) {
        if (password == null || password.isBlank()) {
            throw new AdminPasswordException(
                    "Aucun mot de passe d'administration n'est défini (variable ADMIN_PASSWORD).");
        }
        if (password.length() < MIN_PASSWORD_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new AdminPasswordException("Le mot de passe d'administration doit faire entre "
                    + MIN_PASSWORD_LENGTH + " et " + MAX_PASSWORD_BYTES + " caractères (variable ADMIN_PASSWORD).");
        }
    }

    private static CorsConfigurationSource corsSource(String[] allowedOriginPatterns, long maxAgeSeconds) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOriginPatterns(List.of(allowedOriginPatterns));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of(CorsConfiguration.ALL));
        cors.setMaxAge(maxAgeSeconds);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
