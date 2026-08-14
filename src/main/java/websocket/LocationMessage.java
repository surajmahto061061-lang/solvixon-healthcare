package websocket;


import lombok.Data;

@Data
public class LocationMessage {
    private Long ambulanceId;
    private Double latitude;
    private Double longitude;
    private String timestamp;
}
