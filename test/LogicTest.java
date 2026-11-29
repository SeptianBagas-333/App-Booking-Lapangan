import exception.*;
import model.*;
import repository.*;
import service.*;

import java.nio.file.*;
import java.time.*;
import java.util.*;

/** Pengujian logika bisnis tanpa GUI. Jalankan dengan: java -ea LogicTest */
public class LogicTest {
    static int lulus = 0;
    static void cek(boolean kondisi, String nama) {
        if (!kondisi) throw new AssertionError("GAGAL: " + nama);
        lulus++;
        System.out.println("  [OK] " + nama);
    }
    static void hampir(double a, double b, String nama) { cek(Math.abs(a - b) < 0.01, nama + " (" + a + ")"); }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("bookingtest");
        UserRepository ur = new UserRepository(dir);
        LapanganRepository lr = new LapanganRepository(dir);
        BookingRepository br = new BookingRepository(dir, ur, lr);
        BookingService bs = new BookingService(br, lr, dir.resolve("struk"));
        AuthService auth = new AuthService(ur);

        Pelanggan budi = (Pelanggan) auth.login("budi", "budi123");    // GOLD 10%
        Pelanggan siti = (Pelanggan) auth.login("siti", "siti123");    // BIASA
        Lapangan futsal = lr.findById("FUT1").get();
        Lapangan padel = lr.findById("PAD1").get();

        System.out.println("== Auth");
        cek(auth.login("admin", "admin123") instanceof Admin, "login admin");
        try { auth.login("budi", "salah"); cek(false, "password salah ditolak"); }
        catch (LoginGagalException e) { cek(true, "password salah ditolak"); }
        Pelanggan baru = auth.registrasi("andi", "andi1", "Andi");
        cek(baru.getMember() == Member.BIASA, "registrasi berhasil");
        try { auth.registrasi("andi", "xxxx", "Dobel"); cek(false, "username dobel"); }
        catch (LoginGagalException e) { cek(true, "username dobel ditolak"); }

        System.out.println("== Biaya");
        LocalDate rabu = LocalDate.of(2026, 12, 2);       // hari kerja
        LocalDate sabtu = LocalDate.of(2026, 12, 5);
        hampir(futsal.hitungBiaya(rabu.atTime(10, 0), 1), 120000, "futsal siang weekday");
        hampir(futsal.hitungBiaya(rabu.atTime(18, 0), 1), 150000, "futsal jam sibuk (x1.25)");
        hampir(futsal.hitungBiaya(sabtu.atTime(10, 0), 1), 138000, "futsal weekend (x1.15)");
        hampir(futsal.hitungBiaya(sabtu.atTime(18, 0), 1), 172500, "futsal sibuk + weekend");
        hampir(futsal.hitungBiaya(rabu.atTime(16, 0), 2), 120000 + 150000, "durasi lintas jam sibuk");
        hampir(padel.hitungBiaya(rabu.atTime(10, 0), 1), 230000, "padel + biaya tambahan 30rb");
        hampir(bs.hitungRincian(futsal, rabu.atTime(10, 0), 1, budi).total, 108000, "diskon GOLD 10%");
        hampir(bs.hitungRincian(futsal, rabu.atTime(10, 0), 1, siti).total, 120000, "tanpa diskon");

