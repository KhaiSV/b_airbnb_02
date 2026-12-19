package com.example.airbnb_clone_02.service;

import org.springframework.stereotype.Component;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Component("fmt")
public class CurrencyHelper {

    private static final DecimalFormat VND_FORMAT;
    private static final DateTimeFormatter VI_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter VI_SHORT_DATE = DateTimeFormatter.ofPattern("dd 'thg' MM");

    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.of("vi", "VN"));
        symbols.setGroupingSeparator('.');
        VND_FORMAT = new DecimalFormat("#,##0", symbols);
    }

    public String vnd(long amount) {
        return VND_FORMAT.format(amount) + " ₫";
    }

    public String vndCompact(long amount) {
        if (amount >= 1_000_000) {
            double millions = amount / 1_000_000.0;
            if (Math.abs(millions - Math.round(millions)) < 0.05) {
                return Math.round(millions) + "tr ₫";
            }
            return String.format(Locale.US, "%.1ftr ₫", millions);
        }
        return (amount / 1_000) + "k ₫";
    }

    public String star(double rating) {
        return String.format(Locale.US, "%.2f", rating);
    }

    public String date(LocalDate date) {
        if (date == null) {
            return "";
        }
        return date.format(VI_DATE);
    }

    public String shortDate(LocalDate date) {
        if (date == null) {
            return "";
        }
        return date.format(VI_SHORT_DATE);
    }
}
