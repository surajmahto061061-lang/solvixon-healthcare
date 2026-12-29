package service;

import org.springframework.stereotype.Service;

import entity.User;
import exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import repository.UserRepository;
import security.JwtUtil;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    public String refreshAccessToken(String refreshToken) {
        // Sirf valid refresh token allowed, access token nahi
        if (!jwtUtil.isTokenValid(refreshToken)
                || !"refresh".equals(jwtUtil.extractType(refreshToken))) {
            throw new UnauthorizedException("Invalid refresh token");
        }

        String email = jwtUtil.extractEmail(refreshToken);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (!user.isActive()) {
            throw new UnauthorizedException("Account is deactivated");
        }

        return jwtUtil.generateToken(user.getId(), user.getEmail(), user.getRole().name());
    }
}