        System.out.println("== Booking, bentrok, kedaluwarsa");
        LocalDateTime now = rabu.atTime(8, 0);
        Booking b1 = bs.buatBooking(siti, futsal, rabu.atTime(14, 0), 2, now);
        cek(b1.getStatus() == StatusBooking.MENUNGGU_BAYAR, "status awal menunggu bayar");
        cek(b1.getBatasBayar().equals(now.plusMinutes(30)), "batas bayar 30 menit");
        try { bs.buatBooking(budi, futsal, rabu.atTime(15, 0), 1, now); cek(false, "bentrok"); }
        catch (JadwalBentrokException e) { cek(true, "jadwal bentrok ditolak"); }
        bs.buatBooking(budi, lr.findById("FUT2").get(), rabu.atTime(15, 0), 1, now);
        cek(true, "lapangan lain di jam sama boleh");
        try { bs.buatBooking(siti, futsal, rabu.atTime(8, 30), 1, now); cek(false, "menit"); }
        catch (IllegalArgumentException e) { cek(true, "jam tidak penuh ditolak"); }
        try { bs.buatBooking(siti, futsal, rabu.atTime(8, 0), 1, now); cek(false, "terlalu dekat"); }
        catch (IllegalArgumentException e) { cek(true, "kurang dari 1 jam ditolak"); }
        try { bs.buatBooking(siti, futsal, rabu.atTime(21, 0), 2, now); cek(false, "tutup"); }
        catch (IllegalArgumentException e) { cek(true, "melewati jam tutup ditolak"); }

        LocalDateTime lewat = now.plusMinutes(31);
        try { bs.bayar(b1, new PembayaranEWallet(), lewat); cek(false, "bayar telat"); }
        catch (BatasBayarLewatException e) { cek(true, "bayar setelah batas ditolak"); }
        cek(b1.getStatus() == StatusBooking.DIBATALKAN, "otomatis dibatalkan tanpa refund");
        cek(bs.isSlotTersedia(futsal, rabu.atTime(14, 0), 2), "slot dibebaskan kembali");

        System.out.println("== Pembayaran & konfirmasi admin");
        Booking b2 = bs.buatBooking(siti, futsal, rabu.atTime(14, 0), 1, lewat);
        bs.bayar(b2, Pembayaran.dari("E-Wallet"), lewat);
        cek(b2.getStatus() == StatusBooking.LUNAS, "e-wallet langsung lunas");
        Booking b3 = bs.buatBooking(siti, futsal, rabu.atTime(16, 0), 1, lewat);
        bs.bayar(b3, Pembayaran.dari("Transfer"), lewat);
        cek(b3.getStatus() == StatusBooking.MENUNGGU_KONFIRMASI, "transfer menunggu konfirmasi");
        cek(!bs.getSemuaBooking().isEmpty() && b3.getDibayar() == 0, "belum ada uang masuk sebelum konfirmasi");
        bs.perbaruiStatus(lewat.plusHours(2));
        cek(b3.getStatus() == StatusBooking.MENUNGGU_KONFIRMASI, "batas 30 menit tidak berlaku setelah transfer");
        bs.konfirmasi(b3, lewat.plusHours(2));
        cek(b3.getStatus() == StatusBooking.LUNAS && b3.getDibayar() == b3.getTotal(), "admin konfirmasi -> lunas");

        System.out.println("== Refund");
        Booking r1 = lunas(bs, siti, lr.findById("BAS1").get(), LocalDate.of(2026, 12, 10).atTime(10, 0), now);
        hampir(r1.hitungRefund(LocalDate.of(2026, 12, 8).atTime(10, 0)), r1.getTotal(), "H-2: refund 100%");
        hampir(r1.hitungRefund(LocalDate.of(2026, 12, 9).atTime(10, 0)), r1.getTotal(), "tepat 24 jam: 100%");
        hampir(r1.hitungRefund(LocalDate.of(2026, 12, 9).atTime(12, 0)), r1.getTotal() / 2, "22 jam: 50%");
        hampir(r1.hitungRefund(LocalDate.of(2026, 12, 10).atTime(7, 0)), r1.getTotal() / 2, "tepat 3 jam: 50%");
        hampir(r1.hitungRefund(LocalDate.of(2026, 12, 10).atTime(8, 0)), 0, "2 jam: 0%");
        double refund = bs.batalkan(r1, LocalDate.of(2026, 12, 9).atTime(12, 0));
        hampir(refund, r1.getTotal() / 2, "batalkan lunas -> refund tersimpan");
        cek(r1.getStatus() == StatusBooking.DIBATALKAN, "status dibatalkan");
        try { bs.batalkan(r1, now); cek(false, "batal dua kali"); }
        catch (PembatalanTidakValidException e) { cek(true, "batal ulang ditolak"); }

