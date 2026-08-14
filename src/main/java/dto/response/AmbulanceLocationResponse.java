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
public class AmbulanceLocationResponse {
    private Long ambulanceId;
    private String vehicleNumber;
    private Double latitude;
    private Double longitude;
    private LocalDateTime updatedAt;
}
