package com.example.airbnb_clone_02.controller;

import com.example.airbnb_clone_02.model.Booking;
import com.example.airbnb_clone_02.model.Homestay;
import com.example.airbnb_clone_02.service.AirbnbDataService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Controller
@RequestMapping("/host")
public class HostController {

    private final AirbnbDataService dataService;

    public HostController(AirbnbDataService dataService) {
        this.dataService = dataService;
    }

    @GetMapping
    public String hostDashboard(@RequestParam(defaultValue = "false") boolean created, Model model) {
        List<Homestay> allListings = dataService.getAllHomestays();
        List<Homestay> listings = allListings.stream().limit(36).toList();
        List<Booking> hostBookings = dataService.getAllBookingsForHost();
        long totalRevenue = hostBookings.stream()
                .filter(b -> "CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus()))
                .mapToLong(Booking::getTotalMoney)
                .sum();
        long pendingCount = hostBookings.stream()
                .filter(b -> "PENDING".equals(b.getStatus()))
                .count();

        model.addAttribute("listings", listings);
        model.addAttribute("totalListingsCount", allListings.size());
        model.addAttribute("hostBookings", hostBookings);
        model.addAttribute("totalRevenue", totalRevenue);
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("allUtilities", dataService.getAllUtilities());
        model.addAttribute("createdSuccess", created);
        return "host";
    }

    @PostMapping("/listings/create")
    public String createListing(
            @RequestParam String shortTitle,
            @RequestParam(required = false) String longTitle,
            @RequestParam String province,
            @RequestParam String address,
            @RequestParam String type,
            @RequestParam String category,
            @RequestParam long price,
            @RequestParam int guestCapacity,
            @RequestParam int bedroomCount,
            @RequestParam int bedCount,
            @RequestParam int bathroomCount,
            @RequestParam String description,
            @RequestParam(required = false) String coverPhoto,
            @RequestParam(required = false) List<String> utilityNames
    ) {
        dataService.createHostHomestay(
                shortTitle, longTitle, province, address, type, category,
                price, guestCapacity, bedroomCount, bedCount, bathroomCount,
                description, coverPhoto, utilityNames
        );
        return "redirect:/host?created=true";
    }

    @PostMapping("/bookings/{bookingId}/status")
    public String updateStatus(@PathVariable UUID bookingId, @RequestParam String status) {
        dataService.updateBookingStatus(bookingId, status);
        return "redirect:/host";
    }
}
