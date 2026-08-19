package dto.response;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DoctorResponse {
    private Long id;
    private Long userId;
    private String name;
    private String email;
    private String phone;
    private String specialization;
    private String qualification;
    private Integer experienceYears;
    private String bio;
    private Double consultationFee;
    private Boolean available;
    // True sirf jab doctor ki Razorpay KYC ACTIVATED hai — patient-facing 'available'
    // isi se aur doctor ke apne toggle dono se mil ke decide hota hai.
    private Boolean kycActivated;
    private String approvalStatus;
    private Double latitude;
    private Double longitude;
    private String profileImageUrl;
    private List<ClinicResponse> clinics;
}