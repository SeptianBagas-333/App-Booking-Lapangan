package model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public abstract class User {
    private final String id;
    private final String username;
    private String passwordHash;
    private String nama;
    private String passwordSalt;

    protected User(String id, String username, String passwordHash, String nama) {
        this(id, username, "", passwordHash, nama);
    }

    protected User(String id, String username, String passwordSalt, String passwordHash, String nama) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.nama = nama;
        this.passwordSalt = passwordSalt == null ? "" : passwordSalt;
    }

    public abstract String getRole();

    public boolean cocokPassword(String passwordPlain) {
        String input = passwordSalt.isEmpty() ? hash(passwordPlain) : hash(passwordSalt + passwordPlain);
        return passwordHash.equals(input);
    }

    public static String hash(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public void setNama(String nama) {
    this.nama = nama;
    }

    public void setPasswordSalt(String passwordSalt) {
        this.passwordSalt = passwordSalt;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getPasswordSalt() {
        return passwordSalt;
    }

    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getNama() { return nama; }
}
