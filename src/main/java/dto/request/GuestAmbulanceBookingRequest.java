package dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

// Bina login (guest) patient ambulance book kare — QR/app open karte hi
@Data
public class GuestAmbulanceBookingRequest {

    @NotBlank(message = "Name is required")
    private String patientName;

    @NotBlank(message = "Phone is required")
    private String patientPhone;

    private String patientEmail;

    @NotNull(message = "Ambulance ID is required")
    private Long ambulanceId;

    @NotBlank(message = "Pickup address is required")
    private String pickupAddress;

    @NotNull(message = "Pickup latitude is required")
    private Double pickupLat;

    @NotNull(message = "Pickup longitude is required")
    private Double pickupLng;

    private String destinationAddress;
    private Double destinationLat;
    private Double destinationLng;

    // Emergency notes
    private String notes;
}
