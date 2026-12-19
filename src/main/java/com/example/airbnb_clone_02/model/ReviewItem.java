package com.example.airbnb_clone_02.model;

import java.util.UUID;

public class ReviewItem {
    private UUID id;
    private UUID homestayId;
    private UUID userId;
    private String userName;
    private String userAvatar;
    private String userLocation;
    private double rating;
    private String comment;
    private String createdAtDisplay;

    public ReviewItem() {
    }

    public ReviewItem(UUID id, UUID homestayId, UUID userId, String userName, String userAvatar,
                      String userLocation, double rating, String comment, String createdAtDisplay) {
        this.id = id;
        this.homestayId = homestayId;
        this.userId = userId;
        this.userName = userName;
        this.userAvatar = userAvatar;
        this.userLocation = userLocation;
        this.rating = rating;
        this.comment = comment;
        this.createdAtDisplay = createdAtDisplay;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getHomestayId() {
        return homestayId;
    }

    public void setHomestayId(UUID homestayId) {
        this.homestayId = homestayId;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getUserAvatar() {
        return userAvatar;
    }

    public void setUserAvatar(String userAvatar) {
        this.userAvatar = userAvatar;
    }

    public String getUserLocation() {
        return userLocation;
    }

    public void setUserLocation(String userLocation) {
        this.userLocation = userLocation;
    }

    public double getRating() {
        return rating;
    }

    public void setRating(double rating) {
        this.rating = rating;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public String getCreatedAtDisplay() {
        return createdAtDisplay;
    }

    public void setCreatedAtDisplay(String createdAtDisplay) {
        this.createdAtDisplay = createdAtDisplay;
    }
}
