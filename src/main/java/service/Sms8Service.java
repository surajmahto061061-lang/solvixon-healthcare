package service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

// SMS8.io ke through appointment-confirmation SMS bhejta hai.
// Isi project mein RazorpayService jo java.net.http.HttpClient use karta hai,
// wahi pattern follow kiya hai — koi naya HTTP library dependency nahi chahiye.
//
// IMPORTANT: SMS fail hone par ye method sirf log karta hai, koi exception
// throw NAHI karta — isliye caller (BookingService) ki transaction/appointment
// status is se kabhi affect nahi hoti. Appointment hamesha CONFIRMED rahegi,
// chahe SMS bheji ja sake ya na ja sake.
@Service
@Slf4j
public class Sms8Service {

    @Value("${sms8.api.url}")
    private String apiUrl;

    @Value("${sms8.api.key}")
    private String apiKey;

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .build();

    /**
     * SMS8 API ko POST karta hai (application/x-www-form-urlencoded body: key, number, message).
     * Fire-and-forget: fail ho to sirf log.error karta hai, exception kabhi upar throw nahi hoti —
     * appointment confirmation flow ko kabhi block/rollback nahi karna.
     */
    public void sendAppointmentConfirmationSms(String number, String message) {
        if (number == null || number.isBlank()) {
            log.info("[SMS8] Skip — patient ka phone number nahi hai");
            return;
        }
        if (apiKey == null || apiKey.isBlank()) {
            log.error("[SMS8] SMS8_API_KEY set nahi hai — SMS skip kar rahe hai");
            return;
        }

        try {
            String form = "key=" + urlEncode(apiKey)
                    + "&number=" + urlEncode(number)
                    + "&message=" + urlEncode(message);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(apiUrl))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                // NOTE: API key kabhi log mein print nahi karni — sirf number aur status.
                log.info("[SMS8] SMS sent — to={}, status={}", maskNumber(number), response.statusCode());
            } else {
                log.error("[SMS8] SMS FAILED — to={}, status={}, body={}",
                        maskNumber(number), response.statusCode(), response.body());
            }
        } catch (Exception e) {
            // Appointment ko is exception se kabhi touch nahi hone dena — bas log karo.
            log.error("[SMS8] SMS FAILED (exception) — to={}, error={}", maskNumber(number), e.getMessage());
        }
    }

    private String urlEncode(String value) {
        return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    // Logs mein poora phone number na dikhe, sirf last 4 digits — privacy ke liye.
    private String maskNumber(String number) {
        if (number.length() <= 4) return "****";
        return "******" + number.substring(number.length() - 4);
    }
}