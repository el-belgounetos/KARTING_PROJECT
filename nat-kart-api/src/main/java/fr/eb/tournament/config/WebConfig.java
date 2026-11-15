package fr.eb.tournament.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*,http://192.168.*:*,http://10.*:*,http://*.local:*}")
    private String allowedOriginPatterns;

    @Value("${cors.max-age-seconds:3600}")
    private long corsMaxAgeSeconds;

    @Value("${images.location:file:../images/}")
    private String imagesLocation;

    @Override
    @SuppressWarnings("null")
    public void addCorsMappings(CorsRegistry registry) {
        String[] patterns = allowedOriginPatterns != null ? allowedOriginPatterns.split(",") : new String[0];
        registry.addMapping("/**")
                .allowedOriginPatterns(patterns)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(corsMaxAgeSeconds);
    }

    @Override
    public void addResourceHandlers(@NonNull ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/images/**")
                .addResourceLocations(imagesLocation);
    }
}
