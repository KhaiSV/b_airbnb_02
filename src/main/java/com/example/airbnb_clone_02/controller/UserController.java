package com.example.airbnb_clone_02.controller;

import com.example.airbnb_clone_02.security.ReturnUrls;
import com.example.airbnb_clone_02.service.AirbnbDataService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

@Controller
public class UserController {

    private final AirbnbDataService dataService;

    public UserController(AirbnbDataService dataService) {
        this.dataService = dataService;
    }

    @GetMapping("/wishlists")
    public String wishlists(Model model) {
        model.addAttribute("wishlists", dataService.getWishlists());
        return "wishlists";
    }

    @GetMapping("/profile")
    public String profile(@RequestParam(defaultValue = "false") boolean saved, Model model) {
        model.addAttribute("blockedHosts", dataService.getBlockedHosts());
        model.addAttribute("bookingsCount", dataService.getUserBookings().size());
        model.addAttribute("savedSuccess", saved);
        return "profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(
            @RequestParam String firstName,
            @RequestParam String lastName,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String description,
            RedirectAttributes redirectAttributes
    ) {
        try {
            dataService.updateUserProfile(firstName, lastName, email, phone, description);
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("profileError", ex.getMessage());
            return "redirect:/profile";
        }
        return "redirect:/profile?saved=true";
    }

    @PostMapping("/host/{hostId}/block")
    public String toggleBlockHost(
            @PathVariable UUID hostId,
            @RequestParam(defaultValue = "/profile") String returnUrl
    ) {
        dataService.toggleBlockHost(hostId);
        return "redirect:" + sanitizeReturnUrl(returnUrl);
    }

    private String sanitizeReturnUrl(String returnUrl) {
        return ReturnUrls.sanitize(returnUrl);
    }
}
