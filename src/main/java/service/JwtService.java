package service;

import org.springframework.stereotype.Service;

import entity.User;
import lombok.RequiredArgsConstructor;
import repository.UserRepository;
import security.JwtUtil;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    public String refreshAccessToken(String refreshToken) {
        if (!jwtUtil.isTokenValid(refreshToken)) {
            throw new RuntimeException("Invalid refresh token");
        }
        String email = jwtUtil.extractEmail(refreshToken);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        return jwtUtil.generateToken(user.getId(), user.getEmail(), user.getRole().name());
    }
}
