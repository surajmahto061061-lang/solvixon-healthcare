package service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.util.Map;
import java.util.Set;


@Service
@Slf4j
public class FileStorageService {

    @Value("${cloudinary.cloud-name}")
    private String cloudName;

    @Value("${cloudinary.api-key}")
    private String apiKey;

    @Value("${cloudinary.api-secret}")
    private String apiSecret;

    private Cloudinary cloudinary;

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp"
    );
    private static final String CLOUDINARY_FOLDER = "solvixon/profile-pictures";

    @PostConstruct
    public void init() {
        // FIX: Railway (ya kisi bhi env var source) me value paste karte waqt
        // accidentally trailing newline/space aa sakta hai (jaise "Doctor-desk\n")
        // — isse Cloudinary URL banate waqt "Illegal character in path" error
        // aata tha. .trim() se ye hamesha ke liye safe ho gaya, chahe Railway
        // variable me kabhi phir se whitespace aa jaaye.
        cloudinary = new Cloudinary(ObjectUtils.asMap(
                "cloud_name", cloudName != null ? cloudName.trim() : null,
                "api_key", apiKey != null ? apiKey.trim() : null,
                "api_secret", apiSecret != null ? apiSecret.trim() : null,
                "secure", true
        ));
    }

    /**
     * Profile picture Cloudinary par upload karta hai aur uska permanent
     * public HTTPS URL return karta hai (e.g. "https://res.cloudinary.com/.../abc123.jpg").
     */
    @SuppressWarnings("unchecked")
    public String storeProfileImage(MultipartFile file) {
        validate(file);

        try {
            Map<String, Object> uploadResult = cloudinary.uploader().upload(
                    file.getBytes(),
                    ObjectUtils.asMap(
                            "folder", CLOUDINARY_FOLDER,
                            "resource_type", "image",
                            // Auto-resize badi images ko bhi chhota kar deta hai upload ke waqt,
                            // taaki storage/bandwidth zyada na lage
                            "transformation", ObjectUtils.asMap(
                                    "width", 500, "height", 500,
                                    "crop", "limit", "quality", "auto"
                            )
                    )
            );
            String secureUrl = (String) uploadResult.get("secure_url");
            log.info("Profile picture uploaded to Cloudinary: {}", secureUrl);
            return secureUrl;
        } catch (Exception e) {
            log.error("Cloudinary upload failed: {}", e.getMessage());
            throw new BadRequestException("Photo upload fail ho gaya, dobara try karein");
        }
    }

    /** Purani profile picture Cloudinary se delete karo — errors ignore karo, kabhi bhi critical path nahi. */
    public void deleteIfExists(String publicUrl) {
        if (publicUrl == null || publicUrl.isBlank() || !publicUrl.contains("cloudinary.com")) return;
        try {
            String publicId = extractPublicId(publicUrl);
            if (publicId != null) {
                cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
            }
        } catch (Exception e) {
            log.warn("Purani profile picture delete nahi ho payi (ignore kar rahe hai): {}", e.getMessage());
        }
    }

    // Cloudinary URL se public_id nikalta hai — e.g.
    // ".../upload/v123456/solvixon/profile-pictures/abc123.jpg" -> "solvixon/profile-pictures/abc123"
    private String extractPublicId(String url) {
        try {
            String afterUpload = url.substring(url.indexOf("/upload/") + "/upload/".length());
            // version prefix (v1234567/) agar ho to hatao
            if (afterUpload.matches("^v\\d+/.*")) {
                afterUpload = afterUpload.substring(afterUpload.indexOf('/') + 1);
            }
            int dotIndex = afterUpload.lastIndexOf('.');
            return dotIndex > 0 ? afterUpload.substring(0, dotIndex) : afterUpload;
        } catch (Exception e) {
            return null;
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
}