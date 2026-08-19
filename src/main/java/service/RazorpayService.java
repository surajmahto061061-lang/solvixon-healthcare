package service;

import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
@Slf4j
public class RazorpayService {

    @Value("${razorpay.key-id}")
    private String keyId;

    @Value("${razorpay.key-secret}")
    private String keySecret;

    @Value("${razorpay.webhook-secret:}")
    private String webhookSecret;

    // =========================================================
    // PLATFORM FEE
    // =========================================================

    // Platform charge = 1% of doctor fee
    private static final double PLATFORM_FEE_PERCENT = 1.0;

    // Minimum platform fee = ₹2
    private static final double MINIMUM_PLATFORM_FEE = 2.0;

    // Razorpay Route API
    private static final String ROUTE_BASE_URL =
            "https://api.razorpay.com/v2/accounts";

    // =========================================================
    // TIMEOUT CONFIGURATION
    // =========================================================

    private static final Duration CONNECT_TIMEOUT =
            Duration.ofSeconds(10);

    private static final Duration REQUEST_TIMEOUT =
            Duration.ofSeconds(15);

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .build();

    // =========================================================
    // BASIC METHODS
    // =========================================================

    public String getKeyId() {
        return keyId;
    }

    /**
     * Calculate platform fee.
     *
     * Doctor fee = ₹400
     * 1% = ₹4
     * Platform fee = ₹4
     */
    public double calculatePlatformFee(double doctorFee) {

        if (doctorFee <= 0) {
            throw new BadRequestException(
                    "Doctor fee 0 se greater hona chahiye"
            );
        }

        double fee =
                doctorFee * PLATFORM_FEE_PERCENT / 100.0;

        return Math.ceil(
                Math.max(fee, MINIMUM_PLATFORM_FEE)
        );
    }

    /**
     * Doctor fee + platform fee
     */
    public double calculateTotalAmount(double doctorFee) {

        if (doctorFee <= 0) {
            throw new BadRequestException(
                    "Doctor fee 0 se greater hona chahiye"
            );
        }

        return doctorFee + calculatePlatformFee(doctorFee);
    }

    // =========================================================
    // CREATE RAZORPAY ORDER
    // =========================================================

    /**
     * Creates Razorpay order.
     *
     * Example:
     *
     * Doctor fee = ₹400
     * Platform fee = ₹4
     * Patient pays = ₹404
     *
     * Doctor transfer = ₹400
     * Platform keeps = ₹4
     *
     * IMPORTANT:
     * Razorpay amount is always sent in paise.
     *
     * ₹404 = 40400 paise
     */
    public JSONObject createOrder(
            double totalAmountInRupees,
            String receipt,
            String doctorRazorpayAccountId,
            Double doctorShareInRupees,
            JSONObject notes) {

        // -----------------------------------------------------
        // BASIC VALIDATION
        // -----------------------------------------------------

        if (totalAmountInRupees <= 0) {
            throw new BadRequestException(
                    "Total amount 0 se greater hona chahiye"
            );
        }

        if (receipt == null || receipt.isBlank()) {
            throw new BadRequestException(
                    "Razorpay receipt required hai"
            );
        }

        // -----------------------------------------------------
        // CONVERT RUPEES -> PAISE
        // -----------------------------------------------------

        long totalAmountPaise =
                Math.round(totalAmountInRupees * 100);

        // -----------------------------------------------------
        // CREATE ORDER REQUEST
        // -----------------------------------------------------

        JSONObject orderRequest = new JSONObject();

        orderRequest.put(
                "amount",
                totalAmountPaise
        );

        orderRequest.put(
                "currency",
                "INR"
        );

        orderRequest.put(
                "receipt",
                receipt
        );

        orderRequest.put(
                "payment_capture",
                1
        );

        // -----------------------------------------------------
        // NOTES
        // -----------------------------------------------------

        if (notes != null) {
            orderRequest.put(
                    "notes",
                    notes
            );
        }

        // -----------------------------------------------------
        // RAZORPAY ROUTE TRANSFER
        // -----------------------------------------------------

        if (doctorRazorpayAccountId != null
                && !doctorRazorpayAccountId.isBlank()
                && doctorShareInRupees != null
                && doctorShareInRupees > 0) {

            long doctorSharePaise =
                    Math.round(
                            doctorShareInRupees * 100
                    );

            // -------------------------------------------------
            // SAFETY CHECK
            // Doctor share cannot be greater than
            // patient's total payment.
            // -------------------------------------------------

            if (doctorSharePaise > totalAmountPaise) {

                throw new BadRequestException(
                        "Doctor share total payment se zyada nahi ho sakta"
                );
            }

            JSONObject transfer =
                    new JSONObject();

            transfer.put(
                    "account",
                    doctorRazorpayAccountId
            );

            transfer.put(
                    "amount",
                    doctorSharePaise
            );

            transfer.put(
                    "currency",
                    "INR"
            );

            transfer.put(
                    "on_hold",
                    false
            );

            JSONArray transfers =
                    new JSONArray();

            transfers.put(transfer);

            orderRequest.put(
                    "transfers",
                    transfers
            );
        }

        // -----------------------------------------------------
        // RAZORPAY API CALL WITH HARD TIMEOUT
        // -----------------------------------------------------

        return callWithTimeout(() -> {

            RazorpayClient client =
                    new RazorpayClient(
                            keyId,
                            keySecret
                    );

            com.razorpay.Order order =
                    client.orders.create(
                            orderRequest
                    );

            return new JSONObject(
                    order.toString()
            );

        }, "Razorpay order create");
    }

