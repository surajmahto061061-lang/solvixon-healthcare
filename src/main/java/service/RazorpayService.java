package service;

import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import exception.BadRequestException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

@Service
public class RazorpayService {

    @Value("${razorpay.key-id}")
    private String keyId;

    @Value("${razorpay.key-secret}")
    private String keySecret;

    @Value("${razorpay.webhook-secret:}")
    private String webhookSecret;

    // Platform charge — 1% of doctor fee (minimum ₹2)
    private static final double PLATFORM_FEE_PERCENT = 1.0;
    private static final double MINIMUM_PLATFORM_FEE = 2.0;
    private static final String ROUTE_BASE_URL = "https://api.razorpay.com/v2/accounts";
    // Without these, a slow/unresponsive Razorpay call can hang forever — and since these
    // calls run inside @Transactional methods, that also holds the DB transaction (and
    // any row locks on bank_details/doctors) open indefinitely, blocking unrelated
    // requests like appointment booking that need to read the same rows.
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .build();

    public String getKeyId() { return keyId; }

    public double calculatePlatformFee(double doctorFee) {
        double fee = doctorFee * PLATFORM_FEE_PERCENT / 100.0;
        return Math.ceil(Math.max(fee, MINIMUM_PLATFORM_FEE)); // round up to nearest rupee
    }

    public double calculateTotalAmount(double doctorFee) {
        return doctorFee + calculatePlatformFee(doctorFee);
    }

    // totalAmount already includes platform fee. If doctorRazorpayAccountId is non-null
    // (i.e. the doctor's KYC/Route linked account is ACTIVATED), a `transfers` line is
    // attached so Razorpay auto-splits doctorShareInRupees to the doctor's linked account
    // at settlement — the platform automatically keeps (totalAmount - doctorShare).
    // `notes` (optional) is stored server-side by Razorpay against the order and can be
    // read back later via fetchOrder() — used by the guest "pay-first" flow to tamper-
    // proof the slotId/patient details (never trust those fields again from the client
    // at verify time; re-read them from Razorpay's own copy of the order).
    public JSONObject createOrder(double totalAmountInRupees, String receipt,
                                   String doctorRazorpayAccountId, Double doctorShareInRupees,
                                   JSONObject notes) {
        try {
            RazorpayClient client = new RazorpayClient(keyId, keySecret);
            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", Math.round(totalAmountInRupees * 100)); // paise
            orderRequest.put("currency", "INR");
            orderRequest.put("receipt", receipt);
            orderRequest.put("payment_capture", 1);
            if (notes != null) {
                orderRequest.put("notes", notes);
            }

            if (doctorRazorpayAccountId != null && doctorShareInRupees != null && doctorShareInRupees > 0) {
                JSONObject transfer = new JSONObject();
                transfer.put("account", doctorRazorpayAccountId);
                transfer.put("amount", Math.round(doctorShareInRupees * 100)); // paise
                transfer.put("currency", "INR");
                transfer.put("on_hold", false);
                JSONArray transfers = new JSONArray();
                transfers.put(transfer);
                orderRequest.put("transfers", transfers);
            }

            com.razorpay.Order order = client.orders.create(orderRequest);
            return new JSONObject(order.toString());
        } catch (RazorpayException e) {
            throw new BadRequestException("Razorpay order create nahi ho paaya: " + e.getMessage());
        }
    }

    public JSONObject createOrder(double totalAmountInRupees, String receipt,
                                   String doctorRazorpayAccountId, Double doctorShareInRupees) {
        return createOrder(totalAmountInRupees, receipt, doctorRazorpayAccountId, doctorShareInRupees, null);
    }

    // Backward-compatible overload — no split (used for ambulance bookings etc. where
    // there's no doctor payee).
    public JSONObject createOrder(double totalAmountInRupees, String receipt) {
        return createOrder(totalAmountInRupees, receipt, null, null, null);
    }

    /** Fetch an order back from Razorpay — used to read its authoritative `notes`. */
    public JSONObject fetchOrder(String orderId) {
        try {
            RazorpayClient client = new RazorpayClient(keyId, keySecret);
            com.razorpay.Order order = client.orders.fetch(orderId);
            return new JSONObject(order.toString());
        } catch (RazorpayException e) {
            throw new BadRequestException("Razorpay order fetch nahi ho paaya: " + e.getMessage());
        }
    }

