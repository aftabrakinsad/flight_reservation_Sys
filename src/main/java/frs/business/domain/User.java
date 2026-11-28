package frs.business.domain;

public class User {
    private int id;
    private String username;
    private String passwordHash;
    private String salt;
    private Role role;
    private String fullName;
    private String email;

    public User(int id, String username, String passwordHash, String salt, Role role, String fullName, String email) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.salt = salt;
        this.role = role;
        this.fullName = fullName;
        this.email = email;
    }

    public int getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getSalt() { return salt; }
    public Role getRole() { return role; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
}
