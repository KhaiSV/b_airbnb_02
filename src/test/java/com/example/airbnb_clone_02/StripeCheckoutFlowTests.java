package com.example.airbnb_clone_02;

import com.example.airbnb_clone_02.model.Booking;
import com.example.airbnb_clone_02.model.Homestay;
import com.example.airbnb_clone_02.repository.UserRepository.UserRecord;
import com.example.airbnb_clone_02.service.AirbnbDataService;
import com.example.airbnb_clone_02.service.StripePaymentService;
import com.example.airbnb_clone_02.service.StripePaymentService.CheckoutSession;
import com.example.airbnb_clone_02.service.StripePaymentService.StripePaymentException;
import com.example.airbnb_clone_02.service.UserAccountService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Card payment flow with Stripe mocked: pending booking -> Stripe page -> verified return / cancel. */
@SpringBootTest
class StripeCheckoutFlowTests {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private AirbnbDataService dataService;
    @Autowired
    private UserAccountService accounts;
    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private StripePaymentService stripe;

    private MockMvc mockMvc;
    private MockMvc otherUserMvc;
    private UserRecord user;
    private UserRecord otherUser;
    private Homestay homestay;
    /** Shared by all tests (one Spring context): every test books its own distant dates. */
    private static final java.util.concurrent.atomic.AtomicInteger NEXT_DAY = new java.util.concurrent.atomic.AtomicInteger(900);

    @BeforeEach
    void setup() {
        user = TestUsers.register(accounts, TestUsers.uniqueEmail());
        otherUser = TestUsers.register(accounts, TestUsers.uniqueEmail());
        mockMvc = mvcFor(user);
        otherUserMvc = mvcFor(otherUser);
        homestay = dataService.getAllHomestays().get(0);
        when(stripe.isEnabled()).thenReturn(true);
    }

    @AfterEach
    void cleanup() {
        TestUsers.delete(jdbc, user.id());
        TestUsers.delete(jdbc, otherUser.id());
    }

    private MockMvc mvcFor(UserRecord u) {
        return MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .defaultRequest(get("/").with(authentication(TestUsers.authenticationFor(u))).with(csrf()))
                .build();
    }

