package com.example.airbnb_clone_02.model;

import java.util.UUID;

public class HostProfile {
    private UUID id;
    private UUID userId;
    private String fullName;
    private String avatar;
    private String bio;
    private boolean superhost;
    private String badge;
    private double star;
    private int reviewCount;
    private int yearsHosting;
    private int responseRate;
    private String responseTime;
    private boolean blocked;

    public HostProfile() {
    }

    public HostProfile(UUID id, UUID userId, String fullName, String avatar, String bio,
                       boolean superhost, String badge, double star, int reviewCount,
                       int yearsHosting, int responseRate, String responseTime) {
        this.id = id;
        this.userId = userId;
        this.fullName = fullName;
        this.avatar = avatar;
        this.bio = bio;
        this.superhost = superhost;
        this.badge = badge;
        this.star = star;
        this.reviewCount = reviewCount;
        this.yearsHosting = yearsHosting;
        this.responseRate = responseRate;
        this.responseTime = responseTime;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public boolean isSuperhost() {
        return superhost;
    }

    public void setSuperhost(boolean superhost) {
        this.superhost = superhost;
    }

    public String getBadge() {
        return badge;
    }

    public void setBadge(String badge) {
        this.badge = badge;
    }

    public double getStar() {
        return star;
    }

    public void setStar(double star) {
        this.star = star;
    }

    public int getReviewCount() {
        return reviewCount;
    }

    public void setReviewCount(int reviewCount) {
        this.reviewCount = reviewCount;
    }

    public int getYearsHosting() {
        return yearsHosting;
    }

    public void setYearsHosting(int yearsHosting) {
        this.yearsHosting = yearsHosting;
    }

    public int getResponseRate() {
        return responseRate;
    }

    public void setResponseRate(int responseRate) {
        this.responseRate = responseRate;
    }

    public String getResponseTime() {
        return responseTime;
    }

    public void setResponseTime(String responseTime) {
        this.responseTime = responseTime;
    }

    public boolean isBlocked() {
        return blocked;
    }

    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }
}
