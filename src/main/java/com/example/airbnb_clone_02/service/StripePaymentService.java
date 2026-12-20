package com.example.airbnb_clone_02.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Card payments (Visa / Mastercard) through Stripe Checkout, in TEST MODE only.
 *
 * <p>Enabled when STRIPE_SECRET_KEY (in .env or the environment) is a Stripe test key ({@code sk_test_...}).
 * A live key ({@code sk_live_...}) is refused on purpose: this project is a sandbox. Test cards:
 * 4242 4242 4242 4242 (Visa), 5555 5555 5555 4444 (Mastercard), any future expiry date, any CVC.
 *
 * <p>Talks to the Stripe REST API directly (no SDK), so only Spring's {@link RestClient} is needed.
 */
@Service
public class StripePaymentService {

    private static final Logger log = LoggerFactory.getLogger(StripePaymentService.class);
    private static final String TEST_KEY_PREFIX = "sk_test_";

    public record CheckoutSession(String id, String url) {
    }

    /** Thrown when Stripe cannot be reached or rejects a request; the message is safe to show to the guest. */
    public static class StripePaymentException extends RuntimeException {
        public StripePaymentException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private final RestClient client;
    private final boolean enabled;

    @Autowired
    public StripePaymentService(@Value("${STRIPE_SECRET_KEY:}") String secretKey,
                                @Value("${stripe.api-base-url:https://api.stripe.com}") String apiBaseUrl) {
        this(secretKey, apiBaseUrl, RestClient.builder());
    }

    /** Lets tests bind a mock server to the builder. */
    public StripePaymentService(String secretKey, String apiBaseUrl, RestClient.Builder restClientBuilder) {
        String key = secretKey == null ? "" : secretKey.trim();
        if (key.isEmpty()) {
            this.enabled = false;
            this.client = null;
            log.info("Stripe is disabled: STRIPE_SECRET_KEY is not set.");
            return;
        }
        if (!key.startsWith(TEST_KEY_PREFIX)) {
            this.enabled = false;
            this.client = null;
            log.warn("Stripe is disabled: STRIPE_SECRET_KEY is not a test key (it must start with {}).", TEST_KEY_PREFIX);
            return;
        }
        this.enabled = true;
        this.client = restClientBuilder
                .baseUrl(apiBaseUrl)
                .defaultHeader("Authorization", "Bearer " + key)
                .build();
        log.info("Stripe sandbox payments are enabled (test mode).");
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Creates a hosted Checkout page for one payment in VND (a zero-decimal currency: amount is in dong). */
    public CheckoutSession createCheckoutSession(UUID bookingId, String title, long amountVnd,
                                                 String successUrl, String cancelUrl) {
        requireEnabled();
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("mode", "payment");
        form.add("payment_method_types[0]", "card");
        form.add("client_reference_id", bookingId.toString());
        form.add("metadata[bookingId]", bookingId.toString());
        form.add("line_items[0][quantity]", "1");
        form.add("line_items[0][price_data][currency]", "vnd");
        form.add("line_items[0][price_data][unit_amount]", Long.toString(amountVnd));
        form.add("line_items[0][price_data][product_data][name]", title);
        form.add("success_url", successUrl);
        form.add("cancel_url", cancelUrl);
        // Stripe requires 30 minutes to 24 hours; match the booking hold.
        form.add("expires_at", Long.toString(Instant.now().plus(AirbnbDataService.PAYMENT_HOLD).getEpochSecond()));

        try {
            Map<?, ?> body = client.post()
                    .uri("/v1/checkout/sessions")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            if (body == null || body.get("id") == null || body.get("url") == null) {
                throw new StripePaymentException("Stripe trả về dữ liệu không hợp lệ.", null);
            }
            return new CheckoutSession(body.get("id").toString(), body.get("url").toString());
        } catch (RestClientException ex) {
            log.warn("Stripe create session failed: {}", ex.getMessage());
            throw new StripePaymentException("Không thể kết nối cổng thanh toán Stripe. Vui lòng thử lại sau.", ex);
        }
    }

    /**
     * Asks Stripe (server to server) whether the session was really paid, for this booking and this amount.
     * The browser redirect alone is never trusted.
     */
    public boolean isPaid(String sessionId, UUID bookingId, long expectedAmountVnd) {
        requireEnabled();
        if (sessionId == null || !sessionId.matches("cs_[A-Za-z0-9_]+")) {
            return false;
        }
        try {
            Map<?, ?> body = client.get()
                    .uri("/v1/checkout/sessions/{id}", sessionId)
                    .retrieve()
                    .body(Map.class);
            if (body == null) {
                return false;
            }
            Object amount = body.get("amount_total");
            return "paid".equals(body.get("payment_status"))
                    && bookingId.toString().equals(body.get("client_reference_id"))
                    && amount instanceof Number n && n.longValue() == expectedAmountVnd;
        } catch (RestClientException ex) {
            log.warn("Stripe session lookup failed: {}", ex.getMessage());
            throw new StripePaymentException("Không thể xác minh thanh toán với Stripe. Vui lòng thử lại sau.", ex);
        }
    }

    private void requireEnabled() {
        if (!enabled) {
            throw new IllegalStateException("Stripe is not enabled.");
        }
    }
}