        Booking pending = bs.buatBooking(siti, padel, LocalDate.of(2026, 12, 11).atTime(10, 0), 1, now);
        hampir(bs.batalkan(pending, now), 0, "batal sebelum bayar tanpa refund");

        System.out.println("== Selesai, laporan, struk");
        bs.perbaruiStatus(rabu.atTime(23, 0));
        cek(b2.getStatus() == StatusBooking.SELESAI, "lunas otomatis selesai setelah main");
        double expected = b2.getTotal() + b3.getTotal() + r1.getTotal() / 2;
        hampir(bs.totalPendapatan(), expected, "pendapatan bersih = lunas + sisa refund");
        Path struk = bs.cetakStruk(b2);
        cek(Files.readString(struk).contains("TOTAL"), "struk tercetak ke file");
        try { bs.cetakStruk(pending); cek(false, "struk"); }
        catch (IllegalStateException e) { cek(true, "struk ditolak untuk booking tidak lunas"); }

        System.out.println("== Persistensi CSV");
        BookingRepository br2 = new BookingRepository(dir, new UserRepository(dir), new LapanganRepository(dir));
        cek(br2.findAll().size() == br.findAll().size(), "jumlah booking sama setelah dimuat ulang");
        Booking muat = br2.findById(r1.getId()).get();
        cek(muat.getStatus() == StatusBooking.DIBATALKAN && Math.abs(muat.getRefund() - r1.getRefund()) < 0.01,
                "status dan refund terbaca benar dari CSV");

        System.out.println("== Upgrade Member Berbayar");
        UpgradeMemberRepository upr = new UpgradeMemberRepository(dir, ur);
        UpgradeMemberService us = new UpgradeMemberService(upr, ur);

        // 1. Validasi tarif baru & tier tidak valid
        hampir(us.hitungBiaya(Member.BIASA, Member.SILVER), 50000, "biaya BIASA -> SILVER 50rb");
        hampir(us.hitungBiaya(Member.BIASA, Member.GOLD), 75000, "biaya BIASA -> GOLD 75rb");
        hampir(us.hitungBiaya(Member.SILVER, Member.GOLD), 30000, "biaya SILVER -> GOLD 30rb");
        try { us.ajukanUpgrade(siti, Member.BIASA, Pembayaran.dari("E-Wallet"), now); cek(false, "tier sama"); }
        catch (IllegalArgumentException e) { cek(true, "upgrade ke tier sama ditolak"); }
        try { us.ajukanUpgrade(budi, Member.SILVER, Pembayaran.dari("E-Wallet"), now); cek(false, "downgrade"); }
        catch (IllegalArgumentException e) { cek(true, "downgrade GOLD -> SILVER ditolak"); }
        try { us.ajukanUpgrade(budi, Member.GOLD, Pembayaran.dari("E-Wallet"), now); cek(false, "gold ke gold"); }
        catch (IllegalArgumentException e) { cek(true, "GOLD tidak dapat upgrade lagi"); }

        // 2. Upgrade via E-Wallet (BIASA -> SILVER langsung LUNAS & diskon 5% aktif)
        UpgradeMember u1 = us.ajukanUpgrade(siti, Member.SILVER, Pembayaran.dari("E-Wallet"), now);
        cek(u1.getStatus() == StatusUpgrade.LUNAS, "e-wallet upgrade langsung lunas");
        cek(siti.getMember() == Member.SILVER, "tier siti langsung berubah ke SILVER");
        hampir(u1.getBiaya(), 50000, "biaya u1 tercatat 50rb");
        hampir(bs.hitungRincian(futsal, rabu.atTime(10, 0), 1, siti).total, 114000, "diskon SILVER 5% langsung berlaku");

