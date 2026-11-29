package model;

public class Admin extends User {
    public Admin(String id, String username, String passwordHash, String nama) {
        super(id, username, passwordHash, nama);
    }

    public Admin(String id, String username, String salt, String passwordHash, String nama) {
        super(id, username, salt, passwordHash, nama);
    }
    @Override public String getRole() { return "ADMIN"; }
}
