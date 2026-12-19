package com.example.airbnb_clone_02.controller;

import com.example.airbnb_clone_02.model.CategoryItem;
import com.example.airbnb_clone_02.model.UserProfile;
import com.example.airbnb_clone_02.service.AirbnbDataService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

@ControllerAdvice
public class GlobalModelAdvice {

    private final AirbnbDataService dataService;
    private final boolean googleEnabled;

    public GlobalModelAdvice(AirbnbDataService dataService,
                             ObjectProvider<ClientRegistrationRepository> clientRegistrations) {
        this.dataService = dataService;
        this.googleEnabled = clientRegistrations.getIfAvailable() != null;
    }

    @ModelAttribute("googleEnabled")
    public boolean googleEnabled() {
        return googleEnabled;
    }

    /** True when homestays could not be loaded from the database: templates show an error block instead of the listings. */
    @ModelAttribute("dataUnavailable")
    public boolean dataUnavailable() {
        return !dataService.isUsingPostgres();
    }

    @ModelAttribute("currentUser")
    public UserProfile currentUser() {
        return dataService.getCurrentUser();
    }

    @ModelAttribute("wishlistCount")
    public int wishlistCount() {
        return dataService.getWishlists().size();
    }

    @ModelAttribute("allCategories")
    public List<CategoryItem> allCategories() {
        return dataService.getCategories();
    }
}
