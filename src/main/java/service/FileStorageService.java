package service;

import exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// Profile picture files ko local disk par store karta hai (S3/cloud storage
// abhi configure nahi hai is project mein — production mein migrate kar sakte
// hai isi interface ko rakh ke, sirf implementation badalni hogi).
@Service
@Slf4j
public class FileStorageService {

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp"
    );

    /**
     * Profile picture upload karta hai aur uska public-facing URL path return karta hai
     * (e.g. "/uploads/profile-pictures/3f9a1c2b.jpg"). Actual file disk par
     * {uploadDir}/profile-pictures/ mein save hoti hai.
     */
    public String storeProfileImage(MultipartFile file) {
        validate(file);

        try {
            Path targetDir = Paths.get(uploadDir, "profile-pictures").toAbsolutePath().normalize();
            Files.createDirectories(targetDir);

            String extension = extractExtension(file.getOriginalFilename());
            String filename = UUID.randomUUID().toString().replace("-", "") + extension;

            Path targetFile = targetDir.resolve(filename);
            Files.copy(file.getInputStream(), targetFile, StandardCopyOption.REPLACE_EXISTING);

            return "/uploads/profile-pictures/" + filename;
        } catch (IOException e) {
            log.error("Profile picture save failed: {}", e.getMessage());
            throw new BadRequestException("Photo upload fail ho gaya, dobara try karein");
        }
    }

    /** Purani profile picture delete karo (agar exist karti ho) — errors ignore karo, kabhi bhi ye critical path nahi. */
    public void deleteIfExists(String publicUrlPath) {
        if (publicUrlPath == null || publicUrlPath.isBlank()) return;
        try {
            String filename = publicUrlPath.substring(publicUrlPath.lastIndexOf('/') + 1);
            Path file = Paths.get(uploadDir, "profile-pictures", filename).toAbsolutePath().normalize();
            Files.deleteIfExists(file);
        } catch (Exception e) {
            log.warn("Purani profile picture delete nahi ho payi (ignore kar rahe hai): {}", e.getMessage());
        }
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Koi file select nahi ki gayi");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BadRequestException("File 5MB se badi hai — chhoti image use karein");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
            throw new BadRequestException("Sirf JPG, PNG ya WEBP images allowed hain");
        }
    }

    private String extractExtension(String originalFilename) {
        if (originalFilename == null || !originalFilename.contains(".")) return ".jpg";
        String ext = originalFilename.substring(originalFilename.lastIndexOf('.')).toLowerCase();
        // Sirf known-safe extensions allow karo — path traversal / weird filenames se bachne ke liye
        List<String> allowed = List.of(".jpg", ".jpeg", ".png", ".webp");
        return allowed.contains(ext) ? ext : ".jpg";
    }
}