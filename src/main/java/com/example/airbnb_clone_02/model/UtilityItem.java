package com.example.airbnb_clone_02.model;

import java.util.UUID;

public class UtilityItem {
    private UUID id;
    private String name;
    private String icon;
    private String category;
    private String description;

    public UtilityItem() {
    }

    public UtilityItem(UUID id, String name, String icon, String category, String description) {
        this.id = id;
        this.name = name;
        this.icon = icon;
        this.category = category;
        this.description = description;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
