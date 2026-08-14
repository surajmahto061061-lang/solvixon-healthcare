package dto.request;

import lombok.Data;

@Data
public class LabTestResultRequest {
    private String resultSummary;
    private String reportUrl;
}
