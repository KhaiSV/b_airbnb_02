package com.example.airbnb_clone_02.controller;

import com.example.airbnb_clone_02.model.Booking;
import com.example.airbnb_clone_02.model.Homestay;
import com.example.airbnb_clone_02.service.AirbnbDataService;
import com.example.airbnb_clone_02.service.StripePaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Controller
public class BookingController {

    private final AirbnbDataService dataService;
    private final StripePaymentService stripe;

    public BookingController(AirbnbDataService dataService, StripePaymentService stripe) {
        this.dataService = dataService;
        this.stripe = stripe;
    }

    @GetMapping("/booking/checkout")
    public String checkout(
            @RequestParam UUID homestayId,
            @RequestParam(required = false) String checkIn,
            @RequestParam(required = false) String checkOut,
            @RequestParam(defaultValue = "2") int adults,
            @RequestParam(defaultValue = "0") int children,
            @RequestParam(defaultValue = "0") int infants,
            @RequestParam(defaultValue = "0") int pets,
            Model model
    ) {
        Homestay homestay = dataService.findHomestayById(homestayId)
                .orElseThrow(() -> dataService.isUsingPostgres()
                        ? new ResponseStatusException(HttpStatus.NOT_FOUND, "Homestay not found")
                        : new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Homestay data unavailable"));
        LocalDate inDate = parseOrDefault(checkIn, LocalDate.now().plusDays(7));
        LocalDate outDate = parseOrDefault(checkOut, inDate.plusDays(3));
        if (!outDate.isAfter(inDate)) {
            outDate = inDate.plusDays(1);
        }
        AirbnbDataService.BookingPriceQuote quote = dataService.calculateQuote(homestay, inDate, outDate);

        model.addAttribute("homestay", homestay);
        model.addAttribute("checkIn", inDate.toString());
        model.addAttribute("checkOut", outDate.toString());
        model.addAttribute("adults", Math.max(1, adults));
        model.addAttribute("children", Math.max(0, children));
        model.addAttribute("infants", Math.max(0, infants));
        model.addAttribute("pets", Math.max(0, pets));
        model.addAttribute("quote", quote);
        model.addAttribute("stripeEnabled", stripe.isEnabled());
        return "checkout";
    }

    @PostMapping("/booking/confirm")
    public String confirmBooking(
            @RequestParam UUID homestayId,
            @RequestParam String checkIn,
            @RequestParam String checkOut,
            @RequestParam(defaultValue = "2") int adults,
            @RequestParam(defaultValue = "0") int children,
            @RequestParam(defaultValue = "0") int infants,
            @RequestParam(defaultValue = "0") int pets,
            @RequestParam(defaultValue = "VNPAY") String paymentMethod,
            @RequestParam(defaultValue = "") String noteToHost,
            RedirectAttributes redirectAttributes
    ) {
        try {
            LocalDate inDate = LocalDate.parse(checkIn);
            LocalDate outDate = LocalDate.parse(checkOut);
            boolean payOnline = "STRIPE".equals(paymentMethod) && stripe.isEnabled();
            Booking booking = dataService.createBooking(
                    homestayId, inDate, outDate, adults, children, infants, pets, paymentMethod, noteToHost, payOnline
            );
            if (!payOnline) {
                return "redirect:/booking/success/" + booking.getId();
            }
            // Card payment: send the guest to Stripe's hosted page; the booking stays PENDING until it is paid.
            String base = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
            try {
                StripePaymentService.CheckoutSession session = stripe.createCheckoutSession(
                        booking.getId(), booking.getHomestayTitle(), booking.getTotalMoney(),
                        base + "/booking/stripe/return?bookingId=" + booking.getId() + "&session_id={CHECKOUT_SESSION_ID}",
                        base + "/booking/stripe/cancel?bookingId=" + booking.getId());
                return "redirect:" + session.url();
            } catch (RuntimeException ex) {
                dataService.markPaymentFailed(booking.getId());
                throw ex;
            }
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("bookingError", ex.getMessage());
            return "redirect:" + checkoutUrl(homestayId, checkIn, checkOut, adults, children, infants, pets);
        }
    }

    /** Stripe sends the guest back here after paying; the payment is verified with Stripe before confirming. */
    @GetMapping("/booking/stripe/return")
    public String stripeReturn(@RequestParam UUID bookingId,
                               @RequestParam("session_id") String sessionId,
                               RedirectAttributes redirectAttributes) {
        Optional<Booking> opt = dataService.findBookingById(bookingId).filter(this::isOwnedByCurrentUser);
        if (opt.isEmpty() || !"STRIPE".equals(opt.get().getPaymentMethod()) || !stripe.isEnabled()) {
            return "redirect:/trips";
        }
        Booking booking = opt.get();
        if ("CONFIRMED".equals(booking.getStatus())) {
            return "redirect:/booking/success/" + bookingId;
        }
        try {
            if ("PENDING".equals(booking.getStatus()) && stripe.isPaid(sessionId, bookingId, booking.getTotalMoney())) {
                dataService.updateBookingStatus(bookingId, "CONFIRMED");
                return "redirect:/booking/success/" + bookingId;
            }
            dataService.markPaymentFailed(bookingId);
            redirectAttributes.addFlashAttribute("bookingError", "Thanh toán chưa hoàn tất. Vui lòng thử lại.");
        } catch (StripePaymentService.StripePaymentException ex) {
            // Could not reach Stripe: keep the booking PENDING (its hold expires on its own) and tell the guest.
            redirectAttributes.addFlashAttribute("bookingError", ex.getMessage());
        }
        return "redirect:" + checkoutUrl(booking);
    }

    /** The guest closed Stripe's page without paying. */
    @GetMapping("/booking/stripe/cancel")
    public String stripeCancel(@RequestParam UUID bookingId, RedirectAttributes redirectAttributes) {
        Optional<Booking> opt = dataService.findBookingById(bookingId).filter(this::isOwnedByCurrentUser);
        if (opt.isEmpty() || !"STRIPE".equals(opt.get().getPaymentMethod())) {
            return "redirect:/trips";
        }
        dataService.markPaymentFailed(bookingId);
        redirectAttributes.addFlashAttribute("bookingError", "Bạn đã hủy thanh toán. Chưa có khoản tiền nào bị trừ.");
        return "redirect:" + checkoutUrl(opt.get());
    }

    @GetMapping("/booking/success/{bookingId}")
    public String bookingSuccess(@PathVariable UUID bookingId, Model model) {
        Optional<Booking> opt = dataService.findBookingById(bookingId).filter(this::isOwnedByCurrentUser);
        if (opt.isEmpty()) {
            return "redirect:/trips";
        }
        model.addAttribute("booking", opt.get());
        return "booking-success";
    }

    @GetMapping("/trips")
    public String trips(Model model) {
        List<Booking> all = dataService.getUserBookings();
        model.addAttribute("upcomingBookings", all.stream()
                .filter(b -> "CONFIRMED".equals(b.getStatus()) || "PENDING".equals(b.getStatus()))
                .toList());
        model.addAttribute("completedBookings", all.stream()
                .filter(b -> "COMPLETED".equals(b.getStatus()))
                .toList());
        model.addAttribute("cancelledBookings", all.stream()
                .filter(b -> "CANCELLED".equals(b.getStatus()))
                .toList());
        return "trips";
    }

    @PostMapping("/trips/{bookingId}/cancel")
    public String cancelTrip(@PathVariable UUID bookingId) {
        dataService.findBookingById(bookingId)
                .filter(this::isOwnedByCurrentUser)
                .ifPresent(b -> dataService.updateBookingStatus(bookingId, "CANCELLED"));
        return "redirect:/trips";
    }

    private String checkoutUrl(Booking b) {
        return checkoutUrl(b.getHomestayId(), b.getCheckInDate().toString(), b.getCheckOutDate().toString(),
                b.getGuestAdult(), b.getGuestChild(), b.getGuestInfant(), b.getGuestPet());
    }

    private String checkoutUrl(UUID homestayId, String checkIn, String checkOut,
                               int adults, int children, int infants, int pets) {
        return "/booking/checkout?homestayId=" + homestayId
                + "&checkIn=" + checkIn
                + "&checkOut=" + checkOut
                + "&adults=" + adults
                + "&children=" + children
                + "&infants=" + infants
                + "&pets=" + pets;
    }

    private boolean isOwnedByCurrentUser(Booking booking) {
        return dataService.getCurrentUser().getId().equals(booking.getUserId());
    }

    private LocalDate parseOrDefault(String value, LocalDate fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return LocalDate.parse(value);
        } catch (Exception ignored) {
            return fallback;
        }
    }
}
