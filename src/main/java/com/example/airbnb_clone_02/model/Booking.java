package com.example.airbnb_clone_02.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public class Booking {
    private UUID id;
    private String bookingCode;
    private UUID homestayId;
    private String homestayTitle;
    private String homestayCoverPhoto;
    private String homestayProvince;
    private String hostName;
    private UUID userId;
    private String guestName;
    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private long nights;
    private long nightlyPrice;
    private long cleaningFee;
    private long serviceFee;
    private long discountAmount;
    private long totalMoney;
    private int guestAdult;
    private int guestChild;
    private int guestInfant;
    private int guestPet;
    private String status; // PENDING, CONFIRMED, CANCELLED, COMPLETED
    private String paymentMethod; // VNPAY, MOMO, STRIPE, BANK_TRANSFER
    private String paymentStatus; // SUCCESS, PENDING, FAILED
    private String noteToHost;
    private String createdAtDisplay;
    /** While an online payment is pending, the dates stay reserved until this moment; null otherwise. */
    private Instant holdExpiresAt;

    public Booking() {
    }

    public int getTotalPrimaryGuests() {
        return guestAdult + guestChild;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public void setBookingCode(String bookingCode) {
        this.bookingCode = bookingCode;
    }

    public UUID getHomestayId() {
        return homestayId;
    }

    public void setHomestayId(UUID homestayId) {
        this.homestayId = homestayId;
    }

    public String getHomestayTitle() {
        return homestayTitle;
    }

    public void setHomestayTitle(String homestayTitle) {
        this.homestayTitle = homestayTitle;
    }

    public String getHomestayCoverPhoto() {
        return homestayCoverPhoto;
    }

    public void setHomestayCoverPhoto(String homestayCoverPhoto) {
        this.homestayCoverPhoto = homestayCoverPhoto;
    }

    public String getHomestayProvince() {
        return homestayProvince;
    }

    public void setHomestayProvince(String homestayProvince) {
        this.homestayProvince = homestayProvince;
    }

    public String getHostName() {
        return hostName;
    }

    public void setHostName(String hostName) {
        this.hostName = hostName;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public String getGuestName() {
        return guestName;
    }

    public void setGuestName(String guestName) {
        this.guestName = guestName;
    }

    public LocalDate getCheckInDate() {
        return checkInDate;
    }

    public void setCheckInDate(LocalDate checkInDate) {
        this.checkInDate = checkInDate;
    }

    public LocalDate getCheckOutDate() {
        return checkOutDate;
    }

    public void setCheckOutDate(LocalDate checkOutDate) {
        this.checkOutDate = checkOutDate;
    }

    public long getNights() {
        return nights;
    }

    public void setNights(long nights) {
        this.nights = nights;
    }

    public long getNightlyPrice() {
        return nightlyPrice;
    }

    public void setNightlyPrice(long nightlyPrice) {
        this.nightlyPrice = nightlyPrice;
    }

    public long getCleaningFee() {
        return cleaningFee;
    }

    public void setCleaningFee(long cleaningFee) {
        this.cleaningFee = cleaningFee;
    }

    public long getServiceFee() {
        return serviceFee;
    }

    public void setServiceFee(long serviceFee) {
        this.serviceFee = serviceFee;
    }

    public long getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(long discountAmount) {
        this.discountAmount = discountAmount;
    }

    public long getTotalMoney() {
        return totalMoney;
    }

    public void setTotalMoney(long totalMoney) {
        this.totalMoney = totalMoney;
    }

    public int getGuestAdult() {
        return guestAdult;
    }

    public void setGuestAdult(int guestAdult) {
        this.guestAdult = guestAdult;
    }

    public int getGuestChild() {
        return guestChild;
    }

    public void setGuestChild(int guestChild) {
        this.guestChild = guestChild;
    }

    public int getGuestInfant() {
        return guestInfant;
    }

    public void setGuestInfant(int guestInfant) {
        this.guestInfant = guestInfant;
    }

    public int getGuestPet() {
        return guestPet;
    }

    public void setGuestPet(int guestPet) {
        this.guestPet = guestPet;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public String getNoteToHost() {
        return noteToHost;
    }

    public void setNoteToHost(String noteToHost) {
        this.noteToHost = noteToHost;
    }

    public String getCreatedAtDisplay() {
        return createdAtDisplay;
    }

    public void setCreatedAtDisplay(String createdAtDisplay) {
        this.createdAtDisplay = createdAtDisplay;
    }

    public Instant getHoldExpiresAt() {
        return holdExpiresAt;
    }

    public void setHoldExpiresAt(Instant holdExpiresAt) {
        this.holdExpiresAt = holdExpiresAt;
    }
}