    // =========================================================
    // CREATE ORDER - WITH ROUTE
    // =========================================================

    public JSONObject createOrder(
            double totalAmountInRupees,
            String receipt,
            String doctorRazorpayAccountId,
            Double doctorShareInRupees) {

        return createOrder(
                totalAmountInRupees,
                receipt,
                doctorRazorpayAccountId,
                doctorShareInRupees,
                null
        );
    }

    // =========================================================
    // CREATE ORDER - WITHOUT ROUTE
    // =========================================================

    /**
     * Used when there is no doctor payee.
     *
     * Example:
     * Ambulance booking
     * Other platform payments
     */
    public JSONObject createOrder(
            double totalAmountInRupees,
            String receipt) {

        return createOrder(
                totalAmountInRupees,
                receipt,
                null,
                null,
                null
        );
    }

    // =========================================================
    // FETCH ORDER
    // =========================================================

    /**
     * Fetch order directly from Razorpay.
     *
     * Used to read authoritative Razorpay order notes.
     */
    public JSONObject fetchOrder(
            String orderId) {

        if (orderId == null || orderId.isBlank()) {
            throw new BadRequestException(
                    "Razorpay orderId required hai"
            );
        }

        return callWithTimeout(() -> {

            RazorpayClient client =
                    new RazorpayClient(
                            keyId,
                            keySecret
                    );

            com.razorpay.Order order =
                    client.orders.fetch(
                            orderId
                    );

            return new JSONObject(
                    order.toString()
            );

        }, "Razorpay order fetch");
    }

    // =========================================================
    // REFUND PAYMENT
    // =========================================================

    /**
     * Refund captured payment.
     *
     * Example:
     *
     * Patient payment successful
     * BUT appointment slot kisi aur ne le liya
     *
     * -> Full payment refund
     */
    public void refundPayment(
            String paymentId,
            long amountInPaise) {

        if (paymentId == null || paymentId.isBlank()) {
            throw new BadRequestException(
                    "Payment ID required hai"
            );
        }

        if (amountInPaise <= 0) {
            throw new BadRequestException(
                    "Refund amount invalid hai"
            );
        }

        try {

            callWithTimeout(() -> {

                RazorpayClient client =
                        new RazorpayClient(
                                keyId,
                                keySecret
                        );

                JSONObject body =
                        new JSONObject();

                body.put(
                        "amount",
                        amountInPaise
                );

                client.payments.refund(
                        paymentId,
                        body
                );

                return null;

            }, "Razorpay refund");

        } catch (BadRequestException e) {

            throw new BadRequestException(
                    "Slot ab available nahi hai AND "
                    + "automatic refund fail ho gaya — "
                    + "support ko turant contact karein. "
                    + "(paymentId: "
                    + paymentId
                    + ", reason: "
                    + e.getMessage()
                    + ")"
            );
        }
    }