        // 3. Upgrade via Transfer + validasi pengajuan ganda + konfirmasi admin (SILVER -> GOLD Rp30.000)
        UpgradeMember u2 = us.ajukanUpgrade(siti, Member.GOLD, Pembayaran.dari("Transfer"), now.plusMinutes(5));
        cek(u2.getStatus() == StatusUpgrade.MENUNGGU_KONFIRMASI, "transfer upgrade menunggu konfirmasi");
        cek(siti.getMember() == Member.SILVER, "tier belum berubah sebelum konfirmasi admin");
        hampir(u2.getBiaya(), 30000, "biaya u2 (SILVER -> GOLD) tercatat 30rb");
        try { us.ajukanUpgrade(siti, Member.GOLD, Pembayaran.dari("E-Wallet"), now.plusMinutes(6)); cek(false, "pengajuan ganda"); }
        catch (IllegalStateException e) { cek(true, "pengajuan ganda saat menunggu konfirmasi ditolak"); }
        us.konfirmasi(u2, now.plusMinutes(10));
        cek(u2.getStatus() == StatusUpgrade.LUNAS, "admin konfirmasi upgrade -> LUNAS");
        cek(siti.getMember() == Member.GOLD, "tier siti naik ke GOLD setelah konfirmasi");
        hampir(bs.hitungRincian(futsal, rabu.atTime(10, 0), 1, siti).total, 108000, "diskon GOLD 10% langsung berlaku");
        try { us.konfirmasi(u2, now.plusMinutes(11)); cek(false, "konfirmasi ulang"); }
        catch (IllegalStateException e) { cek(true, "konfirmasi ulang ditolak"); }

        // 4. Upgrade via Tunai + penolakan admin + pengajuan ulang (BIASA -> GOLD Rp75.000 untuk user 'baru')
        UpgradeMember u3 = us.ajukanUpgrade(baru, Member.GOLD, Pembayaran.dari("Tunai"), now.plusMinutes(15));
        cek(u3.getStatus() == StatusUpgrade.MENUNGGU_KONFIRMASI, "tunai upgrade menunggu konfirmasi");
        cek(baru.getMember() == Member.BIASA, "tier baru masih BIASA sebelum konfirmasi");
        hampir(u3.getBiaya(), 75000, "biaya u3 (BIASA -> GOLD) tercatat 75rb");
        us.batalkan(u3, now.plusMinutes(20));
        cek(u3.getStatus() == StatusUpgrade.DIBATALKAN, "admin batalkan pengajuan -> DIBATALKAN");
        cek(baru.getMember() == Member.BIASA, "tier baru tetap BIASA setelah ditolak");
        try { us.batalkan(u3, now.plusMinutes(21)); cek(false, "batal ulang"); }
        catch (IllegalStateException e) { cek(true, "pembatalan ulang ditolak"); }
        // Setelah dibatalkan, boleh mengajukan lagi
        UpgradeMember u4 = us.ajukanUpgrade(baru, Member.GOLD, Pembayaran.dari("Tunai"), now.plusMinutes(25));
        us.konfirmasi(u4, now.plusMinutes(30));
        cek(u4.getStatus() == StatusUpgrade.LUNAS && baru.getMember() == Member.GOLD, "pengajuan ulang & konfirmasi berhasil");

        // 5. Laporan pendapatan upgrade & gabungan dengan pendapatan booking (50rb + 30rb + 75rb = 155rb)
        hampir(us.totalPendapatan(), 50000 + 30000 + 75000, "pendapatan upgrade hanya hitung LUNAS (155rb)");
        cek(us.jumlahPerStatus().get(StatusUpgrade.LUNAS) == 3L, "jumlah upgrade LUNAS = 3");
        cek(us.jumlahPerStatus().get(StatusUpgrade.DIBATALKAN) == 1L, "jumlah upgrade DIBATALKAN = 1");
        cek(us.jumlahPerStatus().get(StatusUpgrade.MENUNGGU_KONFIRMASI) == 0L, "jumlah upgrade MENUNGGU_KONFIRMASI = 0");
        hampir(bs.totalPendapatan() + us.totalPendapatan(), expected + 155000, "total pendapatan bersih gabungan akurat");