    /** Pays with a card: returns the id of the PENDING booking created before redirecting to Stripe. */
    private UUID startCardPayment(LocalDate checkIn) throws Exception {
        when(stripe.createCheckoutSession(any(), anyString(), anyLong(), anyString(), anyString()))
                .thenReturn(new CheckoutSession("cs_test_abc", "https://checkout.stripe.com/c/pay/cs_test_abc"));
        mockMvc.perform(post("/booking/confirm")
                        .param("homestayId", homestay.getId().toString())
                        .param("checkIn", checkIn.toString())
                        .param("checkOut", checkIn.plusDays(2).toString())
                        .param("paymentMethod", "STRIPE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("https://checkout.stripe.com/c/pay/cs_test_abc"));
        ArgumentCaptor<UUID> id = ArgumentCaptor.forClass(UUID.class);
        verify(stripe, atLeastOnce()).createCheckoutSession(id.capture(), anyString(), anyLong(), anyString(), anyString());
        return id.getValue();
    }

    private LocalDate freeDay() {
        return LocalDate.now().plusDays(NEXT_DAY.addAndGet(5));
    }

    @Test
    void cardBookingIsPendingAndHoldsDatesUntilPaid() throws Exception {
        UUID bookingId = startCardPayment(freeDay());

        Booking b = dataService.findBookingById(bookingId).orElseThrow();
        assertEquals("PENDING", b.getStatus());
        assertEquals("PENDING", b.getPaymentStatus());
        assertEquals("STRIPE", b.getPaymentMethod());
        assertNotNull(b.getHoldExpiresAt());
        verify(stripe).createCheckoutSession(eq(bookingId), anyString(), eq(b.getTotalMoney()),
                contains("/booking/stripe/return?bookingId=" + bookingId + "&session_id={CHECKOUT_SESSION_ID}"),
                contains("/booking/stripe/cancel?bookingId=" + bookingId));
    }

    @Test
    void paidReturnConfirmsTheBooking() throws Exception {
        UUID bookingId = startCardPayment(freeDay());
        Booking b = dataService.findBookingById(bookingId).orElseThrow();
        when(stripe.isPaid("cs_test_abc", bookingId, b.getTotalMoney())).thenReturn(true);

        mockMvc.perform(get("/booking/stripe/return").param("bookingId", bookingId.toString()).param("session_id", "cs_test_abc"))
                .andExpect(redirectedUrl("/booking/success/" + bookingId));

        assertEquals("CONFIRMED", b.getStatus());
        assertEquals("SUCCESS", b.getPaymentStatus());
        assertNull(b.getHoldExpiresAt());
    }

    @Test
    void unpaidReturnCancelsTheBooking() throws Exception {
        UUID bookingId = startCardPayment(freeDay());
        when(stripe.isPaid(anyString(), eq(bookingId), anyLong())).thenReturn(false);

        mockMvc.perform(get("/booking/stripe/return").param("bookingId", bookingId.toString()).param("session_id", "cs_test_abc"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/booking/checkout?homestayId=*"))
                .andExpect(flash().attributeExists("bookingError"));

        Booking b = dataService.findBookingById(bookingId).orElseThrow();
        assertEquals("CANCELLED", b.getStatus());
        assertEquals("FAILED", b.getPaymentStatus());
    }

    @Test
    void cancelledOnStripeReleasesTheDates() throws Exception {
        LocalDate day = freeDay();
        UUID bookingId = startCardPayment(day);

        mockMvc.perform(get("/booking/stripe/cancel").param("bookingId", bookingId.toString()))
                .andExpect(redirectedUrlPattern("/booking/checkout?homestayId=*"))
                .andExpect(flash().attributeExists("bookingError"));

        assertEquals("CANCELLED", dataService.findBookingById(bookingId).orElseThrow().getStatus());
        // the same dates can be booked again
        assertDoesNotThrow(() -> startCardPayment(day));
    }

    @Test
    void stripeFailureAtCheckoutCancelsThePendingBookingAndShowsAnError() throws Exception {
        LocalDate day = freeDay();
        when(stripe.createCheckoutSession(any(), anyString(), anyLong(), anyString(), anyString()))
                .thenThrow(new StripePaymentException("Không thể kết nối cổng thanh toán Stripe. Vui lòng thử lại sau.", null));

        mockMvc.perform(post("/booking/confirm")
                        .param("homestayId", homestay.getId().toString())
                        .param("checkIn", day.toString())
                        .param("checkOut", day.plusDays(2).toString())
                        .param("paymentMethod", "STRIPE"))
                .andExpect(redirectedUrlPattern("/booking/checkout?homestayId=*"))
                .andExpect(flash().attribute("bookingError", "Không thể kết nối cổng thanh toán Stripe. Vui lòng thử lại sau."));

        // dates are free again: a second attempt is not rejected as "already booked"
        doReturn(new CheckoutSession("cs_test_abc", "https://checkout.stripe.com/c/pay/cs_test_abc"))
                .when(stripe).createCheckoutSession(any(), anyString(), anyLong(), anyString(), anyString());
        mockMvc.perform(post("/booking/confirm")
                        .param("homestayId", homestay.getId().toString())
                        .param("checkIn", day.toString())
                        .param("checkOut", day.plusDays(2).toString())
                        .param("paymentMethod", "STRIPE"))
                .andExpect(redirectedUrl("https://checkout.stripe.com/c/pay/cs_test_abc"));
    }

    @Test
    void anotherUserCannotConfirmOrCancelMyBooking() throws Exception {
        UUID bookingId = startCardPayment(freeDay());
        when(stripe.isPaid(anyString(), any(), anyLong())).thenReturn(true);

        otherUserMvc.perform(get("/booking/stripe/return").param("bookingId", bookingId.toString()).param("session_id", "cs_test_abc"))
                .andExpect(redirectedUrl("/trips"));
        otherUserMvc.perform(get("/booking/stripe/cancel").param("bookingId", bookingId.toString()))
                .andExpect(redirectedUrl("/trips"));

        assertEquals("PENDING", dataService.findBookingById(bookingId).orElseThrow().getStatus());
    }

    @Test
    void withoutStripeConfiguredTheOldFlowStillWorks() throws Exception {
        when(stripe.isEnabled()).thenReturn(false);
        LocalDate day = freeDay();

        mockMvc.perform(post("/booking/confirm")
                        .param("homestayId", homestay.getId().toString())
                        .param("checkIn", day.toString())
                        .param("checkOut", day.plusDays(2).toString())
                        .param("paymentMethod", "STRIPE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/booking/success/*"));
        verify(stripe, never()).createCheckoutSession(any(), anyString(), anyLong(), anyString(), anyString());
    }
}
