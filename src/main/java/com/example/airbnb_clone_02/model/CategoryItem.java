package com.example.airbnb_clone_02.model;

public class CategoryItem {
    private String slug;
    private String label;
    private String iconClass;

    public CategoryItem() {
    }

    public CategoryItem(String slug, String label, String iconClass) {
        this.slug = slug;
        this.label = label;
        this.iconClass = iconClass;
    }

    public String getSlug() {
        return slug;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getIconClass() {
        return iconClass;
    }

    public void setIconClass(String iconClass) {
        this.iconClass = iconClass;
    }
}