        // 6. Batalkan & Downgrade (Revert Transaksi LUNAS)
        // siti punya u1 (BIASA->SILVER, LUNAS) lalu u2 (SILVER->GOLD, LUNAS); u1 tidak boleh di-revert sebelum u2
        try { us.batalkanDanDowngrade(u1, now.plusMinutes(35)); cek(false, "revert u1 lama ditolak"); }
        catch (IllegalStateException e) { cek(true, "revert transaksi LUNAS lama (BIASA->SILVER) saat sudah GOLD ditolak"); }
        // Transaksi DIBATALKAN tidak boleh di-revert
        try { us.batalkanDanDowngrade(u3, now.plusMinutes(35)); cek(false, "revert DIBATALKAN ditolak"); }
        catch (IllegalStateException e) { cek(true, "revert transaksi DIBATALKAN ditolak"); }
        // Revert u2 (SILVER->GOLD) berhasil -> status DIBATALKAN, tier siti kembali ke SILVER, pendapatan berkurang 30rb
        us.batalkanDanDowngrade(u2, now.plusMinutes(40));
        cek(u2.getStatus() == StatusUpgrade.DIBATALKAN, "batalkanDanDowngrade u2 -> status DIBATALKAN");
        cek(siti.getMember() == Member.SILVER, "tier siti turun kembali ke SILVER setelah revert u2");
        hampir(bs.hitungRincian(futsal, rabu.atTime(10, 0), 1, siti).total, 114000, "diskon siti kembali ke SILVER 5%");
        hampir(us.totalPendapatan(), 50000 + 75000, "pendapatan upgrade berkurang 30rb setelah revert u2 (125rb)");
        hampir(bs.totalPendapatan() + us.totalPendapatan(), expected + 125000, "total pendapatan gabungan berkurang 30rb");
        // Setelah u2 di-revert, u1 (BIASA->SILVER) kini transaksi LUNAS terbaru -> boleh di-revert kembali ke BIASA
        us.batalkanDanDowngrade(u1, now.plusMinutes(45));
        cek(u1.getStatus() == StatusUpgrade.DIBATALKAN, "batalkanDanDowngrade u1 setelah u2 di-revert -> DIBATALKAN");
        cek(siti.getMember() == Member.BIASA, "tier siti turun kembali ke BIASA setelah revert u1");
        hampir(bs.hitungRincian(futsal, rabu.atTime(10, 0), 1, siti).total, 120000, "diskon siti kembali tanpa diskon");
        hampir(us.totalPendapatan(), 75000, "pendapatan upgrade tersisa 75rb (hanya u4 yang masih LUNAS)");
        cek(us.jumlahPerStatus().get(StatusUpgrade.LUNAS) == 1L, "jumlah upgrade LUNAS menjadi 1");
        cek(us.jumlahPerStatus().get(StatusUpgrade.DIBATALKAN) == 3L, "jumlah upgrade DIBATALKAN menjadi 3");

        // 7. Persistensi upgrade_member.csv dan users.csv (termasuk hasil downgrade)
        UserRepository ur2 = new UserRepository(dir);
        UpgradeMemberRepository upr2 = new UpgradeMemberRepository(dir, ur2);
        Pelanggan sitiMuat = (Pelanggan) ur2.findByUsername("siti").get();
        Pelanggan baruMuat = (Pelanggan) ur2.findByUsername("andi").get();
        cek(sitiMuat.getMember() == Member.BIASA, "tier BIASA siti (hasil downgrade) tersimpan permanen di users.csv");
        cek(baruMuat.getMember() == Member.GOLD, "tier GOLD andi tersimpan permanen di users.csv");
        cek(upr2.findAll().size() == 4, "seluruh 4 transaksi upgrade terbaca dari upgrade_member.csv");
        UpgradeMember u2Muat = upr2.findById(u2.getId()).get();
        cek(u2Muat.getStatus() == StatusUpgrade.DIBATALKAN && u2Muat.getDariTier() == Member.SILVER
                && u2Muat.getKeTier() == Member.GOLD, "detail transaksi revert terbaca benar dari CSV");
        UpgradeMemberService us2 = new UpgradeMemberService(upr2, ur2);
        hampir(us2.totalPendapatan(), 75000, "total pendapatan upgrade konsisten setelah muat ulang CSV");

