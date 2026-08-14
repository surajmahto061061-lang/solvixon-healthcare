package dto.response;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AmbulanceResponse {
    private Long id;
    private String vehicleNumber;
    private String driverName;
    private String driverPhone;
    private String status;
    private Double latitude;
    private Double longitude;
    private String lastUpdated;
}
