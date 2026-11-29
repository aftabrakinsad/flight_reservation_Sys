package frs.business.domain;

public class Promotion {
    private int id;
    private String title;
    private String description;
    private String code;
    private int discountPercent;
    private boolean active;

    public Promotion(int id, String title, String description, String code, int discountPercent, boolean active) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.code = code;
        this.discountPercent = discountPercent;
        this.active = active;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getCode() { return code; }
    public int getDiscountPercent() { return discountPercent; }
    public boolean isActive() { return active; }
}
