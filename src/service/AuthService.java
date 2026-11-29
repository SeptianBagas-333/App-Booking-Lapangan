package service;

import exception.LoginGagalException;
import model.*;
import repository.UserRepository;

import java.security.SecureRandom;
import java.util.Base64;

public class AuthService {
    private final UserRepository repo;

    public AuthService(UserRepository repo) { this.repo = repo; }

    public User login(String username, String password) throws LoginGagalException {
        User u = repo.findByUsername(username.trim())
                .orElseThrow(() -> new LoginGagalException("Username atau password salah."));
        if (!u.cocokPassword(password)) throw new LoginGagalException("Username atau password salah.");
        return u;
    }

    public void ubahProfil(
        User user,
        String namaBaru,
        String passwordLama,
        String passwordBaru
    ) throws LoginGagalException {
        String nama = namaBaru == null ? "" : namaBaru.trim();
        if (nama.isEmpty() || nama.contains("|"))
            throw new LoginGagalException("Nama wajib diisi dan tidak boleh mengandung '|'.");
        if (!user.cocokPassword(passwordLama))
            throw new LoginGagalException("Password lama salah.");
        if (passwordBaru == null || passwordBaru.length() < 4)
            throw new LoginGagalException("Password baru minimal 4 karakter.");

        String salt = buatSalt();
        repo.perbaruiProfil(user, nama, salt, User.hash(salt + passwordBaru));
    }

    public Pelanggan registrasi(String username, String password, String nama) throws LoginGagalException {
        username = username.trim();
        nama = nama.trim();
        if (username.length() < 3 || password.length() < 4 || nama.isEmpty())
            throw new LoginGagalException("Username minimal 3 karakter, password minimal 4 karakter, nama wajib diisi.");
        if (username.contains("|") || nama.contains("|"))
            throw new LoginGagalException("Karakter '|' tidak diperbolehkan.");
        if (repo.findByUsername(username).isPresent())
            throw new LoginGagalException("Username sudah dipakai.");
        String salt = buatSalt();
        Pelanggan p = new Pelanggan(repo.nextId(), username, salt, User.hash(salt + password), nama, Member.BIASA);
        repo.tambah(p);
        return p;
    }

    private String buatSalt() {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }
}
