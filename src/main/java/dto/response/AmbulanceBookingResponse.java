package dto.response;



import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AmbulanceBookingResponse {
    private Long id;
    private Long patientId;
    private String patientName;
    private String patientPhone;
    private Long ambulanceId;
    private String vehicleNumber;
    private String driverName;
    private String driverPhone;
    private String pickupAddress;
    private Double pickupLat;
    private Double pickupLng;
    private String status;
    private LocalDateTime requestedAt;
    private LocalDateTime dispatchedAt;
}
