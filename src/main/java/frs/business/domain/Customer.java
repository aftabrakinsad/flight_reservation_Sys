package frs.business.domain;

public class Customer {
    private int id;
    private Integer userId; // nullable: walk-in customers have no login
    private String fullName;
    private String email;
    private String phone;
    private String address;
    private String dateOfBirth;
    private int loyaltyPoints;

    public Customer(int id, Integer userId, String fullName, String email, String phone, String address, String dateOfBirth, int loyaltyPoints) {
        this.id = id;
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.dateOfBirth = dateOfBirth;
        this.loyaltyPoints = loyaltyPoints;
    }

    public int getId() { return id; }
    public Integer getUserId() { return userId; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
    public String getDateOfBirth() { return dateOfBirth; }
    public int getLoyaltyPoints() { return loyaltyPoints; }

    public void setFullName(String fullName) { this.fullName = fullName; }
    public void setEmail(String email) { this.email = email; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setAddress(String address) { this.address = address; }
    public void setDateOfBirth(String dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public void setLoyaltyPoints(int loyaltyPoints) { this.loyaltyPoints = loyaltyPoints; }
}