        // Sinkronisasi ulang Pelanggan aktif dari users.csv saat admin downgrade dari instance terpisah
        UpgradeMember u4Muat = upr2.findById(u4.getId()).get();
        us2.batalkanDanDowngrade(u4Muat, now.plusMinutes(50));
        us.segarkanPelanggan(baru);
        cek(baru.getMember() == Member.BIASA, "segarkanPelanggan menyinkronkan downgrade terbaru dari users.csv");

        System.out.println("== Salted SHA-256 & Ubah Profil");
        String saltAwal = baru.getPasswordSalt();
        cek(saltAwal != null && !saltAwal.isEmpty(), "registrasi baru menghasilkan passwordSalt");
        try { auth.ubahProfil(baru, "Andi Wijaya", "salah", "baru999"); cek(false, "password lama salah"); }
        catch (LoginGagalException e) { cek(true, "ubahProfil tolak password lama salah"); }
        try { auth.ubahProfil(baru, "Andi|Bad", "andi1", "baru999"); cek(false, "karakter pipa"); }
        catch (LoginGagalException e) { cek(true, "ubahProfil tolak karakter '|'"); }
        try { auth.ubahProfil(baru, "Andi Wijaya", "andi1", "123"); cek(false, "password baru pendek"); }
        catch (LoginGagalException e) { cek(true, "ubahProfil tolak password baru < 4 karakter"); }
        auth.ubahProfil(baru, "Andi Wijaya", "andi1", "andi999");
        cek("Andi Wijaya".equals(baru.getNama()), "nama pelanggan diperbarui setelah ubahProfil");
        cek(!baru.getPasswordSalt().isEmpty() && !baru.getPasswordSalt().equals(saltAwal),
                "salt baru digenerate ulang saat ubahProfil");
        try { auth.login("andi", "andi1"); cek(false, "password lama ditolak"); }
        catch (LoginGagalException e) { cek(true, "password lama ditolak setelah diganti"); }
        cek(auth.login("andi", "andi999").getNama().equals("Andi Wijaya"), "login dengan password baru berhasil");
        UserRepository ur3 = new UserRepository(dir);
        AuthService auth3 = new AuthService(ur3);
        User andiMuat = auth3.login("andi", "andi999");
        cek("Andi Wijaya".equals(andiMuat.getNama()) && !andiMuat.getPasswordSalt().isEmpty(),
                "nama & salted hash tersimpan persisten di users.csv");

        System.out.println("== Cari Lapangan Kosong (Lintas Lapangan)");
        LocalDate tglCari = LocalDate.of(2026, 12, 15);
        LocalDateTime nowCari = tglCari.atTime(8, 0);
        LocalDateTime slotCari = tglCari.atTime(10, 0);
        bs.buatBooking(budi, futsal, slotCari, 1, nowCari);
        List<Lapangan> semuaKosong = bs.cariLapanganKosong(slotCari, 1, null, nowCari);
        cek(semuaKosong.size() == lr.findAll().size() - 1, "cariLapanganKosong lintas jenis mengecualikan FUT1");
        cek(semuaKosong.stream().noneMatch(l -> l.getId().equals("FUT1")), "FUT1 tidak muncul di hasil kosong");
        cek(semuaKosong.stream().anyMatch(l -> l.getId().equals("PAD1")), "lapangan jenis lain (PAD1) muncul");
        List<Lapangan> futsalKosong = bs.cariLapanganKosong(slotCari, 1, JenisLapangan.FUTSAL, nowCari);
        cek(futsalKosong.size() == 1 && futsalKosong.get(0).getId().equals("FUT2"),
                "cariLapanganKosong dengan filter jenis FUTSAL hanya kembalikan FUT2");

