package dto.response;

import lombok.Builder;
import lombok.Data;

// Guest (bina login) booking ke baad patient ko dikhne wala response —
// isi me tracking token/id aur live queue position milega
@Data
@Builder
public class GuestBookingResponse {

    private AppointmentResponse appointment;

    // Doctor ke aaj ke queue me is patient se pehle kitne log hai
    private Long patientsAheadInQueue;

    // Patient is ID + phone se apna status track kar sakta hai (bina login)
    private String trackingUrl;

    private String message;
}
