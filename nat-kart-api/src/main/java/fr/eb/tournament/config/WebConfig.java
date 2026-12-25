package fr.eb.tournament.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Duration;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    /** Without it, Spring Security forbids the cache and every phone downloads the avatars again. */
    public static final Duration IMAGES_CACHE = Duration.ofHours(1);

    @Value("${images.location:file:../images/}")
    private String imagesLocation;

    @Override
    public void addResourceHandlers(@NonNull ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/images/**")
                .addResourceLocations(imagesLocation)
                .setCacheControl(CacheControl.maxAge(IMAGES_CACHE));
    }
}
