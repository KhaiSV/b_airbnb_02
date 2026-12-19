package com.example.airbnb_clone_02.repository;

import com.example.airbnb_clone_02.model.Homestay;
import com.example.airbnb_clone_02.model.HostProfile;
import com.example.airbnb_clone_02.model.ReviewItem;
import com.example.airbnb_clone_02.model.UtilityItem;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Repository
public class PostgresHomestayRepository {

    private static final Pattern PHOTO_URL_PATTERN = Pattern.compile("https?://[^\\s;\\]]+");
    private static final int MAX_PHOTOS_PER_LISTING = 15;

    private final JdbcTemplate jdbcTemplate;

    public PostgresHomestayRepository(@Autowired(required = false) JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean isDatabaseAvailable() {
        if (jdbcTemplate == null) {
            return false;
        }
        try {
            Integer ok = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return ok != null && ok == 1;
        } catch (Exception ex) {
            return false;
        }
    }

    // Design pattern: Template Method / Callback Pattern
    // Design pattern: Repository & Data Mapper Pattern
    public List<Homestay> findAllHomestays(List<HostProfile> hosts, List<UtilityItem> allUtilities) {
        if (jdbcTemplate == null) {
            return List.of();
        }
        String sql = """
                SELECT homestay_id, homestay_short_title, homestay_long_title, homestay_sub_title,
                       homestay_type, homestay_guest_capacity, homestay_bedroom_count,
                       homestay_bed_count, homestay_bathroom_count, homestay_original_price,
                       homestay_sale_off_price, homestay_description, homestay_cover_photo,
                       homestay_all_photo, homestay_star, homestay_star_cleanliness,
                       homestay_star_accuracy, homestay_star_checkin, homestay_star_communication,
                       homestay_star_location, homestay_star_value, homestay_review_count,
                       homestay_province, homestay_address, homestay_is_favorite
                FROM homestay
                ORDER BY homestay_star DESC NULLS LAST,
                         homestay_review_count DESC NULLS LAST,
                         homestay_created_at DESC
                """;
        return jdbcTemplate.query(sql, (rs, rowNum) -> mapRow(rs, hosts, allUtilities));
    }

    public void updateFavorite(UUID homestayId, boolean favorite) {
        if (jdbcTemplate == null) {
            return;
        }
        try {
            jdbcTemplate.update(
                    "UPDATE homestay SET homestay_is_favorite = ? WHERE homestay_id = ?",
                    favorite, homestayId
            );
        } catch (Exception ignored) {
        }
    }

    public void deleteById(UUID homestayId) {
        if (jdbcTemplate == null) {
            return;
        }
        try {
            jdbcTemplate.update("DELETE FROM homestay WHERE homestay_id = ?", homestayId);
        } catch (Exception ignored) {
        }
    }

    public void insertHomestay(Homestay h) {
        if (jdbcTemplate == null) {
            return;
        }
        String allPhotoJoined = h.getPhotos() != null ? String.join(";", h.getPhotos()) : "";
        String sql = """
                INSERT INTO homestay (
                    homestay_id, homestay_short_title, homestay_long_title, homestay_sub_title,
                    homestay_type, homestay_guest_capacity, homestay_bedroom_count,
                    homestay_bed_count, homestay_bathroom_count, homestay_original_price,
                    homestay_sale_off_price, homestay_description, homestay_cover_photo,
                    homestay_all_photo, homestay_star, homestay_star_cleanliness,
                    homestay_star_accuracy, homestay_star_checkin, homestay_star_communication,
                    homestay_star_location, homestay_star_value, homestay_review_count,
                    homestay_province, homestay_address, homestay_is_favorite
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try {
            jdbcTemplate.update(
                    sql,
                    h.getId(),
                    h.getShortTitle(),
                    h.getLongTitle(),
                    h.getSubTitle(),
                    h.getType(),
                    h.getGuestCapacity(),
                    h.getBedroomCount(),
                    h.getBedCount(),
                    h.getBathroomCount(),
                    BigDecimal.valueOf(h.getOriginalPrice()),
                    h.getSaleOffPrice() != null ? BigDecimal.valueOf(h.getSaleOffPrice()) : null,
                    h.getDescription(),
                    h.getCoverPhoto(),
                    allPhotoJoined,
                    BigDecimal.valueOf(h.getStar()),
                    BigDecimal.valueOf(h.getStarCleanliness()),
                    BigDecimal.valueOf(h.getStarAccuracy()),
                    BigDecimal.valueOf(h.getStarCheckin()),
                    BigDecimal.valueOf(h.getStarCommunication()),
                    BigDecimal.valueOf(h.getStarLocation()),
                    BigDecimal.valueOf(h.getStarValue()),
                    h.getReviewCount(),
                    h.getProvince(),
                    h.getAddress(),
                    h.isFavorite()
            );
        } catch (Exception ignored) {
        }
    }

    private Homestay mapRow(ResultSet rs, List<HostProfile> hosts, List<UtilityItem> allUtilities) throws SQLException {
        Homestay h = new Homestay();
        UUID id = rs.getObject("homestay_id", UUID.class);
        h.setId(id);

        String shortTitle = safeStr(rs.getString("homestay_short_title"));
        String longTitle = safeStr(rs.getString("homestay_long_title"));
        String rawSubTitle = safeStr(rs.getString("homestay_sub_title"));
        String rawType = safeStr(rs.getString("homestay_type"));
        String rawProvince = safeStr(rs.getString("homestay_province"));
        String address = safeStr(rs.getString("homestay_address"));
        String description = safeStr(rs.getString("homestay_description"));
        String coverPhoto = safeStr(rs.getString("homestay_cover_photo"));
        String allPhotoRaw = safeStr(rs.getString("homestay_all_photo"));

        h.setShortTitle(shortTitle);
        h.setLongTitle(!longTitle.isBlank() ? longTitle : shortTitle);
        h.setSubTitle(formatSubTitle(rawSubTitle));

        String normalizedProvince = normalizeProvince(rawProvince, address);
        h.setProvince(normalizedProvince);
        h.setAddress(!address.isBlank() ? address : normalizedProvince);
        h.setType(normalizeType(rawType, shortTitle));

        int guests = getIntOrDefault(rs, "homestay_guest_capacity", 2);
        int bedrooms = getIntOrDefault(rs, "homestay_bedroom_count", 1);
        int beds = getIntOrDefault(rs, "homestay_bed_count", 1);
        int bathrooms = getIntOrDefault(rs, "homestay_bathroom_count", 1);
        h.setGuestCapacity(Math.max(1, guests));
        h.setBedroomCount(Math.max(1, bedrooms));
        h.setBedCount(Math.max(1, beds));
        h.setBathroomCount(Math.max(1, bathrooms));

        BigDecimal orig = rs.getBigDecimal("homestay_original_price");
        BigDecimal sale = rs.getBigDecimal("homestay_sale_off_price");
        h.setOriginalPrice(orig != null ? orig.longValue() : 1_000_000L);
        h.setSaleOffPrice(sale != null ? sale.longValue() : null);
        h.setCleaningFee(0L);

        h.setDescription(!description.isBlank() ? description : "Chỗ ở sạch sẽ, tiện nghi đầy đủ tại " + normalizedProvince + ".");

        List<String> photos = extractPhotos(coverPhoto, allPhotoRaw);
        h.setCoverPhoto(!photos.isEmpty() ? photos.get(0) : "/images/homestay-hanoi-1.jpg");
        h.setPhotos(photos);

        double star = getDoubleOrDefault(rs, "homestay_star", 4.85);
        if (star <= 0.0) {
            star = 4.85;
        }
        h.setStar(star);
        h.setStarCleanliness(positiveOrFallback(getDoubleOrDefault(rs, "homestay_star_cleanliness", star), star));
        h.setStarAccuracy(positiveOrFallback(getDoubleOrDefault(rs, "homestay_star_accuracy", star), star));
        h.setStarCheckin(positiveOrFallback(getDoubleOrDefault(rs, "homestay_star_checkin", star), star));
        h.setStarCommunication(positiveOrFallback(getDoubleOrDefault(rs, "homestay_star_communication", star), star));
        h.setStarLocation(positiveOrFallback(getDoubleOrDefault(rs, "homestay_star_location", star), star));
        h.setStarValue(positiveOrFallback(getDoubleOrDefault(rs, "homestay_star_value", star), star));

        int reviewCount = getIntOrDefault(rs, "homestay_review_count", 0);
        h.setReviewCount(reviewCount);

        h.setFavorite(rs.getBoolean("homestay_is_favorite"));
        h.setGuestFavorite(star >= 4.85 && reviewCount >= 10);
        h.setDateRangeHint("2 đêm · Đặt ngay");
        h.setCategory(inferCategory(h.getType(), longTitle, description, allPhotoRaw, normalizedProvince, h.isGuestFavorite()));

        assignMapCoords(h, normalizedProvince, id);

        if (!hosts.isEmpty()) {
            int hostIdx = Math.abs(id.hashCode()) % hosts.size();
            h.setHost(hosts.get(hostIdx));
        }

        h.setUtilities(extractUtilities(allPhotoRaw, description, allUtilities));
        h.setReviews(buildFallbackReviews(id, h.getLongTitle(), star));
        return h;
    }

    private String formatSubTitle(String raw) {
        if (raw.isBlank()) {
            return "2 khách · 1 phòng ngủ · 1 giường · 1 phòng tắm";
        }
        return Arrays.stream(raw.split("[;·]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .reduce((a, b) -> a + " · " + b)
                .orElse(raw);
    }

    private String normalizeProvince(String rawProvince, String address) {
        String p = rawProvince.trim();
        String lower = (p + " " + address).toLowerCase(Locale.ROOT);
        if (p.equalsIgnoreCase("Ha Noi") || p.equalsIgnoreCase("Hà Nội") || p.equalsIgnoreCase("Hoàn Kiếm")) {
            return "Hà Nội";
        }
        if (p.equalsIgnoreCase("Da Nang") || p.equalsIgnoreCase("Đà Nẵng")) {
            return "Đà Nẵng";
        }
        if (p.equalsIgnoreCase("Quảng Nam") || p.equalsIgnoreCase("Hoi An") || p.equalsIgnoreCase("Hội An")) {
            return "Hội An · Quảng Nam";
        }
        if (p.equalsIgnoreCase("Hung Yen") || p.equalsIgnoreCase("Hưng Yên")) {
            return "Hưng Yên";
        }
        if (lower.contains("hội an") || lower.contains("hoi an") || lower.contains("quảng nam")) {
            return "Hội An · Quảng Nam";
        }
        if (lower.contains("đà nẵng") || lower.contains("da nang")) {
            return "Đà Nẵng";
        }
        if (lower.contains("hà nội") || lower.contains("ha noi")) {
            return "Hà Nội";
        }
        return p.isBlank() ? "Việt Nam" : p;
    }

    private String normalizeType(String rawType, String shortTitle) {
        String text = (rawType + " " + shortTitle).toLowerCase(Locale.ROOT);
        if (text.contains("biệt thự") || text.contains("villa")) {
            return "Biệt thự";
        }
        if (text.contains("cabin") || text.contains("bungalow") || text.contains("nhà gỗ")) {
            return "Cabin";
        }
        if (text.contains("căn hộ") || text.contains("chung cư") || text.contains("studio")) {
            return "Căn hộ";
        }
        if (text.startsWith("phòng tại") || text.contains("phòng tại") || text.contains("khách sạn")) {
            return "Phòng riêng";
        }
        if (text.contains("toàn bộ nhà") || text.contains("nhà tại") || text.contains("nhà phố") || text.contains("nhà siêu nhỏ")) {
            return "Toàn bộ nhà";
        }
        return rawType.isBlank() ? "Căn hộ" : rawType;
    }

    private String inferCategory(String type, String longTitle, String desc, String allPhoto, String province, boolean guestFav) {
        String blob = (longTitle + " " + desc + " " + allPhoto).toLowerCase(Locale.ROOT);
        if (blob.contains("hồ bơi") || blob.contains("bể bơi") || blob.contains("pool")) {
            return "pool";
        }
        if (blob.contains("bãi biển") || blob.contains("mỹ khê") || blob.contains("an bàng") || blob.contains("biển")) {
            return "beach";
        }
        if ("Cabin".equalsIgnoreCase(type) || blob.contains("bungalow") || blob.contains("sân vườn")) {
            return "cabin";
        }
        if (province.contains("Hội An") || blob.contains("phố cổ") || blob.contains("di sản")) {
            return "heritage";
        }
        if (blob.contains("tầm nhìn") || blob.contains("view") || blob.contains("ban công") || blob.contains("hồ tây")) {
            return "view";
        }
        if (guestFav) {
            return "icons";
        }
        return "city";
    }

    private List<String> extractPhotos(String coverPhoto, String allPhotoRaw) {
        Set<String> urls = new LinkedHashSet<>();
        if (!coverPhoto.isBlank()) {
            urls.add(coverPhoto);
        }
        if (!allPhotoRaw.isBlank()) {
            Matcher m = PHOTO_URL_PATTERN.matcher(allPhotoRaw);
            while (m.find() && urls.size() < MAX_PHOTOS_PER_LISTING) {
                urls.add(m.group());
            }
        }
        if (urls.isEmpty()) {
            urls.add("/images/homestay-hanoi-1.jpg");
        }
        return new ArrayList<>(urls);
    }

    private List<UtilityItem> extractUtilities(String allPhotoRaw, String description, List<UtilityItem> allUtilities) {
        String blob = (allPhotoRaw + " " + description).toLowerCase(Locale.ROOT);
        List<UtilityItem> matched = new ArrayList<>();
        for (UtilityItem u : allUtilities) {
            String nameLower = u.getName().toLowerCase(Locale.ROOT);
            boolean hit = (nameLower.contains("wi-fi") && (blob.contains("wifi") || blob.contains("wi-fi") || blob.contains("internet")))
                    || (nameLower.contains("hồ bơi") && (blob.contains("hồ bơi") || blob.contains("bể bơi") || blob.contains("pool")))
                    || (nameLower.contains("bếp") && (blob.contains("bếp") || blob.contains("kitchen")))
                    || (nameLower.contains("máy lạnh") && (blob.contains("điều hòa") || blob.contains("máy lạnh")))
                    || (nameLower.contains("đỗ xe") && (blob.contains("đỗ xe") || blob.contains("parking")))
                    || (nameLower.contains("nhận phòng") && (blob.contains("tự nhận phòng") || blob.contains("khóa")))
                    || (nameLower.contains("ban công") && (blob.contains("ban công") || blob.contains("sân hiên")))
                    || (nameLower.contains("bồn tắm") && (blob.contains("bồn tắm") || blob.contains("bathtub")))
                    || (nameLower.contains("máy giặt") && (blob.contains("giặt") || blob.contains("sấy")))
                    || (nameLower.contains("thú cưng") && blob.contains("thú cưng"));
            if (hit) {
                matched.add(u);
            }
        }
        if (matched.isEmpty()) {
            int count = Math.min(6, allUtilities.size());
            matched.addAll(allUtilities.subList(0, count));
        }
        return matched;
    }

    private void assignMapCoords(Homestay h, String province, UUID id) {
        double baseX = 50;
        double baseY = 50;
        if (province.contains("Hà Nội")) {
            baseX = 45;
            baseY = 16;
        } else if (province.contains("Hưng Yên")) {
            baseX = 49;
            baseY = 19;
        } else if (province.contains("Đà Nẵng")) {
            baseX = 62;
            baseY = 48;
        } else if (province.contains("Hội An")) {
            baseX = 64;
            baseY = 52;
        }
        int hash = Math.abs(id.hashCode());
        double offsetX = ((hash % 13) - 6) * 0.65;
        double offsetY = (((hash / 13) % 13) - 6) * 0.65;
        h.setMapX(Math.max(12, Math.min(88, baseX + offsetX)));
        h.setMapY(Math.max(8, Math.min(92, baseY + offsetY)));
    }

    private List<ReviewItem> buildFallbackReviews(UUID homestayId, String title, double star) {
        List<ReviewItem> list = new ArrayList<>();
        list.add(new ReviewItem(
                UUID.randomUUID(), homestayId, UUID.randomUUID(),
                "Minh Quân", "", "Việt Nam", star,
                "Không gian của " + title + " rất sạch sẽ, đúng mô tả, nhận phòng thuận tiện và vị trí dễ di chuyển.",
                "Gần đây"
        ));
        return list;
    }

    private String safeStr(String s) {
        return s != null ? s.trim() : "";
    }

    private int getIntOrDefault(ResultSet rs, String col, int def) throws SQLException {
        Integer v = rs.getObject(col, Integer.class);
        return v != null ? v : def;
    }

    private double getDoubleOrDefault(ResultSet rs, String col, double def) throws SQLException {
        BigDecimal v = rs.getBigDecimal(col);
        return v != null ? v.doubleValue() : def;
    }

    private double positiveOrFallback(double value, double fallback) {
        return value > 0.0 ? value : fallback;
    }
}
