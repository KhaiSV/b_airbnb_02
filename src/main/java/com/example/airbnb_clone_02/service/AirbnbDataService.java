package com.example.airbnb_clone_02.service;

import com.example.airbnb_clone_02.model.*;
import com.example.airbnb_clone_02.repository.PostgresHomestayRepository;
import com.example.airbnb_clone_02.security.AppPrincipal;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
// import org.springframework.boot.autoconfigure.web.WebProperties.Resources.Chain.Strategy;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

@Service
public class AirbnbDataService {

    /** How long an unpaid online-payment booking keeps its dates (Stripe Checkout sessions last at least 30 minutes). */
    public static final Duration PAYMENT_HOLD = Duration.ofMinutes(31);

    private static final Logger log = LoggerFactory.getLogger(AirbnbDataService.class);

    private final List<CategoryItem> categories = new ArrayList<>();
    private final List<UtilityItem> allUtilities = new ArrayList<>();
    private final List<HostProfile> hosts = new ArrayList<>();
    private final List<Homestay> homestays = new CopyOnWriteArrayList<>();
    private final List<Booking> bookings = new CopyOnWriteArrayList<>();

    private static final String REQUEST_ATTR_CURRENT_USER = AirbnbDataService.class.getName() + ".currentUser";
    private static final UUID GUEST_ID = new UUID(0L, 0L);

    private final PostgresHomestayRepository postgresRepository;
    private final UserAccountService accounts;
    /** Sample user used only to seed demo bookings; real users come from the session via {@link #getCurrentUser()}. */
    private UserProfile demoUser;
    private volatile boolean usingPostgres = false;

    public AirbnbDataService(@Autowired(required = false) PostgresHomestayRepository postgresRepository,
                             UserAccountService accounts) {
        this.postgresRepository = postgresRepository;
        this.accounts = accounts;
    }

    @PostConstruct
    public void init() {
        initCategories();
        initUtilities();
        initCurrentUser();
        initHosts();
        loadHomestaysFromDatabase();
    }

    /** True once the homestay list has been loaded from PostgreSQL; false means pages show an error block. */
    public boolean isUsingPostgres() {
        return usingPostgres;
    }

    /**
     * Loads homestays from PostgreSQL. There is no sample-data fallback: if the DB is unreachable or empty
     * the list stays empty and {@link #isUsingPostgres()} is false.
     */
    private synchronized void loadHomestaysFromDatabase() {
        if (usingPostgres) {
            return;
        }
        if (postgresRepository == null || !postgresRepository.isDatabaseAvailable()) {
            log.warn("PostgreSQL unavailable; no homestays loaded. Pages will show an error placeholder.");
            return;
        }
        List<Homestay> dbRows;
        try {
            dbRows = postgresRepository.findAllHomestays(hosts, allUtilities);
        } catch (RuntimeException ex) {
            log.warn("Could not read homestays from PostgreSQL: {}", ex.getMessage());
            return;
        }
        if (dbRows.isEmpty()) {
            log.warn("PostgreSQL is reachable but the homestay table is empty; no homestays loaded.");
            return;
        }
        homestays.clear();
        homestays.addAll(dbRows);
        if (bookings.isEmpty()) {
            initBookings();
        }
        usingPostgres = true;
        log.info("Loaded {} homestays from local PostgreSQL database 'airbnb_clone_02'.", dbRows.size());
    }

    /** Retries loading in the background so the app recovers when the DB comes back, without a restart. */
    @Scheduled(fixedDelay = 15_000, initialDelay = 15_000)
    public void retryLoadWhenUnavailable() {
        if (!usingPostgres) {
            loadHomestaysFromDatabase();
        }
    }

    private void initCategories() {
        categories.add(new CategoryItem("all", "Tất cả", "fa-solid fa-border-all"));
        // categories.add(new CategoryItem("icons", "Biểu tượng", "fa-solid fa-ticket"));
        // categories.add(new CategoryItem("pool", "Hồ bơi tuyệt vời", "fa-solid fa-water-ladder"));
        // categories.add(new CategoryItem("beach", "Bãi biển", "fa-solid fa-umbrella-beach"));
        // categories.add(new CategoryItem("view", "Khung cảnh tuyệt vời", "fa-solid fa-mountain-sun"));
        // categories.add(new CategoryItem("cabin", "Cabin", "fa-solid fa-house-chimney"));
        // categories.add(new CategoryItem("heritage", "Di sản", "fa-solid fa-landmark"));
        // categories.add(new CategoryItem("mountain", "Núi cao", "fa-solid fa-mountain"));
        // categories.add(new CategoryItem("camping", "Khu cắm trại", "fa-solid fa-campground"));
        // categories.add(new CategoryItem("city", "Thành phố nổi tiếng", "fa-solid fa-city"));
    }