        System.out.println("== Booking Berulang (Grup & Atomik)");
        LocalDateTime mulaiBerulang = LocalDate.of(2026, 12, 16).atTime(10, 0);
        List<Booking> grup = bs.buatBookingBerulang(budi, padel, mulaiBerulang, 1, 3, 7, nowCari);
        cek(grup.size() == 3, "booking berulang membuat 3 sesi");
        String gid = grup.get(0).getGrupId();
        cek(gid != null && gid.startsWith("GRP-"), "grupId diawali GRP-");
        cek(grup.stream().allMatch(x -> gid.equals(x.getGrupId())), "seluruh sesi memiliki grupId sama");
        cek(grup.get(1).getMulai().equals(mulaiBerulang.plusDays(7))
                && grup.get(2).getMulai().equals(mulaiBerulang.plusDays(14)), "interval mingguan +7 dan +14 hari");
        BookingRepository brGrup = new BookingRepository(dir, new UserRepository(dir), new LapanganRepository(dir));
        cek(gid.equals(brGrup.findById(grup.get(0).getId()).get().getGrupId()),
                "grupId booking berulang persisten di booking.csv");

        Lapangan bad2 = lr.findById("BAD2").get();
        bs.buatBooking(siti, bad2, LocalDate.of(2026, 12, 23).atTime(14, 0), 1, nowCari); // bentrok di minggu ke-2
        int jumlahSebelum = bs.getSemuaBooking().size();
        try {
            bs.buatBookingBerulang(budi, bad2, LocalDate.of(2026, 12, 16).atTime(14, 0), 1, 3, 7, nowCari);
            cek(false, "booking berulang bentrok ditolak");
        } catch (JadwalBentrokException e) {
            cek(true, "booking berulang bentrok di salah satu periode ditolak");
        }
        cek(bs.getSemuaBooking().size() == jumlahSebelum, "gagal booking berulang bersifat atomik (all-or-nothing)");

        System.out.println("== Booking Walk-in Admin");
        Lapangan bad1 = lr.findById("BAD1").get();
        Booking walkIn = bs.buatBookingWalkIn("Raka Tamu", bad1, tglCari.atTime(9, 0), 2, nowCari);
        cek(walkIn.getStatus() == StatusBooking.LUNAS, "booking walk-in langsung LUNAS");
        cek("Tunai (Walk-in)".equals(walkIn.getMetode()), "metode walk-in adalah Tunai (Walk-in)");
        cek(walkIn.getPelanggan().getId().startsWith("WALKIN-"), "pelangganId walk-in berawalan WALKIN-");
        cek("Raka Tamu".equals(walkIn.getNamaPelanggan()), "nama tamu walk-in tersimpan benar");
        hampir(walkIn.getDibayar(), walkIn.getTotal(), "walk-in langsung dibayar penuh");
        hampir(walkIn.getDiskon(), 0, "walk-in tidak mendapat diskon member");
        BookingRepository brWalk = new BookingRepository(dir, new UserRepository(dir), new LapanganRepository(dir));
        Booking walkMuat = brWalk.findById(walkIn.getId()).get();
        cek("Raka Tamu".equals(walkMuat.getNamaPelanggan()) && walkMuat.getStatus() == StatusBooking.LUNAS,
                "namaTamu & status walk-in persisten di booking.csv");

