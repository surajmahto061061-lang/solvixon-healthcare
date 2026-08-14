package dto.response;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SlotSummaryResponse {
    private String hour;
    private Integer totalSlots;
    private Integer bookedSlots;
    private Integer availableSlots;
}
