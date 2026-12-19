package com.example.airbnb_clone_02.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Homestay {
    private UUID id;
    private String shortTitle;
    private String longTitle;
    private String subTitle;
    private String type; // "Toàn bộ nhà" (entire home), "Biệt thự" (villa), "Cabin", "Phòng riêng" (private room), "Căn hộ" (apartment)
    private String category; // icons, pool, beach, view, cabin, camping, mountain, heritage, city
    private int guestCapacity;
    private int bedroomCount;
    private int bedCount;
    private int bathroomCount;
    private long originalPrice;
    private Long saleOffPrice;
    private long cleaningFee;
    private String description;
    private String coverPhoto;
    private List<String> photos = new ArrayList<>();
    private double star;
    private double starCleanliness;
    private double starAccuracy;
    private double starCheckin;
    private double starCommunication;
    private double starLocation;
    private double starValue;
    private int reviewCount;
    private String province;
    private String address;
    private double mapX; // 0..100 percentage for stylized interactive map pin
    private double mapY; // 0..100 percentage for stylized interactive map pin
    private boolean favorite;
    private boolean guestFavorite;
    private String dateRangeHint;
    private HostProfile host;
    private List<UtilityItem> utilities = new ArrayList<>();
    private List<ReviewItem> reviews = new ArrayList<>();

    public Homestay() {
    }

    public long getEffectivePrice() {
        return (saleOffPrice != null && saleOffPrice > 0) ? saleOffPrice : originalPrice;
    }

    public boolean hasDiscount() {
        return saleOffPrice != null && saleOffPrice > 0 && saleOffPrice < originalPrice;
    }

    public int getDiscountPercent() {
        if (!hasDiscount() || originalPrice <= 0) {
            return 0;
        }
        return (int) Math.round(((double) (originalPrice - saleOffPrice) / originalPrice) * 100.0);
    }

    public long getTwoNightTotalBeforeTax() {
        return getEffectivePrice() * 2 + cleaningFee;
    }

    public String getFormattedEffectivePrice() {
        java.text.DecimalFormatSymbols symbols = new java.text.DecimalFormatSymbols(java.util.Locale.of("vi", "VN"));
        symbols.setGroupingSeparator('.');
        return new java.text.DecimalFormat("#,##0", symbols).format(getEffectivePrice()) + " ₫";
    }

    public String getFormattedStar() {
        return String.format(java.util.Locale.US, "%.2f", star);
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getShortTitle() {
        return shortTitle;
    }

    public void setShortTitle(String shortTitle) {
        this.shortTitle = shortTitle;
    }

    public String getLongTitle() {
        return longTitle;
    }

    public void setLongTitle(String longTitle) {
        this.longTitle = longTitle;
    }

    public String getSubTitle() {
        return subTitle;
    }

    public void setSubTitle(String subTitle) {
        this.subTitle = subTitle;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public int getGuestCapacity() {
        return guestCapacity;
    }

    public void setGuestCapacity(int guestCapacity) {
        this.guestCapacity = guestCapacity;
    }

    public int getBedroomCount() {
        return bedroomCount;
    }

    public void setBedroomCount(int bedroomCount) {
        this.bedroomCount = bedroomCount;
    }

    public int getBedCount() {
        return bedCount;
    }

    public void setBedCount(int bedCount) {
        this.bedCount = bedCount;
    }

    public int getBathroomCount() {
        return bathroomCount;
    }

    public void setBathroomCount(int bathroomCount) {
        this.bathroomCount = bathroomCount;
    }

    public long getOriginalPrice() {
        return originalPrice;
    }

    public void setOriginalPrice(long originalPrice) {
        this.originalPrice = originalPrice;
    }

    public Long getSaleOffPrice() {
        return saleOffPrice;
    }

    public void setSaleOffPrice(Long saleOffPrice) {
        this.saleOffPrice = saleOffPrice;
    }

    public long getCleaningFee() {
        return cleaningFee;
    }

    public void setCleaningFee(long cleaningFee) {
        this.cleaningFee = cleaningFee;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCoverPhoto() {
        return coverPhoto;
    }

    public void setCoverPhoto(String coverPhoto) {
        this.coverPhoto = coverPhoto;
    }

    public List<String> getPhotos() {
        return photos;
    }

    public void setPhotos(List<String> photos) {
        this.photos = photos;
    }

    public double getStar() {
        return star;
    }

    public void setStar(double star) {
        this.star = star;
    }

    public double getStarCleanliness() {
        return starCleanliness;
    }

    public void setStarCleanliness(double starCleanliness) {
        this.starCleanliness = starCleanliness;
    }

    public double getStarAccuracy() {
        return starAccuracy;
    }

    public void setStarAccuracy(double starAccuracy) {
        this.starAccuracy = starAccuracy;
    }

    public double getStarCheckin() {
        return starCheckin;
    }

    public void setStarCheckin(double starCheckin) {
        this.starCheckin = starCheckin;
    }

    public double getStarCommunication() {
        return starCommunication;
    }

    public void setStarCommunication(double starCommunication) {
        this.starCommunication = starCommunication;
    }

    public double getStarLocation() {
        return starLocation;
    }

    public void setStarLocation(double starLocation) {
        this.starLocation = starLocation;
    }

    public double getStarValue() {
        return starValue;
    }

    public void setStarValue(double starValue) {
        this.starValue = starValue;
    }

    public int getReviewCount() {
        return reviewCount;
    }

    public void setReviewCount(int reviewCount) {
        this.reviewCount = reviewCount;
    }

    public String getProvince() {
        return province;
    }

    public void setProvince(String province) {
        this.province = province;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public double getMapX() {
        return mapX;
    }

    public void setMapX(double mapX) {
        this.mapX = mapX;
    }

    public double getMapY() {
        return mapY;
    }

    public void setMapY(double mapY) {
        this.mapY = mapY;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public boolean isGuestFavorite() {
        return guestFavorite;
    }

    public void setGuestFavorite(boolean guestFavorite) {
        this.guestFavorite = guestFavorite;
    }

    public String getDateRangeHint() {
        return dateRangeHint;
    }

    public void setDateRangeHint(String dateRangeHint) {
        this.dateRangeHint = dateRangeHint;
    }

    public HostProfile getHost() {
        return host;
    }

    public void setHost(HostProfile host) {
        this.host = host;
    }

    public List<UtilityItem> getUtilities() {
        return utilities;
    }

    public void setUtilities(List<UtilityItem> utilities) {
        this.utilities = utilities;
    }

    public List<ReviewItem> getReviews() {
        return reviews;
    }

    public void setReviews(List<ReviewItem> reviews) {
        this.reviews = reviews;
    }
}