    private void initUtilities() {
        allUtilities.add(util("Wi-Fi tốc độ cao", "fa-solid fa-wifi", "Kết nối", "Tốc độ 300 Mbps phù hợp làm việc từ xa"));
        allUtilities.add(util("Hồ bơi riêng", "fa-solid fa-water-ladder", "Ngoài trời", "Hồ bơi nước mặn dọn dẹp hằng ngày"));
        allUtilities.add(util("Bếp đầy đủ tiện nghi", "fa-solid fa-kitchen-set", "Bếp & Ăn uống", "Bếp từ, lò vi sóng, dụng cụ nấu ăn & gia vị"));
        allUtilities.add(util("Máy lạnh hai chiều", "fa-solid fa-snowflake", "Nhiệt độ", "Điều hòa nhiệt độ cho từng phòng ngủ"));
        allUtilities.add(util("Chỗ đỗ xe miễn phí", "fa-solid fa-square-parking", "Đỗ xe", "Bãi đỗ ô tô rộng rãi ngay trong khuôn viên"));
        allUtilities.add(util("Tự nhận phòng", "fa-solid fa-key", "Nhận phòng", "Khóa cửa thông minh với mã PIN riêng 24/7"));
        allUtilities.add(util("Ban công nhìn ra cảnh đẹp", "fa-solid fa-sun", "Không gian", "Ban công thoáng đãng ngắm bình minh & hoàng hôn"));
        allUtilities.add(util("Bồn tắm thư giãn", "fa-solid fa-bath", "Phòng tắm", "Bồn tắm đá tự nhiên & tinh dầu thảo mộc"));
        allUtilities.add(util("Máy giặt & máy sấy", "fa-solid fa-shirt", "Tiện ích", "Giặt ủi miễn phí ngay trong căn hộ"));
        allUtilities.add(util("Cho phép thú cưng", "fa-solid fa-paw", "Quy định", "Chào đón chó mèo dưới 15kg"));
    }

    private UtilityItem util(String name, String icon, String category, String description) {
        return new UtilityItem(UUID.randomUUID(), name, icon, category, description);
    }

    private void initCurrentUser() {
        demoUser = new UserProfile(
                UUID.fromString("11111111-1111-1111-1111-111111111111"),
                "minhanh.nguyen",
                "Minh Anh",
                "Nguyễn",
                "minhanh@airbnb-vn.demo",
                "0905 123 456",
                "",
                "Yêu thích du lịch khám phá di sản miền Trung, kiến trúc gỗ và những ngôi nhà nhỏ giữa rừng thông Đà Lạt.",
                2022,
                true,
                true
        );
    }

    private void initHosts() {
        hosts.add(new HostProfile(
                UUID.fromString("22222222-2222-2222-2222-222222222201"),
                UUID.fromString("33333333-3333-3333-3333-333333333301"),
                "Thanh Thảo",
                "",
                "Kiến trúc sư tại Cố đô Huế, đam mê bảo tồn nhà vườn truyền thống kết hợp tiện nghi nghỉ dưỡng hiện đại.",
                true, "Chủ nhà siêu cấp", 4.94, 186, 5, 99, "Trong vòng 1 giờ"
        ));
        hosts.add(new HostProfile(
                UUID.fromString("22222222-2222-2222-2222-222222222202"),
                UUID.fromString("33333333-3333-3333-3333-333333333302"),
                "Quốc Bảo",
                "",
                "Quản lý chuỗi biệt thự biển cao cấp tại Đà Nẵng & Phú Quốc. Luôn sẵn sàng gợi ý hải sản địa phương ngon nhất.",
                true, "Chủ nhà siêu cấp", 4.91, 242, 6, 98, "Trong vòng 30 phút"
        ));
        hosts.add(new HostProfile(
                UUID.fromString("22222222-2222-2222-2222-222222222203"),
                UUID.fromString("33333333-3333-3333-3333-333333333303"),
                "Hải Yến",
                "",
                "Chủ nhà gỗ Đà Lạt & Sa Pa. Mình thích pha cà phê rang mộc và chuẩn bị hoa tươi mỗi sáng đón khách.",
                true, "Chủ nhà siêu cấp", 4.96, 134, 4, 100, "Trong vòng 15 phút"
        ));
        hosts.add(new HostProfile(
                UUID.fromString("22222222-2222-2222-2222-222222222204"),
                UUID.fromString("33333333-3333-3333-3333-333333333304"),
                "Đức Minh",
                "",
                "Host tại phố cổ Hội An & Hà Nội, luôn chào đón bạn với trà sen ấm và bản đồ ẩm thực địa phương.",
                false, "Chủ nhà thân thiện", 4.82, 67, 2, 95, "Trong vòng 2 giờ"
        ));
    }