    // =========================================================
    // VERIFY PAYMENT SIGNATURE
    // =========================================================

    public boolean verifyPaymentSignature(
            String orderId,
            String paymentId,
            String signature) {

        if (orderId == null
                || paymentId == null
                || signature == null) {

            return false;
        }

        try {

            JSONObject options =
                    new JSONObject();

            options.put(
                    "razorpay_order_id",
                    orderId
            );

            options.put(
                    "razorpay_payment_id",
                    paymentId
            );

            options.put(
                    "razorpay_signature",
                    signature
            );

            return Utils.verifyPaymentSignature(
                    options,
                    keySecret
            );

        } catch (RazorpayException e) {

            return false;
        }
    }

    // =========================================================
    // VERIFY WEBHOOK SIGNATURE
    // =========================================================

    public boolean verifyWebhookSignature(
            String payload,
            String signatureHeader) {

        if (payload == null
                || signatureHeader == null
                || webhookSecret == null
                || webhookSecret.isBlank()) {

            return false;
        }

        try {

            return Utils.verifyWebhookSignature(
                    payload,
                    signatureHeader,
                    webhookSecret
            );

        } catch (RazorpayException e) {

            return false;
        }
    }

    // =========================================================
    // RAZORPAY ROUTE
    // DOCTOR BANK KYC / LINKED ACCOUNT
    // =========================================================

    /**
     * Step 1:
     *
     * Create Razorpay linked account for doctor.
     */
    public JSONObject createLinkedAccount(
            String email,
            String phone,
            String legalName,
            String contactName,
            String street1,
            String street2,
            String city,
            String state,
            String postalCode) {

        if (email == null || email.isBlank()) {
            throw new BadRequestException("Doctor email required hai");
        }

        // Razorpay requires 8-15 digits — strip +91 country code if present
        if (phone != null) {
            phone = phone.replaceAll("^\\+91", "").replaceAll("[^0-9]", "");
        }
        if (phone == null || phone.isBlank()) {
            throw new BadRequestException("Doctor phone required hai");
        }

        // Razorpay ke "profile.addresses.registered" object ke fields MANDATORY
        // hain (street1, street2, city, state, postal_code, country) — inhe hataane
        // se "The addresses field is required" error aata hai. Address hardcode
        // nahi karte — doctor ke actual clinic se aata hai (BankDetailsService se).
        if (street1 == null || street1.isBlank()
                || city == null || city.isBlank()
                || state == null || state.isBlank()
                || postalCode == null || postalCode.isBlank()) {
            throw new BadRequestException(
                    "Bank KYC submit karne se pehle apna clinic address (address, city, "
                            + "state, pincode) profile me complete karein — Razorpay ko KYC ke liye ye chahiye.");
        }

        JSONObject body = new JSONObject();

        body.put(
                "email",
                email
        );

        body.put(
                "phone",
                phone
        );

        body.put(
                "type",
                "route"
        );

        body.put(
                "reference_id",
                "doc_" + System.currentTimeMillis()
        );

        body.put(
                "legal_business_name",
                legalName
        );

        body.put(
                "business_type",
                "individual"
        );

        body.put(
                "contact_name",
                sanitizeNameForRazorpay(
                        contactName
                )
        );

        // -----------------------------------------------------
        // PROFILE
        // -----------------------------------------------------

        JSONObject profile =
                new JSONObject();

        profile.put(
                "category",
                "healthcare"
        );

        profile.put(
                "subcategory",
                "clinic"
        );

        // -----------------------------------------------------
        // REGISTERED ADDRESS — doctor ke actual clinic se (hardcoded nahi).
        // Razorpay street2 ko bhi non-blank chahta hai — agar clinic me alag
        // street2 field nahi hai, to street1 hi duplicate kar dete hain.
        // -----------------------------------------------------

        JSONObject address = new JSONObject();

        address.put("street1", street1);
        address.put("street2", (street2 == null || street2.isBlank()) ? street1 : street2);
        address.put("city", city);
        // Razorpay ke docs example me state ALL CAPS format me hai (e.g. "KARNATAKA")
        address.put("state", state.toUpperCase());
        address.put("postal_code", postalCode);
        address.put("country", "IN");

        JSONObject addresses = new JSONObject();
        addresses.put("registered", address);

        profile.put("addresses", addresses);

        body.put(
                "profile",
                profile
        );

        return postRoute(
                ROUTE_BASE_URL,
                body
        );
    }

