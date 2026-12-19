package com.example.airbnb_clone_02;

import com.example.airbnb_clone_02.model.Homestay;
import com.example.airbnb_clone_02.model.SearchFilter;
import com.example.airbnb_clone_02.service.AirbnbDataService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Controller
public class HomeController {

    private static final int SEARCH_PAGE_SIZE = 24;
    private static final int MAP_MAX_PINS = 48;

    private final AirbnbDataService dataService;

    public HomeController(AirbnbDataService dataService) {
        this.dataService = dataService;
    }

    @GetMapping("/")
    public String home(
            @RequestParam(defaultValue = "all") String category,
            @RequestParam(defaultValue = "false") boolean showTotal,
            Model model
    ) {
        model.addAttribute("activeCategory", category);
        model.addAttribute("showTotal", showTotal);
        model.addAttribute("allUtilities", dataService.getAllUtilities());

        if (!"all".equalsIgnoreCase(category)) {
            SearchFilter filter = new SearchFilter();
            filter.setCategory(category);
            filter.setAdults(1);
            List<Homestay> matches = dataService.search(filter);
            model.addAttribute("filteredHomestays", matches.stream().limit(48).toList());
            model.addAttribute("filteredTotalCount", matches.size());
            model.addAttribute("isCategoryFiltered", true);
        } else {
            List<AirbnbDataService.HomeSection> sections = dataService.getHomeSections();
            model.addAttribute("homeSections", sections);
            model.addAttribute("allHomestaysForMap", dataService.getSampleForMap(dataService.getAllHomestays(), MAP_MAX_PINS));
            model.addAttribute("isCategoryFiltered", false);
        }
        return "index";
    }

    @GetMapping("/search")
    public String search(
            @ModelAttribute("filter") SearchFilter filter,
            @RequestParam(defaultValue = "0") int page,
            Model model
    ) {
        List<Homestay> allMatches = dataService.search(filter);
        int totalResults = allMatches.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalResults / SEARCH_PAGE_SIZE));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int fromIdx = safePage * SEARCH_PAGE_SIZE;
        int toIdx = Math.min(totalResults, fromIdx + SEARCH_PAGE_SIZE);
        List<Homestay> pagedResults = allMatches.subList(fromIdx, toIdx);

        model.addAttribute("results", pagedResults);
        model.addAttribute("mapResults", dataService.getSampleForMap(allMatches, MAP_MAX_PINS));
        model.addAttribute("totalResults", totalResults);
        model.addAttribute("currentPage", safePage);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("activeCategory", filter.getCategory() != null ? filter.getCategory() : "all");
        model.addAttribute("showTotal", filter.isShowTotal());
        model.addAttribute("allUtilities", dataService.getAllUtilities());
        model.addAttribute("provinces", List.of(
                "Hà Nội", "Đà Nẵng", "Hội An", "Quảng Nam", "Hưng Yên"
        ));
        return "search";
    }

    @GetMapping("/homestay/{id}")
    public String detail(@PathVariable UUID id, Model model) {
        Homestay homestay = dataService.findHomestayById(id)
                .orElseThrow(() -> dataService.isUsingPostgres()
                        ? new ResponseStatusException(HttpStatus.NOT_FOUND, "Homestay not found")
                        : new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Homestay data unavailable"));
        LocalDate defaultCheckIn = LocalDate.now().plusDays(7);
        LocalDate defaultCheckOut = LocalDate.now().plusDays(10);
        AirbnbDataService.BookingPriceQuote quote =
                dataService.calculateQuote(homestay, defaultCheckIn, defaultCheckOut);

        model.addAttribute("homestay", homestay);
        model.addAttribute("defaultCheckIn", defaultCheckIn.toString());
        model.addAttribute("defaultCheckOut", defaultCheckOut.toString());
        model.addAttribute("quote", quote);
        return "homestay-detail";
    }

    @PostMapping("/homestay/{id}/review")
    public String submitReview(
            @PathVariable UUID id,
            @RequestParam double rating,
            @RequestParam String comment
    ) {
        if (comment != null && !comment.isBlank()) {
            dataService.submitReview(id, rating, comment.trim());
        }
        return "redirect:/homestay/" + id + "#reviews";
    }
}