    private void initBookings() {
        if (homestays.isEmpty()) {
            return;
        }
        Homestay firstStay = homestays.get(0);
        Booking upcoming = new Booking();
        upcoming.setId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaa0001"));
        upcoming.setBookingCode("AB-2026-8841");
        upcoming.setHomestayId(firstStay.getId());
        upcoming.setHomestayTitle(firstStay.getLongTitle());
        upcoming.setHomestayCoverPhoto(firstStay.getCoverPhoto());
        upcoming.setHomestayProvince(firstStay.getProvince());
        upcoming.setHostName(firstStay.getHost() != null ? firstStay.getHost().getFullName() : "Chủ nhà Airbnb");
        upcoming.setUserId(demoUser.getId());
        upcoming.setGuestName(demoUser.getFullName());
        upcoming.setCheckInDate(LocalDate.now().plusDays(12));
        upcoming.setCheckOutDate(LocalDate.now().plusDays(15));
        upcoming.setNights(3);
        upcoming.setNightlyPrice(firstStay.getEffectivePrice());
        upcoming.setCleaningFee(firstStay.getCleaningFee());
        upcoming.setServiceFee(Math.round(firstStay.getEffectivePrice() * 3 * 0.10));
        upcoming.setDiscountAmount(0);
        upcoming.setTotalMoney(firstStay.getEffectivePrice() * 3 + firstStay.getCleaningFee() + upcoming.getServiceFee());
        upcoming.setGuestAdult(2);
        upcoming.setGuestChild(1);
        upcoming.setStatus("CONFIRMED");
        upcoming.setPaymentMethod("VNPAY");
        upcoming.setPaymentStatus("SUCCESS");
        upcoming.setNoteToHost("Gia đình mình dự kiến đến khoảng 14h30 chiều ạ.");
        upcoming.setCreatedAtDisplay("01/12/2026");
        bookings.add(upcoming);

        Homestay secondStay = homestays.get(Math.min(12, homestays.size() - 1));
        Booking completed = new Booking();
        completed.setId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaa0002"));
        completed.setBookingCode("AB-2026-6104");
        completed.setHomestayId(secondStay.getId());
        completed.setHomestayTitle(secondStay.getLongTitle());
        completed.setHomestayCoverPhoto(secondStay.getCoverPhoto());
        completed.setHomestayProvince(secondStay.getProvince());
        completed.setHostName(secondStay.getHost() != null ? secondStay.getHost().getFullName() : "Chủ nhà Airbnb");
        completed.setUserId(demoUser.getId());
        completed.setGuestName(demoUser.getFullName());
        completed.setCheckInDate(LocalDate.now().minusDays(28));
        completed.setCheckOutDate(LocalDate.now().minusDays(25));
        completed.setNights(3);
        completed.setNightlyPrice(secondStay.getEffectivePrice());
        completed.setCleaningFee(secondStay.getCleaningFee());
        completed.setServiceFee(Math.round(secondStay.getEffectivePrice() * 3 * 0.10));
        completed.setDiscountAmount(0);
        completed.setTotalMoney(secondStay.getEffectivePrice() * 3 + secondStay.getCleaningFee() + completed.getServiceFee());
        completed.setGuestAdult(2);
        completed.setStatus("COMPLETED");
        completed.setPaymentMethod("MOMO");
        completed.setPaymentStatus("SUCCESS");
        completed.setNoteToHost("Cảm ơn chủ nhà rất nhiều!");
        completed.setCreatedAtDisplay("02/11/2026");
        bookings.add(completed);

        Homestay thirdStay = homestays.get(Math.min(6, homestays.size() - 1));
        Booking pendingHost = new Booking();
        pendingHost.setId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaa0003"));
        pendingHost.setBookingCode("AB-2026-9012");
        pendingHost.setHomestayId(thirdStay.getId());
        pendingHost.setHomestayTitle(thirdStay.getLongTitle());
        pendingHost.setHomestayCoverPhoto(thirdStay.getCoverPhoto());
        pendingHost.setHomestayProvince(thirdStay.getProvince());
        pendingHost.setHostName(thirdStay.getHost() != null ? thirdStay.getHost().getFullName() : "Chủ nhà Airbnb");
        pendingHost.setUserId(UUID.randomUUID());
        pendingHost.setGuestName("Hoàng Nam Trần");
        pendingHost.setCheckInDate(LocalDate.now().plusDays(20));
        pendingHost.setCheckOutDate(LocalDate.now().plusDays(24));
        pendingHost.setNights(4);
        pendingHost.setNightlyPrice(thirdStay.getEffectivePrice());
        pendingHost.setCleaningFee(thirdStay.getCleaningFee());
        pendingHost.setServiceFee(Math.round(thirdStay.getEffectivePrice() * 4 * 0.10));
        pendingHost.setDiscountAmount(0);
        pendingHost.setTotalMoney(thirdStay.getEffectivePrice() * 4 + thirdStay.getCleaningFee() + pendingHost.getServiceFee());
        pendingHost.setGuestAdult(4);
        pendingHost.setGuestChild(2);
        pendingHost.setStatus("PENDING");
        pendingHost.setPaymentMethod("BANK_TRANSFER");
        pendingHost.setPaymentStatus("PENDING");
        pendingHost.setNoteToHost("Nhóm mình có trẻ nhỏ, xin hỗ trợ thêm nôi em bé.");
        pendingHost.setCreatedAtDisplay("02/12/2026");
        bookings.add(pendingHost);
    }

