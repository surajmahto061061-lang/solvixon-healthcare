package dto.request;

import lombok.Data;

import java.time.LocalDate;

@Data
public class ExpectedDischargeRequest {
    private LocalDate expectedDischargeDate;
}