    /**
     * Refund a captured payment — used when a guest's payment succeeds but their slot
     * was taken by someone else in the meantime (lost the race between order-create and
     * verify). Refunds the full amount so the patient isn't charged for nothing.
     */
    public void refundPayment(String paymentId, long amountInPaise) {
        try {
            RazorpayClient client = new RazorpayClient(keyId, keySecret);
            JSONObject body = new JSONObject();
            body.put("amount", amountInPaise);
            client.payments.refund(paymentId, body);
        } catch (RazorpayException e) {
            // Don't let a refund failure mask the original conflict error — but this
            // absolutely needs manual follow-up, hence ERROR-level intent via exception.
            throw new BadRequestException("Slot ab available nahi hai AND automatic refund fail ho gaya — "
                    + "support ko turant contact karein. (paymentId: " + paymentId + ")");
        }
    }

    public boolean verifyPaymentSignature(String orderId, String paymentId, String signature) {
        try {
            JSONObject options = new JSONObject();
            options.put("razorpay_order_id", orderId);
            options.put("razorpay_payment_id", paymentId);
            options.put("razorpay_signature", signature);
            return Utils.verifyPaymentSignature(options, keySecret);
        } catch (RazorpayException e) {
            return false;
        }
    }

    public boolean verifyWebhookSignature(String payload, String signatureHeader) {
        try {
            return Utils.verifyWebhookSignature(payload, signatureHeader, webhookSecret);
        } catch (RazorpayException e) {
            return false;
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Razorpay Route — doctor bank KYC (linked accounts)
    // NOTE: Route has to be enabled for your Razorpay account first (Razorpay approval
    // required — it's not on by default for new accounts). These calls use plain REST
    // since Route's Account APIs (v2) aren't wrapped by the razorpay-java SDK.
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Step 1 of doctor bank KYC: create a Razorpay linked (sub-merchant) account for the
     * doctor. Returns Razorpay's raw JSON response (contains "id" = the linked account id,
     * and "status": "created" | "under_review" | "needs_clarification" | "activated" | "rejected").
     * Simplified: no PAN/stakeholder, no address — real-world testing showed individual
     * accounts activate purely off bank-account verification (penny-drop) via Step 3.
     */
    public JSONObject createLinkedAccount(String email, String phone, String legalName, String contactName) {
        JSONObject body = new JSONObject();
        body.put("email", email);
        body.put("phone", phone);
        body.put("type", "route");
        body.put("reference_id", "doc_" + System.currentTimeMillis());
        body.put("legal_business_name", legalName);
        body.put("business_type", "individual"); // doctors onboard as individual practitioners
        // FIX: Razorpay "contact_name" sirf alphabets + spaces allow karta hai —
        // doctor ka registered name (jaise "Dr. Rajan Kumar" ya kisi number/special
        // char wale naam) reject ho jaata tha ("may only contain alphabets and
        // spaces"). Ab sanitize karke bhejte hai taaki koi bhi naam crash na kare.
        body.put("contact_name", sanitizeNameForRazorpay(contactName));

        JSONObject profile = new JSONObject();
        profile.put("category", "healthcare");
        profile.put("subcategory", "clinic");

        // FIX: Razorpay Route account create ke liye address REQUIRED hai (API
        // reject karta hai "The addresses field is required" isske bina) — ye
        // pehle tha, kisi edit ke dauraan accidentally hat gaya tha. Ye sirf
        // API validation ke liye dummy address hai — actual KYC verification
        // bank account se hoti hai (penny-drop), is address se nahi.
        JSONObject address = new JSONObject();
        address.put("street1", "India");
        address.put("street2", "India");
        address.put("city", "Delhi");
        address.put("state", "Delhi");
        address.put("postal_code", "110001");
        address.put("country", "IN");
        JSONObject addresses = new JSONObject();
        addresses.put("registered", address);
        profile.put("addresses", addresses);

        body.put("profile", profile);

        return postRoute(ROUTE_BASE_URL, body);
    }

    /**
     * Step 2 of doctor bank KYC: REQUEST the "route" product on the linked account.
     * Per Razorpay's actual documented schema, this call takes ONLY product_name +
     * tnc_accepted — settlement/bank details are NOT accepted here (sending them causes
     * "configuration is/are not required and should not be sent"). It returns a product
     * id (e.g. acc_prd_...) which is what you use for Step 3 below.
     */
    public JSONObject requestRouteProduct(String accountId) {
        JSONObject body = new JSONObject();
        body.put("product_name", "route");
        body.put("tnc_accepted", true);
        return postRoute(ROUTE_BASE_URL + "/" + accountId + "/products", body);
    }

    /**
     * Step 3 of doctor bank KYC: PATCH the product configuration with the actual
     * settlement bank account. This is the call that Razorpay's own "Complete Activation
     * Form" (Bank Account Details step) ultimately performs — IFSC, account number and
     * beneficiary name go here, not in Step 2. Safe to call again if the doctor updates
     * their bank details later (it's an update, not a one-time request).
     */
    public JSONObject updateRouteProductConfiguration(String accountId, String productId,
                                                        String accountNumber, String ifscCode,
                                                        String beneficiaryName) {
        JSONObject settlements = new JSONObject();
        settlements.put("account_number", accountNumber);
        settlements.put("ifsc_code", ifscCode);
        settlements.put("beneficiary_name", beneficiaryName);

        JSONObject body = new JSONObject();
        body.put("settlements", settlements);
        body.put("tnc_accepted", true);

        return patchRoute(ROUTE_BASE_URL + "/" + accountId + "/products/" + productId, body);
    }

    /** Poll Razorpay for the current KYC/activation status of a linked account. */
    public JSONObject fetchAccountStatus(String accountId) {
        try {
            String auth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder()
                    .timeout(REQUEST_TIMEOUT)
                    .uri(URI.create(ROUTE_BASE_URL + "/" + accountId))
                    .header("Authorization", "Basic " + auth)
                    .GET()
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 400) {
                throw new BadRequestException("Razorpay account status fetch fail: " + res.body());
            }
            return new JSONObject(res.body());
        } catch (java.io.IOException | InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BadRequestException("Razorpay se connect nahi ho paaya: " + e.getMessage());
        }
    }

