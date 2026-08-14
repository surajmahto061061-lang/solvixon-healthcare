package controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import service.AuthService;
import service.JwtService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import dto.request.LoginRequest;
import dto.request.PasswordChangeRequest;
import dto.request.RefreshTokenRequest;
import dto.request.RegisterRequest;
import dto.response.ApiResponse;
import dto.response.AuthResponse;
import dto.response.UserProfileResponse;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(ApiResponse.success(authService.register(request)));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.success(authService.login(request)));
    }

    // Fixed: now accepts a dedicated RefreshTokenRequest body instead of (ab)using LoginRequest
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<String>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                jwtService.refreshAccessToken(request.getRefreshToken())));
    }

    // Stateless logout: client drops the token. We return 200 so clients can clean up gracefully.
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<String>> logout() {
        return ResponseEntity.ok(ApiResponse.success("Logged out successfully. Please discard your token."));
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<UserProfileResponse>> profile(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(authService.getProfile(userId)));
    }

    // Profile picture upload — multipart/form-data, field name "file"
    @PostMapping("/profile/picture")
    public ResponseEntity<ApiResponse<UserProfileResponse>> uploadProfilePicture(
            HttpServletRequest request, @RequestParam("file") MultipartFile file) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(authService.updateProfileImage(userId, file)));
    }

    @DeleteMapping("/profile/picture")
    public ResponseEntity<ApiResponse<UserProfileResponse>> removeProfileImage(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(authService.removeProfileImage(userId)));
    }

    @PutMapping("/password")
    public ResponseEntity<ApiResponse<String>> changePassword(
            HttpServletRequest request,
            @Valid @RequestBody PasswordChangeRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        authService.changePassword(userId, body);
        return ResponseEntity.ok(ApiResponse.success("Password changed successfully"));
    }

    @GetMapping("/health")
    public ResponseEntity<ApiResponse<String>> health() {
        return ResponseEntity.ok(ApiResponse.success("Auth Service is UP"));
    }
}