    // =========================================================
    // REQUEST ROUTE PRODUCT
    // =========================================================

    /**
     * Step 2:
     *
     * Request Route product for linked account.
     */
    public JSONObject requestRouteProduct(
            String accountId) {

        if (accountId == null
                || accountId.isBlank()) {

            throw new BadRequestException(
                    "Razorpay accountId required hai"
            );
        }

        JSONObject body =
                new JSONObject();

        body.put(
                "product_name",
                "route"
        );

        body.put(
                "tnc_accepted",
                true
        );

        return postRoute(
                ROUTE_BASE_URL
                        + "/"
                        + accountId
                        + "/products",
                body
        );
    }

    // =========================================================
    // UPDATE ROUTE PRODUCT CONFIGURATION
    // =========================================================

    /**
     * Step 3:
     *
     * Add doctor's bank account.
     */
    public JSONObject updateRouteProductConfiguration(
            String accountId,
            String productId,
            String accountNumber,
            String ifscCode,
            String beneficiaryName) {

        if (accountId == null
                || accountId.isBlank()) {

            throw new BadRequestException(
                    "Account ID required hai"
            );
        }

        if (productId == null
                || productId.isBlank()) {

            throw new BadRequestException(
                    "Product ID required hai"
            );
        }

        JSONObject settlements =
                new JSONObject();

        settlements.put(
                "account_number",
                accountNumber
        );

        settlements.put(
                "ifsc_code",
                ifscCode
        );

        settlements.put(
                "beneficiary_name",
                beneficiaryName
        );

        JSONObject body =
                new JSONObject();

        body.put(
                "settlements",
                settlements
        );

        body.put(
                "tnc_accepted",
                true
        );

        return patchRoute(
                ROUTE_BASE_URL
                        + "/"
                        + accountId
                        + "/products/"
                        + productId,
                body
        );
    }

    // =========================================================
    // FETCH ACCOUNT STATUS
    // =========================================================