    // --- Queries ---

    public List<CategoryItem> getCategories() {
        return categories;
    }

    public List<UtilityItem> getAllUtilities() {
        return allUtilities;
    }

    /**
     * The user of the current request: read from the SecurityContext (form or Google) with the profile loaded from the DB,
     * cached on the request to avoid querying again. Not logged in means a guest profile (loggedIn = false).
     */
    public UserProfile getCurrentUser() {
        ServletRequestAttributes attrs = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes sra
                ? sra : null;
        if (attrs != null && attrs.getAttribute(REQUEST_ATTR_CURRENT_USER, RequestAttributes.SCOPE_REQUEST) instanceof UserProfile cached) {
            return cached;
        }

        UserProfile profile = null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof AppPrincipal principal) {
            try {
                profile = accounts.findProfile(principal.getUserId()).orElse(null);
            } catch (DataAccessException ex) {
                log.warn("Cannot load current user profile: {}", ex.getMessage());
            }
        }
        if (profile == null) {
            profile = guestProfile();
        }
        if (attrs != null) {
            attrs.setAttribute(REQUEST_ATTR_CURRENT_USER, profile, RequestAttributes.SCOPE_REQUEST);
        }
        return profile;
    }

    private UserProfile guestProfile() {
        return new UserProfile(GUEST_ID, "guest", "", "", "", "", "", "", 0, false, false);
    }

    public List<HostProfile> getHosts() {
        return hosts;
    }

    public List<Homestay> getAllHomestays() {
        return homestays.stream()
                .filter(h -> h.getHost() == null || !h.getHost().isBlocked())
                .collect(Collectors.toList());
    }

    public List<Homestay> getHomestaysByProvince(String province) {
        return getAllHomestays().stream()
                .filter(h -> province.equalsIgnoreCase(h.getProvince()))
                .collect(Collectors.toList());
    }

    public List<Homestay> getOtherDestinationHomestays() {
        Set<String> mainProvinces = Set.of("Thành phố Huế", "Đà Nẵng", "Hà Nội");
        return getAllHomestays().stream()
                .filter(h -> !mainProvinces.contains(h.getProvince()))
                .collect(Collectors.toList());
    }

    public List<HomeSection> getHomeSections() {
        List<Homestay> all = getAllHomestays();
        Map<String, List<Homestay>> byProvince = new LinkedHashMap<>();
        for (Homestay h : all) {
            byProvince.computeIfAbsent(h.getProvince(), k -> new ArrayList<>()).add(h);
        }

        List<Map.Entry<String, List<Homestay>>> sorted = byProvince.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()))
                .toList();

        List<HomeSection> sections = new ArrayList<>();
        for (int i = 0; i < sorted.size() && sections.size() < 3; i++) {
            String prov = sorted.get(i).getKey();
            List<Homestay> items = sorted.get(i).getValue().stream().limit(14).toList();
            String title = switch (prov) {
                case "Hà Nội" -> "Nơi ở được ưa chuộng tại Hà Nội";
                case "Đà Nẵng" -> "Biệt thự & Căn hộ tại Đà Nẵng";
                case "Hội An · Quảng Nam" -> "Khám phá Phố Cổ Hội An & Quảng Nam";
                case "Thành phố Huế" -> "Nơi ở được yêu thích tại Thành phố Huế";
                case "Đà Lạt" -> "Nhà gỗ & Săn mây tại Đà Lạt";
                default -> "Chỗ ở nổi bật tại " + prov;
            };
            String query = prov.contains("Hội An") ? "Hội An" : prov;
            sections.add(new HomeSection(title, query, items));
        }

        List<Homestay> discountedOrTop = all.stream()
                .filter(h -> h.hasDiscount() || h.getStar() >= 4.95)
                .limit(14)
                .toList();
        if (!discountedOrTop.isEmpty()) {
            sections.add(new HomeSection("Ưu đãi giá tốt & Đánh giá hàng đầu", "", discountedOrTop));
        }
        return sections;
    }

    public List<Homestay> getSampleForMap(List<Homestay> source, int maxPins) {
        if (source == null || source.size() <= maxPins) {
            return source != null ? source : List.of();
        }
        List<Homestay> sampled = new ArrayList<>();
        int step = Math.max(1, source.size() / maxPins);
        for (int i = 0; i < source.size() && sampled.size() < maxPins; i += step) {
            sampled.add(source.get(i));
        }
        return sampled;
    }

    public void deleteHomestay(UUID homestayId) {
        homestays.removeIf(h -> h.getId().equals(homestayId));
        if (postgresRepository != null && usingPostgres) {
            postgresRepository.deleteById(homestayId);
        }
    }

    public record HomeSection(String title, String provinceQuery, List<Homestay> items) {}

    public Optional<Homestay> findHomestayById(UUID id) {
        return homestays.stream().filter(h -> h.getId().equals(id)).findFirst();
    }

    public List<Homestay> search(SearchFilter filter) {
        String loc = filter.getLocation() == null ? "" : filter.getLocation().trim().toLowerCase(Locale.ROOT);
        String cat = filter.getCategory() == null ? "all" : filter.getCategory().trim().toLowerCase(Locale.ROOT);
        String type = filter.getType() == null ? "" : filter.getType().trim().toLowerCase(Locale.ROOT);

        List<Homestay> filtered = getAllHomestays().stream()
                .filter(h -> {
                    if (!loc.isEmpty()) {
                        String combined = (h.getProvince() + " " + h.getShortTitle() + " " + h.getLongTitle() + " " + h.getAddress())
                                .toLowerCase(Locale.ROOT);
                        if (!combined.contains(loc)) {
                            return false;
                        }
                    }
                    if (!cat.isEmpty() && !"all".equals(cat)) {
                        // if (!cat.equalsIgnoreCase(h.getCategory())) {
                        if (!matchesCategory(h, cat)) {
                            return false;
                        }
                    }
                    if (!type.isEmpty()) {
                        if (!type.equalsIgnoreCase(h.getType())) {
                            return false;
                        }
                    }
                    if (h.getGuestCapacity() < filter.getTotalGuests()) {
                        return false;
                    }
                    long price = h.getEffectivePrice();
                    if (filter.getMinPrice() != null && price < filter.getMinPrice()) {
                        return false;
                    }
                    if (filter.getMaxPrice() != null && price > filter.getMaxPrice()) {
                        return false;
                    }
                    if (filter.getMinBedrooms() != null && h.getBedroomCount() < filter.getMinBedrooms()) {
                        return false;
                    }
                    if (filter.getMinBathrooms() != null && h.getBathroomCount() < filter.getMinBathrooms()) {
                        return false;
                    }
                    if (filter.getAmenities() != null && !filter.getAmenities().isEmpty()) {
                        Set<String> present = h.getUtilities().stream()
                                .map(u -> u.getName().toLowerCase(Locale.ROOT))
                                .collect(Collectors.toSet());
                        for (String req : filter.getAmenities()) {
                            if (!present.contains(req.toLowerCase(Locale.ROOT))) {
                                return false;
                            }
                        }
                    }
                    return true;
                })
                .collect(Collectors.toList());
        
        // Design Pattern: Strategy Pattern
        Comparator<Homestay> comparator = switch (filter.getSortBy()) {
            case "price_asc" -> Comparator.comparingLong(Homestay::getEffectivePrice);
            case "price_desc" -> Comparator.comparingLong(Homestay::getEffectivePrice).reversed();
            case "rating" -> Comparator.comparingDouble(Homestay::getStar).reversed();
            default -> Comparator.comparing(Homestay::isGuestFavorite).reversed()
                    .thenComparing(Comparator.comparingDouble(Homestay::getStar).reversed());
        };
        filtered.sort(comparator);
        return filtered;
    }

    private boolean matchesCategory(Homestay h, String cat) {
        if (cat.equalsIgnoreCase(h.getCategory())) {
            return true;
        }
        String text = (h.getLongTitle() + " " + h.getShortTitle() + " " + h.getDescription() + " " + h.getProvince())
                .toLowerCase(Locale.ROOT);
        return switch (cat) {
            case "icons" -> h.isGuestFavorite();
            case "pool" -> text.contains("hồ bơi") || text.contains("bể bơi") || text.contains("pool");
            case "beach" -> text.contains("biển") || text.contains("beach") || text.contains("mỹ khê") || text.contains("an bàng");
            case "view" -> text.contains("view") || text.contains("tầm nhìn") || text.contains("hồ tây") || text.contains("sông");
            case "heritage" -> text.contains("hội an") || text.contains("phố cổ") || text.contains("huế");
            case "city" -> h.getProvince().contains("Hà Nội") || h.getProvince().contains("Đà Nẵng");
            default -> false;
        };
    }

    public List<Homestay> getWishlists() {
        return getAllHomestays().stream().filter(Homestay::isFavorite).collect(Collectors.toList());
    }

    public boolean toggleFavorite(UUID homestayId) {
        Optional<Homestay> opt = findHomestayById(homestayId);
        if (opt.isPresent()) {
            Homestay h = opt.get();
            // h.setFavorite(!h.isFavorite());
            // return h.isFavorite();
            boolean nextVal = !h.isFavorite();
            h.setFavorite(nextVal);
            if (postgresRepository != null && usingPostgres) {
                postgresRepository.updateFavorite(homestayId, nextVal);
            }
            return nextVal;
        }
        return false;
    }

    public List<Booking> getUserBookings() {
        expireStaleHolds();
        UUID me = getCurrentUser().getId();
        return bookings.stream()
                .filter(b -> me.equals(b.getUserId()))
                .sorted(Comparator.comparing(Booking::getCheckInDate).reversed())
                .collect(Collectors.toList());
    }

    public List<Booking> getAllBookingsForHost() {
        return new ArrayList<>(bookings);
    }

    public Optional<Booking> findBookingById(UUID bookingId) {
        return bookings.stream().filter(b -> b.getId().equals(bookingId)).findFirst();
    }

    public BookingPriceQuote calculateQuote(Homestay h, LocalDate checkIn, LocalDate checkOut) {
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights < 1) {
            nights = 1;
        }
        long nightly = h.getEffectivePrice();
        long base = nightly * nights;
        long discount = nights >= 5 ? Math.round(base * 0.08) : 0L;
        long cleaning = h.getCleaningFee();
        long serviceFee = Math.round((base - discount) * 0.10);
        long total = base - discount + cleaning + serviceFee;
        return new BookingPriceQuote(nights, nightly, base, discount, cleaning, serviceFee, total);
    }

    public Booking createBooking(UUID homestayId, LocalDate checkIn, LocalDate checkOut,
                                 int adults, int children, int infants, int pets,
                                 String paymentMethod, String noteToHost) {
        return createBooking(homestayId, checkIn, checkOut, adults, children, infants, pets,
                paymentMethod, noteToHost, false);
    }

    /**
     * @param awaitingPayment true when the guest still has to pay on an external page (e.g. Stripe): the booking
     *                        is created as PENDING and holds the dates for {@link #PAYMENT_HOLD} until it is
     *                        confirmed or the hold expires
     */
    public synchronized Booking createBooking(UUID homestayId, LocalDate checkIn, LocalDate checkOut,
                                 int adults, int children, int infants, int pets,
                                 String paymentMethod, String noteToHost, boolean awaitingPayment) {
        expireStaleHolds();
        Homestay h = findHomestayById(homestayId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chỗ ở."));

        if (!checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException("Ngày trả phòng phải sau ngày nhận phòng.");
        }

        boolean overlap = bookings.stream()
                .filter(b -> b.getHomestayId().equals(homestayId))
                .filter(b -> "CONFIRMED".equals(b.getStatus()) || "PENDING".equals(b.getStatus()))
                .anyMatch(b -> b.getCheckInDate().isBefore(checkOut) && b.getCheckOutDate().isAfter(checkIn));
        if (overlap) {
            throw new IllegalArgumentException("Chỗ ở đã có khách đặt trong khoảng ngày bạn chọn. Vui lòng chọn ngày khác.");
        }

        BookingPriceQuote quote = calculateQuote(h, checkIn, checkOut);
        Booking b = new Booking();
        b.setId(UUID.randomUUID());
        b.setBookingCode("AB-2026-" + (1000 + new Random().nextInt(9000)));
        b.setHomestayId(h.getId());
        b.setHomestayTitle(h.getShortTitle());
        b.setHomestayCoverPhoto(h.getCoverPhoto());
        b.setHomestayProvince(h.getProvince());
        b.setHostName(h.getHost() != null ? h.getHost().getFullName() : "Chủ nhà Airbnb");
        UserProfile guest = getCurrentUser();
        b.setUserId(guest.getId());
        b.setGuestName(guest.getFullName());
        b.setCheckInDate(checkIn);
        b.setCheckOutDate(checkOut);
        b.setNights(quote.nights());
        b.setNightlyPrice(quote.nightlyPrice());
        b.setCleaningFee(quote.cleaningFee());
        b.setServiceFee(quote.serviceFee());
        b.setDiscountAmount(quote.discountAmount());
        b.setTotalMoney(quote.totalMoney());
        b.setGuestAdult(Math.max(1, adults));
        b.setGuestChild(Math.max(0, children));
        b.setGuestInfant(Math.max(0, infants));
        b.setGuestPet(Math.max(0, pets));
        b.setPaymentMethod(paymentMethod != null && !paymentMethod.isBlank() ? paymentMethod : "VNPAY");
        b.setPaymentStatus("BANK_TRANSFER".equals(b.getPaymentMethod()) ? "PENDING" : "SUCCESS");
        b.setStatus("SUCCESS".equals(b.getPaymentStatus()) ? "CONFIRMED" : "PENDING");
        if (awaitingPayment) {
            b.setPaymentStatus("PENDING");
            b.setStatus("PENDING");
            b.setHoldExpiresAt(Instant.now().plus(PAYMENT_HOLD));
        }
        b.setNoteToHost(noteToHost);
        b.setCreatedAtDisplay("Hôm nay");
        bookings.add(0, b);
        return b;
    }

    public void updateBookingStatus(UUID bookingId, String newStatus) {
        findBookingById(bookingId).ifPresent(b -> {
            b.setStatus(newStatus);
            if ("CONFIRMED".equals(newStatus)) {
                b.setPaymentStatus("SUCCESS");
                b.setHoldExpiresAt(null);
            }
        });
    }

    /** The online payment failed or was cancelled: cancel the booking and release its dates. */
    public void markPaymentFailed(UUID bookingId) {
        findBookingById(bookingId).ifPresent(b -> {
            if ("PENDING".equals(b.getPaymentStatus())) {
                b.setPaymentStatus("FAILED");
                b.setStatus("CANCELLED");
                b.setHoldExpiresAt(null);
            }
        });
    }

    /** Cancels bookings whose payment hold ran out, so abandoned payment pages do not block dates forever. */
    private void expireStaleHolds() {
        Instant now = Instant.now();
        for (Booking b : bookings) {
            if (b.getHoldExpiresAt() != null && b.getHoldExpiresAt().isBefore(now)
                    && "PENDING".equals(b.getPaymentStatus())) {
                markPaymentFailed(b.getId());
            }
        }
    }

    public void submitReview(UUID homestayId, double rating, String comment) {
        findHomestayById(homestayId).ifPresent(h -> {
            double safeRating = Math.max(1.0, Math.min(5.0, rating));
            UserProfile author = getCurrentUser();
            ReviewItem review = new ReviewItem(
                    UUID.randomUUID(),
                    homestayId,
                    author.getId(),
                    author.getFullName(),
                    author.getAvatar(),
                    "Việt Nam",
                    safeRating,
                    comment,
                    "Vừa xong"
            );
            h.getReviews().add(0, review);
            int prevCount = h.getReviewCount();
            double newAvg = ((h.getStar() * prevCount) + safeRating) / (prevCount + 1);
            h.setReviewCount(prevCount + 1);
            h.setStar(Math.round(newAvg * 100.0) / 100.0);
        });
    }

    public Homestay createHostHomestay(String shortTitle, String longTitle, String province, String address,
                                       String type, String category, long price, int guestCap,
                                       int bedrooms, int beds, int bathrooms, String description,
                                       String coverPhoto, List<String> utilityNames) {
        HostProfile mainHost = hosts.get(0);
        String photo = (coverPhoto != null && !coverPhoto.isBlank()) ? coverPhoto : "/images/homestay-hue-1.jpg";
        List<UtilityItem> selectedUtils = allUtilities.stream()
                .filter(u -> utilityNames == null || utilityNames.isEmpty() || utilityNames.contains(u.getName()))
                .collect(Collectors.toList());

        Homestay h = new Homestay();
        h.setId(UUID.randomUUID());
        h.setShortTitle(shortTitle);
        h.setLongTitle(longTitle != null && !longTitle.isBlank() ? longTitle : shortTitle);
        int safeGuests = Math.max(1, guestCap);
        int safeBedrooms = Math.max(1, bedrooms);
        int safeBeds = Math.max(1, beds);
        int safeBathrooms = Math.max(1, bathrooms);
        h.setSubTitle(safeGuests + " khách · " + safeBedrooms + " phòng ngủ · " + safeBeds + " giường · " + safeBathrooms + " phòng tắm");
        h.setType(type);
        h.setCategory(category != null && !category.isBlank() ? category : "icons");
        h.setGuestCapacity(safeGuests);
        h.setBedroomCount(safeBedrooms);
        h.setBedCount(safeBeds);
        h.setBathroomCount(safeBathrooms);
        h.setOriginalPrice(Math.max(300_000L, price));
        h.setCleaningFee(150_000L);
        h.setDescription(description);
        h.setCoverPhoto(photo);
        h.setPhotos(List.of(photo, "/images/interior-living-1.jpg", "/images/interior-bedroom-1.jpg", "/images/interior-kitchen-1.jpg", "/images/interior-bath-1.jpg"));
        h.setStar(5.00);
        h.setStarCleanliness(5.00);
        h.setStarAccuracy(5.00);
        h.setStarCheckin(5.00);
        h.setStarCommunication(5.00);
        h.setStarLocation(5.00);
        h.setStarValue(5.00);
        h.setReviewCount(1);
        h.setProvince(province);
        h.setAddress(address);
        h.setMapX(50);
        h.setMapY(50);
        h.setGuestFavorite(true);
        h.setDateRangeHint("Mới đăng · Còn trống");
        h.setHost(mainHost);
        h.setUtilities(selectedUtils);
        h.setReviews(new ArrayList<>());
        homestays.add(0, h);
        if (postgresRepository != null && usingPostgres) {
            postgresRepository.insertHomestay(h);
        }
        return h;
    }

    /** Saves the logged-in user's profile to the DB. Throws IllegalArgumentException if the data is invalid. */
    public void updateUserProfile(String firstName, String lastName, String email, String phone, String description) {
        UserProfile me = getCurrentUser();
        if (!me.isLoggedIn()) {
            throw new IllegalArgumentException("Bạn cần đăng nhập để cập nhật hồ sơ.");
        }
        accounts.updateProfile(me.getId(), firstName, lastName, email, phone, description);
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            attrs.removeAttribute(REQUEST_ATTR_CURRENT_USER, RequestAttributes.SCOPE_REQUEST);
        }
    }

    public void toggleBlockHost(UUID hostId) {
        hosts.stream()
                .filter(h -> h.getId().equals(hostId))
                .findFirst()
                .ifPresent(h -> h.setBlocked(!h.isBlocked()));
    }

    public List<HostProfile> getBlockedHosts() {
        return hosts.stream().filter(HostProfile::isBlocked).collect(Collectors.toList());
    }

    public record BookingPriceQuote(
            long nights,
            long nightlyPrice,
            long baseAmount,
            long discountAmount,
            long cleaningFee,
            long serviceFee,
            long totalMoney
    ) {}
}
