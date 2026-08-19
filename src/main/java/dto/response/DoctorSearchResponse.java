package dto.response;



import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DoctorSearchResponse {
    private Long id;
    private String name;
    private String specialization;
    private String qualification;
    private Integer experienceYears;
    private Double consultationFee;
    private Boolean available;
    // True sirf jab doctor ki Razorpay KYC ACTIVATED hai — booking allow karne se
    // pehle frontend isko check karke 'KYC Pending' badge dikha sakta hai.
    private Boolean kycActivated;
    private Double latitude;
    private Double longitude;
    private String clinicName;
    private String clinicAddress;
    private String profileImageUrl;

    // Patient ki current location se doctor ki distance (km) — jab lat/lng diya gaya ho
    private Double distanceKm;
}