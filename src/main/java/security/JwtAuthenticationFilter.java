package security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getRequestURI();

        // FIX: Public paths ke liye token processing skip karo completely.
        // Agar token present bhi ho aur invalid bhi ho — public endpoints
        // par authenticationEntryPoint fire nahi hona chahiye.
        // SecurityConfig mein permitAll hai — filter bhi skip karo.
        if (isPublicPath(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        if (!jwtUtil.isTokenValid(token)) {
            filterChain.doFilter(request, response);
            return;
        }

        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String email = jwtUtil.extractEmail(token);
            Long userId  = jwtUtil.extractUserId(token);
            String role  = jwtUtil.extractRole(token);

            request.setAttribute("userId", userId);

            var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
            var authToken   = new UsernamePasswordAuthenticationToken(email, null, authorities);
            authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authToken);
        }

        filterChain.doFilter(request, response);
    }

    // Public paths — token processing bilkul skip karo
    private boolean isPublicPath(String path) {
        return path.startsWith("/api/public/")
                || path.equals("/api/auth/login")
                || path.equals("/api/auth/register")
                || path.equals("/api/auth/refresh")
                || path.equals("/api/auth/logout")
                || path.equals("/api/auth/health")
                || path.startsWith("/api/slots/")
                || path.startsWith("/ws/")
                || path.startsWith("/api/ambulance/available")
                || path.startsWith("/api/ambulance/nearest")
                || path.startsWith("/api/ambulance/location/")
                || path.startsWith("/api/doctors/search")
                || path.startsWith("/api/doctors/specializations")
                || path.startsWith("/api/notifications/status");
    }
}