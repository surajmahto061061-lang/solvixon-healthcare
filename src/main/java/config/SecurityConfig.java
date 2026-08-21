package config;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import security.JwtAuthenticationFilter;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.security.web.firewall.StrictHttpFirewall;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.http.HttpMethod;

import java.util.Map;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final CorsConfigurationSource corsConfigurationSource;

    // ── FIX 1: Allow semicolons in URLs (jsessionid rejection fix) ───────────
    // StrictHttpFirewall by default blocks URLs with ";" — this happens when
    // Spring Security tries to append jsessionid to redirect URLs during
    // unauthenticated requests. Root fix is disabling sessions + form-login
    // (below), but this removes the firewall rejection as an extra safety net.
    @Bean
    public HttpFirewall relaxedFirewall() {
        StrictHttpFirewall firewall = new StrictHttpFirewall();
        firewall.setAllowSemicolon(true);  // prevents "malicious String ;" rejection
        return firewall;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // ── FIX 0 (NEW): CORS ko Spring Security ke apne filter chain ke andar
            // wire karo — is se CORS headers hamesha auth check se PEHLE lag jaate hain,
            // chahe request 401/403 mein hi kyun na reject ho. Ye woh missing link tha
            // jiski wajah se protected endpoints (booking verify, profile/me, bank-details/me)
            // par CORS silently fail hota tha aur frontend "processing" mein atka reh jaata.
            .cors(cors -> cors.configurationSource(corsConfigurationSource))

            // ── FIX 2: Disable CSRF (stateless JWT — no cookie session to protect) ──
            .csrf(csrf -> csrf.disable())

            // ── FIX 3: Stateless sessions — no HttpSession, no jsessionid ever ────
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // ── FIX 4: Disable default form-login (was causing redirect to /login) ──
            // Without this, Spring Security redirects unauthenticated requests to
            // its built-in /login page. For a REST API we want 401 JSON instead.
            .formLogin(form -> form.disable())

            // ── FIX 5: Disable HTTP Basic auth (also causes redirect behavior) ─────
            .httpBasic(basic -> basic.disable())

            // ── FIX 6: Custom 401/403 handlers — return JSON, never redirect ────────
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    // Called when JWT is missing/invalid on a protected endpoint
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write("{\"success\":false,\"message\":\"Authentication required. Please provide a valid Bearer token.\",\"data\":null}");
                })
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    // Called when JWT is valid but role is insufficient
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write("{\"success\":false,\"message\":\"Access denied. You do not have permission to perform this action.\",\"data\":null}");
                })
            )

            .authorizeHttpRequests(auth -> auth

                // ── FIX (NEW): OPTIONS preflight kabhi bhi auth check se block nahi hona
                // chahiye — browser preflight mein Authorization header kabhi nahi bhejta,
                // isliye ye hamesha permitAll rehna chahiye, protected route ho ya na ho.
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                // ── Fully public endpoints ──────────────────────────────────────
                .requestMatchers(
                    // Auth
                    "/api/auth/register",
                    "/api/auth/login",
                    "/api/auth/refresh",
                    "/api/auth/logout",
                    "/api/auth/health",

                    // Doctor discovery
                    "/api/doctors/search",
                    "/api/doctors/nearby",
                    "/api/doctors/specializations",
                    "/api/doctors/{id:[0-9]+}",
                    "/api/doctors/{id:[0-9]+}/location",
                    "/api/doctors/{id:[0-9]+}/slots",
                    "/api/doctors/{id:[0-9]+}/clinics",

                    // Slots
                    "/api/slots/**",

                    // Ambulance — public subset only
                    "/api/ambulance/available",
                    "/api/ambulance/nearest",
                    "/api/ambulance/{id}",
                    "/api/ambulance/location/{ambulanceId}",

                    // Notification health check
                    "/api/notifications/status",

                    // Guest booking + webhooks + QR
                    "/api/public/**",

                    // WebSocket handshake
                    "/ws/**",

                    // Uploaded profile pictures — publicly viewable (jaise koi bhi normal image URL)
                    "/uploads/**"
                ).permitAll()

                // ── ADMIN-only ──────────────────────────────────────────────────
                .requestMatchers(
                    "/api/auth/admin/**",
                    "/api/ambulance",
                    "/api/ambulance/register"
                ).hasRole("ADMIN")

                // ── Everything else needs a valid JWT ───────────────────────────
                .anyRequest().authenticated()
            )

            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}