        System.out.println("== Reschedule Booking");
        Lapangan bas1 = lr.findById("BAS1").get();
        LocalDate tglRes = LocalDate.of(2026, 12, 18);
        LocalDateTime nowRes = tglRes.atTime(6, 0);
        Booking rs = bs.buatBooking(budi, bas1, tglRes.atTime(10, 0), 2, nowRes);
        bs.bayar(rs, Pembayaran.dari("E-Wallet"), nowRes);
        // Geser 10:00-12:00 ke 11:00-13:00 (tumpang tindih 1 jam dengan slot lama milik sendiri -> harus sukses)
        bs.reschedule(rs, tglRes.atTime(11, 0), 2, nowRes);
        cek(rs.getMulai().equals(tglRes.atTime(11, 0)) && rs.getDurasi() == 2,
                "reschedule overlap dengan slot lama sendiri berhasil");
        // Tolak < 3 jam sebelum jadwal lama (11:00 - 08:30 = 2.5 jam)
        try { bs.reschedule(rs, tglRes.atTime(15, 0), 2, tglRes.atTime(8, 30)); cek(false, "reschedule < 3 jam"); }
        catch (IllegalArgumentException e) { cek(true, "reschedule < 3 jam sebelum jadwal lama ditolak"); }
        // Tolak jadwal baru < 60 menit dari sekarang (sekarang 07:30, jadwal baru 08:00)
        try { bs.reschedule(rs, tglRes.atTime(8, 0), 2, tglRes.atTime(7, 30)); cek(false, "jadwal baru < 60 menit"); }
        catch (IllegalArgumentException e) { cek(true, "reschedule jadwal baru < 60 menit dari sekarang ditolak"); }
        // Tolak ubah durasi pada booking lunas
        try { bs.reschedule(rs, tglRes.atTime(15, 0), 1, nowRes); cek(false, "ubah durasi"); }
        catch (IllegalArgumentException e) { cek(true, "reschedule tidak boleh mengubah durasi booking lunas"); }
        // Tolak bentrok dengan booking orang lain
        bs.buatBooking(siti, bas1, tglRes.atTime(14, 0), 1, nowRes);
        try { bs.reschedule(rs, tglRes.atTime(13, 0), 2, nowRes); cek(false, "bentrok booking lain"); }
        catch (IllegalArgumentException e) { cek(true, "reschedule bentrok dengan booking lain ditolak"); }

        System.out.println("== Analitik Admin & Export CSV");
        Map<Integer, Long> okupansi = bs.okupansiPerJam();
        cek(okupansi.size() == BookingService.JAM_TUTUP - BookingService.JAM_BUKA,
                "okupansiPerJam mencakup seluruh 14 slot jam operasional");
        cek(okupansi.get(11) >= 1 && okupansi.get(12) >= 1,
                "okupansiPerJam menghitung slot hasil reschedule (11:00 & 12:00)");
        Map<LocalDate, Long> tren = bs.trenHarian();
        cek(tren.containsKey(tglRes) && tren.get(tglRes) >= 2, "trenHarian menghitung booking aktif per tanggal");
        Map<String, Long> top = bs.topPelanggan();
        cek(!top.isEmpty() && top.containsKey("Raka Tamu"), "topPelanggan menyertakan pelanggan & tamu walk-in");
        long prevCount = Long.MAX_VALUE;
        boolean urutDesc = true;
        for (Long cnt : top.values()) {
            if (cnt > prevCount) { urutDesc = false; break; }
            prevCount = cnt;
        }
        cek(urutDesc, "topPelanggan terurut menurun berdasarkan jumlah booking");
        Path fileCsv = dir.resolve("laporan-analitik-test.csv");
        bs.exportLaporanCsv(fileCsv);
        cek(Files.exists(fileCsv), "exportLaporanCsv berhasil membuat file CSV");
        String isiCsv = Files.readString(fileCsv);
        cek(isiCsv.contains("ANALITIK OKUPANSI PER JAM")
                && isiCsv.contains("TREN HARIAN")
                && isiCsv.contains("TOP PELANGGAN")
                && isiCsv.contains("Raka Tamu"), "isi file CSV analitik lengkap dan akurat");

        System.out.println("\nSEMUA " + lulus + " PENGUJIAN LULUS");
        try (var s = Files.walk(dir)) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
    }

    static Booking lunas(BookingService bs, Pelanggan p, Lapangan l, LocalDateTime mulai, LocalDateTime now) throws Exception {
        Booking b = bs.buatBooking(p, l, mulai, 1, now);
        bs.bayar(b, Pembayaran.dari("E-Wallet"), now);
        return b;
    }
}
