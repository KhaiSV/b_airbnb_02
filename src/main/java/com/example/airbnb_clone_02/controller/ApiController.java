package com.example.airbnb_clone_02.controller;

import com.example.airbnb_clone_02.model.Homestay;
import com.example.airbnb_clone_02.service.AirbnbDataService;
import com.example.airbnb_clone_02.service.CurrencyHelper;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ApiController {

    private final AirbnbDataService dataService;
    private final CurrencyHelper fmt;

    public ApiController(AirbnbDataService dataService, CurrencyHelper fmt) {
        this.dataService = dataService;
        this.fmt = fmt;
    }

    @PostMapping("/wishlist/toggle/{id}")
    public Map<String, Object> toggleWishlist(@PathVariable UUID id) {
        boolean favorite = dataService.toggleFavorite(id);
        int count = dataService.getWishlists().size();
        return Map.of("favorite", favorite, "wishlistCount", count);
    }

    @GetMapping("/homestay/{id}/quote")
    public Map<String, Object> getQuote(
            @PathVariable UUID id,
            @RequestParam String checkIn,
            @RequestParam String checkOut
    ) {
        Optional<Homestay> opt = dataService.findHomestayById(id);
        if (opt.isEmpty()) {
            return Map.of("error", "Not found");
        }
        LocalDate inDate = LocalDate.parse(checkIn);
        LocalDate outDate = LocalDate.parse(checkOut);
        if (!outDate.isAfter(inDate)) {
            return Map.of("error", "Ngày trả phòng phải sau ngày nhận phòng.");
        }
        AirbnbDataService.BookingPriceQuote q = dataService.calculateQuote(opt.get(), inDate, outDate);
        return Map.of(
                "nights", q.nights(),
                "nightlyFormatted", fmt.vnd(q.nightlyPrice()),
                "baseFormatted", fmt.vnd(q.baseAmount()),
                "discountAmount", q.discountAmount(),
                "discountFormatted", fmt.vnd(q.discountAmount()),
                "cleaningFormatted", fmt.vnd(q.cleaningFee()),
                "serviceFormatted", fmt.vnd(q.serviceFee()),
                "totalFormatted", fmt.vnd(q.totalMoney())
        );
    }
}
