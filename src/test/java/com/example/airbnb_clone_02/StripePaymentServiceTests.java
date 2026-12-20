package com.example.airbnb_clone_02;

import com.example.airbnb_clone_02.service.StripePaymentService;
import com.example.airbnb_clone_02.service.StripePaymentService.CheckoutSession;
import com.example.airbnb_clone_02.service.StripePaymentService.StripePaymentException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Stripe REST calls checked against a mock server: no network, no real key. */
class StripePaymentServiceTests {

    private static final String BASE = "https://api.stripe.com";
    private final UUID bookingId = UUID.randomUUID();

    private StripePaymentService service(String key, RestClient.Builder builder) {
        return new StripePaymentService(key, BASE, builder);
    }

    @Test
    void disabledWithoutKey() {
        assertFalse(service("", RestClient.builder()).isEnabled());
        assertFalse(service("   ", RestClient.builder()).isEnabled());
    }

    @Test
    void liveKeyIsRefused() {
        assertFalse(service("sk_live_abc123", RestClient.builder()).isEnabled());
    }

    @Test
    void testKeyEnablesStripe() {
        assertTrue(service("sk_test_abc123", RestClient.builder()).isEnabled());
    }

    @Test
    void createsCheckoutSessionInVnd() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StripePaymentService stripe = service("sk_test_abc123", builder);

        server.expect(requestTo(BASE + "/v1/checkout/sessions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer sk_test_abc123"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("line_items%5B0%5D%5Bprice_data%5D%5Bcurrency%5D=vnd")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("unit_amount%5D=5970000")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("client_reference_id=" + bookingId)))
                .andRespond(withSuccess("{\"id\":\"cs_test_a1\",\"url\":\"https://checkout.stripe.com/c/pay/cs_test_a1\"}",
                        MediaType.APPLICATION_JSON));

        CheckoutSession session = stripe.createCheckoutSession(bookingId, "Nhà vườn An Hiên", 5_970_000L,
                "http://localhost/ok?session_id={CHECKOUT_SESSION_ID}", "http://localhost/cancel");

        assertEquals("cs_test_a1", session.id());
        assertEquals("https://checkout.stripe.com/c/pay/cs_test_a1", session.url());
        server.verify();
    }

    @Test
    void stripeErrorBecomesFriendlyException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StripePaymentService stripe = service("sk_test_abc123", builder);
        server.expect(requestTo(BASE + "/v1/checkout/sessions")).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThrows(StripePaymentException.class,
                () -> stripe.createCheckoutSession(bookingId, "x", 1000, "http://a", "http://b"));
    }

    @Test
    void paidOnlyWhenStatusBookingAndAmountAllMatch() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StripePaymentService stripe = service("sk_test_abc123", builder);

        String paid = "{\"payment_status\":\"paid\",\"client_reference_id\":\"" + bookingId + "\",\"amount_total\":5970000}";
        String unpaid = "{\"payment_status\":\"unpaid\",\"client_reference_id\":\"" + bookingId + "\",\"amount_total\":5970000}";
        String otherBooking = "{\"payment_status\":\"paid\",\"client_reference_id\":\"" + UUID.randomUUID() + "\",\"amount_total\":5970000}";
        String cheaper = "{\"payment_status\":\"paid\",\"client_reference_id\":\"" + bookingId + "\",\"amount_total\":1000}";
        for (String body : new String[]{paid, unpaid, otherBooking, cheaper}) {
            server.expect(requestTo(BASE + "/v1/checkout/sessions/cs_test_a1"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
        }

        assertTrue(stripe.isPaid("cs_test_a1", bookingId, 5_970_000L));
        assertFalse(stripe.isPaid("cs_test_a1", bookingId, 5_970_000L));
        assertFalse(stripe.isPaid("cs_test_a1", bookingId, 5_970_000L));
        assertFalse(stripe.isPaid("cs_test_a1", bookingId, 5_970_000L));
    }

    @Test
    void malformedSessionIdNeverReachesStripe() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StripePaymentService stripe = service("sk_test_abc123", builder);

        assertFalse(stripe.isPaid("../../v1/customers", bookingId, 1000));
        assertFalse(stripe.isPaid(null, bookingId, 1000));
        server.verify(); // no request was expected, none was made
    }
}
