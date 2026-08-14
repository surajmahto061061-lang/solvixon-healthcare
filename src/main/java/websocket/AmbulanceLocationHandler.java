package websocket;

import lombok.RequiredArgsConstructor;
import service.AmbulanceService;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
public class AmbulanceLocationHandler {

    private final AmbulanceService ambulanceService;

    @MessageMapping("/location.update")
    @SendTo("/topic/ambulance/all")
    public LocationMessage updateLocation(LocationMessage message) {
        // Broadcast to all subscribers
        return message;
    }
}
