package dto.request;


import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ClinicRequest {

    @NotBlank(message = "Clinic name is required")
    private String name;

    @NotBlank(message = "Address is required")
    private String address;

    private String city;
    private String state;
    private String pincode;

    // Location coordinates — patient map pe track kare
    private Double latitude;
    private Double longitude;

    // Auto-generate kar sakte ho:
    // "https://maps.google.com/?q=lat,lng"
    private String googleMapsLink;

    private String phone;

    // e.g. "Mon-Sat 9AM-6PM"
    private String timings;
}