    /**
     * Fetch current Razorpay linked account status.
     */
    public JSONObject fetchAccountStatus(
            String accountId) {

        if (accountId == null
                || accountId.isBlank()) {

            throw new BadRequestException(
                    "Account ID required hai"
            );
        }

        try {

            String auth =
                    Base64.getEncoder()
                            .encodeToString(
                                    (
                                            keyId
                                                    + ":"
                                                    + keySecret
                                    ).getBytes(
                                            StandardCharsets.UTF_8
                                    )
                            );

            HttpRequest req =
                    HttpRequest.newBuilder()
                            .timeout(
                                    REQUEST_TIMEOUT
                            )
                            .uri(
                                    URI.create(
                                            ROUTE_BASE_URL
                                                    + "/"
                                                    + accountId
                                    )
                            )
                            .header(
                                    "Authorization",
                                    "Basic " + auth
                            )
                            .GET()
                            .build();

            HttpResponse<String> res =
                    http.send(
                            req,
                            HttpResponse.BodyHandlers.ofString()
                    );

            if (res.statusCode() >= 400) {

                throw new BadRequestException(
                        "Razorpay account status fetch fail: "
                                + res.body()
                );
            }

            return new JSONObject(
                    res.body()
            );

        } catch (java.io.IOException e) {

            throw new BadRequestException(
                    "Razorpay se connect nahi ho paaya: "
                            + e.getMessage()
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new BadRequestException(
                    "Razorpay account status request interrupted"
            );
        }
    }

    // =========================================================
    // FETCH PRODUCT CONFIGURATION
    // =========================================================

    public JSONObject fetchProductConfiguration(
            String accountId,
            String productId) {

        if (accountId == null
                || accountId.isBlank()) {

            throw new BadRequestException(
                    "Account ID required hai"
            );
        }

        if (productId == null
                || productId.isBlank()) {

            throw new BadRequestException(
                    "Product ID required hai"
            );
        }

        try {

            String auth =
                    Base64.getEncoder()
                            .encodeToString(
                                    (
                                            keyId
                                                    + ":"
                                                    + keySecret
                                    ).getBytes(
                                            StandardCharsets.UTF_8
                                    )
                            );

            HttpRequest req =
                    HttpRequest.newBuilder()
                            .timeout(
                                    REQUEST_TIMEOUT
                            )
                            .uri(
                                    URI.create(
                                            ROUTE_BASE_URL
                                                    + "/"
                                                    + accountId
                                                    + "/products/"
                                                    + productId
                                    )
                            )
                            .header(
                                    "Authorization",
                                    "Basic " + auth
                            )
                            .GET()
                            .build();

            HttpResponse<String> res =
                    http.send(
                            req,
                            HttpResponse.BodyHandlers.ofString()
                    );

            if (res.statusCode() >= 400) {

                throw new BadRequestException(
                        "Razorpay product config fetch fail: "
                                + res.body()
                );
            }

            return new JSONObject(
                    res.body()
            );

        } catch (java.io.IOException e) {

            throw new BadRequestException(
                    "Razorpay se connect nahi ho paaya: "
                            + e.getMessage()
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new BadRequestException(
                    "Razorpay product request interrupted"
            );
        }
    }

    // =========================================================
    // FETCH ACCOUNT PRODUCTS
    // =========================================================

    /**
     * Recovery path:
     *
     * If local DB has routeProductRequested = true
     * but productId lost ho gaya, Razorpay se products
     * dobara fetch kar sakte hain.
     */
    public JSONObject fetchAccountProducts(
            String accountId) {

        if (accountId == null
                || accountId.isBlank()) {

            throw new BadRequestException(
                    "Account ID required hai"
            );
        }

        try {

            String auth =
                    Base64.getEncoder()
                            .encodeToString(
                                    (
                                            keyId
                                                    + ":"
                                                    + keySecret
                                    ).getBytes(
                                            StandardCharsets.UTF_8
                                    )
                            );

            HttpRequest req =
                    HttpRequest.newBuilder()
                            .timeout(
                                    REQUEST_TIMEOUT
                            )
                            .uri(
                                    URI.create(
                                            ROUTE_BASE_URL
                                                    + "/"
                                                    + accountId
                                                    + "/products"
                                    )
                            )
                            .header(
                                    "Authorization",
                                    "Basic " + auth
                            )
                            .GET()
                            .build();

            HttpResponse<String> res =
                    http.send(
                            req,
                            HttpResponse.BodyHandlers.ofString()
                    );

            if (res.statusCode() >= 400) {

                throw new BadRequestException(
                        "Razorpay products list fetch fail: "
                                + res.body()
                );
            }

            return new JSONObject(
                    res.body()
            );

        } catch (java.io.IOException e) {

            throw new BadRequestException(
                    "Razorpay se connect nahi ho paaya: "
                            + e.getMessage()
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new BadRequestException(
                    "Razorpay products request interrupted"
            );
        }
    }

    // =========================================================
    // POST ROUTE
    // =========================================================

    private JSONObject postRoute(
            String url,
            JSONObject body) {

        try {

            String auth =
                    Base64.getEncoder()
                            .encodeToString(
                                    (
                                            keyId
                                                    + ":"
                                                    + keySecret
                                    ).getBytes(
                                            StandardCharsets.UTF_8
                                    )
                            );

            HttpRequest req =
                    HttpRequest.newBuilder()
                            .timeout(
                                    REQUEST_TIMEOUT
                            )
                            .uri(
                                    URI.create(url)
                            )
                            .header(
                                    "Authorization",
                                    "Basic " + auth
                            )
                            .header(
                                    "Content-Type",
                                    "application/json"
                            )
                            .POST(
                                    HttpRequest.BodyPublishers
                                            .ofString(
                                                    body.toString()
                                            )
                            )
                            .build();

            HttpResponse<String> res =
                    http.send(
                            req,
                            HttpResponse.BodyHandlers.ofString()
                    );

            return parseRouteResponse(res);

        } catch (java.io.IOException e) {

            throw new BadRequestException(
                    "Razorpay se connect nahi ho paaya: "
                            + e.getMessage()
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new BadRequestException(
                    "Razorpay Route request interrupted"
            );
        }
    }

    // =========================================================
    // PATCH ROUTE
    // =========================================================

    private JSONObject patchRoute(
            String url,
            JSONObject body) {

        try {

            String auth =
                    Base64.getEncoder()
                            .encodeToString(
                                    (
                                            keyId
                                                    + ":"
                                                    + keySecret
                                    ).getBytes(
                                            StandardCharsets.UTF_8
                                    )
                            );

            HttpRequest req =
                    HttpRequest.newBuilder()
                            .timeout(
                                    REQUEST_TIMEOUT
                            )
                            .uri(
                                    URI.create(url)
                            )
                            .header(
                                    "Authorization",
                                    "Basic " + auth
                            )
                            .header(
                                    "Content-Type",
                                    "application/json"
                            )
                            .method(
                                    "PATCH",
                                    HttpRequest.BodyPublishers
                                            .ofString(
                                                    body.toString()
                                            )
                            )
                            .build();

            HttpResponse<String> res =
                    http.send(
                            req,
                            HttpResponse.BodyHandlers.ofString()
                    );

            return parseRouteResponse(res);

        } catch (java.io.IOException e) {

            throw new BadRequestException(
                    "Razorpay se connect nahi ho paaya: "
                            + e.getMessage()
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new BadRequestException(
                    "Razorpay Route PATCH request interrupted"
            );
        }
    }

    // =========================================================
    // SANITIZE RAZORPAY NAME
    // =========================================================

    /**
     * Razorpay contact_name:
     * only alphabets + spaces
     */
    private String sanitizeNameForRazorpay(
            String name) {

        if (name == null) {
            return "Doctor";
        }

        String cleaned =
                name
                        .replaceAll(
                                "[^a-zA-Z ]",
                                " "
                        )
                        .replaceAll(
                                "\\s+",
                                " "
                        )
                        .trim();

        return cleaned.isEmpty()
                ? "Doctor"
                : cleaned;
    }

    // =========================================================
    // PARSE ROUTE RESPONSE
    // =========================================================

    private JSONObject parseRouteResponse(
            HttpResponse<String> res) {

        JSONObject responseJson =
                new JSONObject(
                        res.body()
                );

        if (res.statusCode() >= 400) {

            log.error("[Razorpay Route] {} response: {}", res.statusCode(), res.body());

            String msg =
                    responseJson.has("error")
                            ? responseJson
                                    .getJSONObject("error")
                                    .optString(
                                            "description",
                                            res.body()
                                    )
                            : res.body();

            throw new BadRequestException(
                    "Razorpay Route error: "
                            + msg
            );
        }

        return responseJson;
    }

    // =========================================================
    // COMMON RAZORPAY TIMEOUT WRAPPER
    // =========================================================

    /**
     * Runs blocking Razorpay SDK call on a separate thread.
     *
     * Maximum wait = REQUEST_TIMEOUT
     *
     * This prevents a slow/hanging Razorpay SDK call from
     * blocking the application request indefinitely.
     */
    private JSONObject callWithTimeout(
            java.util.concurrent.Callable<JSONObject> call,
            String action) {

        CompletableFuture<JSONObject> future =
                CompletableFuture.supplyAsync(() -> {

                    try {

                        return call.call();

                    } catch (Exception e) {

                        throw new CompletionException(e);
                    }
                });

        try {

            return future.get(
                    REQUEST_TIMEOUT.getSeconds(),
                    TimeUnit.SECONDS
            );

        } catch (TimeoutException e) {

            future.cancel(true);

            throw new BadRequestException(
                    action
                            + " timed out after "
                            + REQUEST_TIMEOUT.getSeconds()
                            + "s"
            );

        } catch (ExecutionException e) {

            Throwable cause =
                    e.getCause() != null
                            ? e.getCause()
                            : e;

            Throwable rootCause =
                    cause.getCause() != null
                            ? cause.getCause()
                            : cause;

            throw new BadRequestException(
                    action
                            + " fail ho gaya: "
                            + rootCause.getMessage()
            );

        } catch (InterruptedException e) {

            future.cancel(true);

            Thread.currentThread().interrupt();

            throw new BadRequestException(
                    action
                            + " interrupted"
            );
        }
    }
}