    /** Fetch the current product configuration (includes latest requirements/status). */
    public JSONObject fetchProductConfiguration(String accountId, String productId) {
        try {
            String auth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder()
                    .timeout(REQUEST_TIMEOUT)
                    .uri(URI.create(ROUTE_BASE_URL + "/" + accountId + "/products/" + productId))
                    .header("Authorization", "Basic " + auth)
                    .GET()
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 400) {
                throw new BadRequestException("Razorpay product config fetch fail: " + res.body());
            }
            return new JSONObject(res.body());
        } catch (java.io.IOException | InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BadRequestException("Razorpay se connect nahi ho paaya: " + e.getMessage());
        }
    }

    /**
     * Lists all products on a linked account — used as a recovery path when we know an
     * account has a product (routeProductRequested=true) but lost track of its id
     * locally (e.g. an interrupted request before the id was saved).
     */
    public JSONObject fetchAccountProducts(String accountId) {
        try {
            String auth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder()
                    .timeout(REQUEST_TIMEOUT)
                    .uri(URI.create(ROUTE_BASE_URL + "/" + accountId + "/products"))
                    .header("Authorization", "Basic " + auth)
                    .GET()
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 400) {
                throw new BadRequestException("Razorpay products list fetch fail: " + res.body());
            }
            return new JSONObject(res.body());
        } catch (java.io.IOException | InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BadRequestException("Razorpay se connect nahi ho paaya: " + e.getMessage());
        }
    }

    private JSONObject postRoute(String url, JSONObject body) {
        try {
            String auth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder()
                    .timeout(REQUEST_TIMEOUT)
                    .uri(URI.create(url))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            return parseRouteResponse(res);
        } catch (java.io.IOException | InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BadRequestException("Razorpay se connect nahi ho paaya: " + e.getMessage());
        }
    }

    private JSONObject patchRoute(String url, JSONObject body) {
        try {
            String auth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder()
                    .timeout(REQUEST_TIMEOUT)
                    .uri(URI.create(url))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/json")
                    .method("PATCH", HttpRequest.BodyPublishers.ofString(body.toString()))
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            return parseRouteResponse(res);
        } catch (java.io.IOException | InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BadRequestException("Razorpay se connect nahi ho paaya: " + e.getMessage());
        }
    }

    // Razorpay "contact_name" field sirf alphabets aur spaces allow karta hai —
    // koi bhi aur character (jaise "Dr.", numbers, hyphens, apostrophes) reject
    // ho jaata hai. Ye un sab characters ko hata deta hai, aur extra spaces
    // clean kar deta hai (jaise "Dr.  Rajan   Kumar" -> "Dr Rajan Kumar").
    private String sanitizeNameForRazorpay(String name) {
        if (name == null) return "Doctor";
        String cleaned = name.replaceAll("[^a-zA-Z ]", " ").replaceAll("\\s+", " ").trim();
        return cleaned.isEmpty() ? "Doctor" : cleaned;
    }

    private JSONObject parseRouteResponse(HttpResponse<String> res) {
        JSONObject responseJson = new JSONObject(res.body());
        if (res.statusCode() >= 400) {
            String msg = responseJson.has("error")
                    ? responseJson.getJSONObject("error").optString("description", res.body())
                    : res.body();
            throw new BadRequestException("Razorpay Route error: " + msg);
        }
        return responseJson;
    }
}