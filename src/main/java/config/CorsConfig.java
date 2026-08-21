package config;


import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class CorsConfig {

    // FIX: Ab CorsFilter bean nahi, balki CorsConfigurationSource expose kar rahe hain.
    // SecurityConfig ise .cors(cors -> cors.configurationSource(...)) se le kar apne
    // filter chain ke ANDAR chalata hai — isliye CORS headers hamesha authentication/
    // authorization check se PEHLE lag jaate hain (chahe request 401/403 hi kyun na ho).
    //
    // Isse pehle ye ek standalone CorsFilter @Bean tha, jo default ordering ki wajah se
    // Spring Security ke filter chain ke BAAD chalta tha — matlab jab bhi koi protected
    // route 401 return karta (jaise login-based booking verify, profile/me, bank-details/me),
    // us response mein CORS headers hi nahi lagte the. Browser aise response ko silently
    // block kar deta, aur frontend ka fetch/axios call ek generic network error dega
    // (401 ka actual JSON body JS tak kabhi pahuchta hi nahi) — jisse UI "processing" mein
    // atka reh jaata agar frontend us error ko sahi se catch na kare.
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}