package service;

import exception.*;
import model.*;
import repository.BookingRepository;
import repository.LapanganRepository;
import util.Fmt;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.UUID;

public class BookingService {
    public static final int JAM_BUKA = 8;
    public static final int JAM_TUTUP = 22;
    public static final int MAKS_DURASI = 3;
    public static final int BATAS_BAYAR_MENIT = 30;
    public static final int MINIMAL_SEBELUM_MAIN_MENIT = 60;

    /** Hasil perhitungan biaya. */
    public static class Rincian {
        public final double sewa, diskon, total;
        public final String namaDiskon;
        Rincian(double sewa, double diskon, double total, String namaDiskon) {
            this.sewa = sewa; this.diskon = diskon; this.total = total; this.namaDiskon = namaDiskon;
        }
    }

    private final BookingRepository bookingRepo;
    private final LapanganRepository lapanganRepo;
    private final Path folderStruk;

    public BookingService(BookingRepository bookingRepo, LapanganRepository lapanganRepo, Path folderStruk) {
        this.bookingRepo = bookingRepo;
        this.lapanganRepo = lapanganRepo;
        this.folderStruk = folderStruk;
    }

    // ---------- query ----------
    public List<Lapangan> getLapangan() { return lapanganRepo.findAll(); }
    public List<Lapangan> getLapangan(JenisLapangan j) { return lapanganRepo.findByJenis(j); }
    public List<Booking> getSemuaBooking() { return bookingRepo.findAll(); }

    public List<Booking> getBookingPelanggan(Pelanggan p) {
        return bookingRepo.findAll().stream()
                .filter(b -> b.getPelanggan().getId().equals(p.getId())).collect(Collectors.toList());
    }

    public Optional<Booking> cariById(String id) { return bookingRepo.findById(id); }

    /** Booking aktif (mengunci slot) pada lapangan di jam tertentu, atau null. */
    public Booking cariBookingAktif(Lapangan l, LocalDateTime jam) {
        for (Booking b : bookingRepo.findAll())
            if (b.getStatus().mengunciSlot() && b.bentrok(l, jam, 1)) return b;
        return null;
    }

    public boolean isSlotTersedia(Lapangan l, LocalDateTime mulai, int durasi) {
        return isSlotTersedia(l, mulai, durasi, null);
    }

    /** Memeriksa ketersediaan slot dengan opsi mengabaikan satu booking (berguna saat reschedule). */
    public boolean isSlotTersedia(Lapangan l, LocalDateTime mulai, int durasi, Booking abaikan) {
        for (Booking b : bookingRepo.findAll()) {
            if (abaikan != null && b.getId().equals(abaikan.getId())) continue;
            if (b.getStatus().mengunciSlot() && b.bentrok(l, mulai, durasi)) return false;
        }
        return true;
    }

    public List<Lapangan> cariLapanganKosong(LocalDateTime mulai, int durasi, JenisLapangan filterJenis, LocalDateTime sekarang) {
        perbaruiStatus(sekarang);
        if (durasi < 1 || durasi > MAKS_DURASI)
            throw new IllegalArgumentException("Durasi booking 1 sampai " + MAKS_DURASI + " jam.");
        if (mulai.getMinute() != 0 || mulai.getHour() < JAM_BUKA || mulai.plusHours(durasi).toLocalDate().isAfter(mulai.toLocalDate())
                || mulai.getHour() + durasi > JAM_TUTUP)
            throw new IllegalArgumentException("Jam operasional " + JAM_BUKA + ":00 - " + JAM_TUTUP + ":00 (jam penuh).");
        if (mulai.isBefore(sekarang.plusMinutes(MINIMAL_SEBELUM_MAIN_MENIT)))
            throw new IllegalArgumentException("Booking minimal " + MINIMAL_SEBELUM_MAIN_MENIT + " menit sebelum waktu main.");

        List<Lapangan> kandidat = (filterJenis == null)
                ? lapanganRepo.findAll()
                : lapanganRepo.findByJenis(filterJenis);

        return kandidat.stream()
                .filter(l -> isSlotTersedia(l, mulai, durasi))
                .collect(Collectors.toList());
    }


    // ---------- biaya ----------
    public Rincian hitungRincian(Lapangan l, LocalDateTime mulai, int durasi, Pelanggan p) {
        double sewa = l.hitungBiaya(mulai, durasi);
        Diskon d = p.getDiskon();
        double potongan = d.hitungDiskon(sewa);
        return new Rincian(sewa, potongan, sewa - potongan, d.getNama());
    }

    // ---------- alur booking ----------
    public Booking buatBooking(Pelanggan p, Lapangan l, LocalDateTime mulai, int durasi, LocalDateTime sekarang)
            throws JadwalBentrokException {
        perbaruiStatus(sekarang);
        if (durasi < 1 || durasi > MAKS_DURASI)
            throw new IllegalArgumentException("Durasi booking 1 sampai " + MAKS_DURASI + " jam.");
        if (mulai.getMinute() != 0 || mulai.getHour() < JAM_BUKA || mulai.plusHours(durasi).toLocalDate().isAfter(mulai.toLocalDate())
                || mulai.getHour() + durasi > JAM_TUTUP)
            throw new IllegalArgumentException("Jam operasional " + JAM_BUKA + ":00 - " + JAM_TUTUP + ":00 (jam penuh).");
        if (mulai.isBefore(sekarang.plusMinutes(MINIMAL_SEBELUM_MAIN_MENIT)))
            throw new IllegalArgumentException("Booking minimal " + MINIMAL_SEBELUM_MAIN_MENIT + " menit sebelum waktu main.");
        if (!isSlotTersedia(l, mulai, durasi))
            throw new JadwalBentrokException("Jadwal bentrok dengan booking lain. Pilih jam lain.");

        Rincian r = hitungRincian(l, mulai, durasi, p);
        LocalDateTime batas = sekarang.plusMinutes(BATAS_BAYAR_MENIT);
        if (batas.isAfter(mulai)) batas = mulai;
        Booking b = new Booking(bookingRepo.nextId(), p, l, mulai, durasi, sekarang, batas,
                StatusBooking.MENUNGGU_BAYAR, "-", r.sewa, r.diskon, r.total, 0, 0);
        bookingRepo.tambah(b);
        return b;
    }

    public List<Booking> buatBookingBerulang(
            Pelanggan p,
            Lapangan l,
            LocalDateTime mulaiPertama,
            int durasi,
            int jumlahMinggu,
            LocalDateTime sekarang
    ) throws JadwalBentrokException {
        return buatBookingBerulang(p, l, mulaiPertama, durasi, jumlahMinggu, 7, sekarang);
    }

    public List<Booking> buatBookingBerulang(
            Pelanggan p,
            Lapangan l,
            LocalDateTime mulaiPertama,
            int durasi,
            int jumlahPeriode,
            int intervalHari,
            LocalDateTime sekarang
    ) throws JadwalBentrokException {

        if (jumlahPeriode < 2 || jumlahPeriode > 4) {
            throw new IllegalArgumentException("Booking berulang hanya 2 sampai 4 periode.");
        }
        if (intervalHari != 1 && intervalHari != 7) {
            throw new IllegalArgumentException("Interval hanya boleh harian atau mingguan.");
        }

        if (durasi < 1 || durasi > MAKS_DURASI) {
            throw new IllegalArgumentException(
                    "Durasi booking 1 sampai " + MAKS_DURASI + " jam."
            );
        }

        perbaruiStatus(sekarang);

        List<LocalDateTime> semuaJadwal = new ArrayList<>();

        for (int periode = 0; periode < jumlahPeriode; periode++) {
            LocalDateTime jadwal = mulaiPertama.plusDays((long) periode * intervalHari);

            if (jadwal.isBefore(sekarang.plusMinutes(MINIMAL_SEBELUM_MAIN_MENIT))) {
                throw new IllegalArgumentException(
                        "Salah satu jadwal terlalu dekat dengan waktu sekarang."
                );
            }

            if (jadwal.getMinute() != 0
                    || jadwal.getHour() < JAM_BUKA
                    || jadwal.getHour() + durasi > JAM_TUTUP) {
                throw new IllegalArgumentException(
                        "Ada jadwal yang berada di luar jam operasional."
                );
            }

            if (!isSlotTersedia(l, jadwal, durasi)) {
                throw new JadwalBentrokException(
                        "Booking berulang gagal karena salah satu minggu sudah terisi."
                );
            }

            semuaJadwal.add(jadwal);
        }

        String grupId = "GRP-" + UUID.randomUUID();
        List<Booking> hasil = new ArrayList<>();

        for (LocalDateTime jadwal : semuaJadwal) {
            Rincian r = hitungRincian(l, jadwal, durasi, p);
            LocalDateTime batas = sekarang.plusMinutes(BATAS_BAYAR_MENIT);
            if (batas.isAfter(jadwal)) batas = jadwal;

            Booking b = new Booking(
                    bookingRepo.nextId(),
                    p,
                    l,
                    jadwal,
                    durasi,
                    sekarang,
                    batas,
                    StatusBooking.MENUNGGU_BAYAR,
                    "-",
                    r.sewa,
                    r.diskon,
                    r.total,
                    0,
                    0
            );

            b.setGrupId(grupId);
            bookingRepo.tambah(b);
            hasil.add(b);
        }

        return hasil;
    }

    /** Booking langsung oleh admin untuk tamu tanpa akun; langsung lunas tunai. */
    public Booking buatBookingWalkIn(String namaTamu, Lapangan l, LocalDateTime mulai,
                                     int durasi, LocalDateTime sekarang)
            throws JadwalBentrokException {
        if (namaTamu == null || namaTamu.isBlank())
            throw new IllegalArgumentException("Nama tamu wajib diisi.");
        perbaruiStatus(sekarang);
        if (durasi < 1 || durasi > MAKS_DURASI)
            throw new IllegalArgumentException("Durasi booking 1 sampai " + MAKS_DURASI + " jam.");
        if (mulai.getMinute() != 0 || mulai.getHour() < JAM_BUKA
                || mulai.isBefore(sekarang) || mulai.getHour() + durasi > JAM_TUTUP)
            throw new IllegalArgumentException("Jadwal walk-in harus berada pada jam operasional dan belum dimulai.");
        if (!isSlotTersedia(l, mulai, durasi))
            throw new JadwalBentrokException("Jadwal bentrok dengan booking lain.");

        String id = bookingRepo.nextId();
        Pelanggan tamu = new Pelanggan("WALKIN-" + id, "-", "", namaTamu.trim(), Member.BIASA);
        Rincian r = hitungRincian(l, mulai, durasi, tamu);
        Booking b = new Booking(id, tamu, l, mulai, durasi, sekarang, mulai,
                StatusBooking.LUNAS, "Tunai (Walk-in)", r.sewa, r.diskon, r.total, r.total, 0);
        bookingRepo.tambah(b);
        return b;
    }

    public void bayar(Booking b, Pembayaran metode, LocalDateTime sekarang) throws BatasBayarLewatException {
        perbaruiStatus(sekarang);
        if (b.getStatus() == StatusBooking.DIBATALKAN)
            throw new BatasBayarLewatException("Batas waktu pembayaran sudah lewat, booking dibatalkan otomatis.");
        if (!b.getStatus().bolehDibayar())
            throw new IllegalStateException("Booking berstatus '" + b.getStatus() + "' tidak dapat dibayar.");
        b.setMetode(metode.getNamaMetode());
        if (metode.perluKonfirmasiAdmin()) {
            b.setStatus(StatusBooking.MENUNGGU_KONFIRMASI);
        } else {
            b.setStatus(StatusBooking.LUNAS);
            b.setDibayar(b.getTotal());
        }
        bookingRepo.simpan();
    }

    public void konfirmasi(Booking b, LocalDateTime sekarang) {
        perbaruiStatus(sekarang);
        if (!b.getStatus().bolehDikonfirmasi())
            throw new IllegalStateException("Hanya booking 'Menunggu Konfirmasi' yang dapat dikonfirmasi.");
        b.setStatus(StatusBooking.LUNAS);
        b.setDibayar(b.getTotal());
        bookingRepo.simpan();
    }

    /** Membatalkan booking. Refund hanya jika sudah LUNAS, sesuai kebijakan. Mengembalikan jumlah refund. */
    public double batalkan(Booking b, LocalDateTime sekarang) throws PembatalanTidakValidException {
        perbaruiStatus(sekarang);
        if (!b.getStatus().bolehDibatalkan())
            throw new PembatalanTidakValidException("Booking berstatus '" + b.getStatus() + "' tidak dapat dibatalkan.");
        if (!b.bolehDibatalkan(sekarang))
            throw new PembatalanTidakValidException("Waktu main sudah dimulai, booking tidak dapat dibatalkan.");
        double refund = b.hitungRefund(sekarang);
        b.setRefund(refund);
        b.setStatus(StatusBooking.DIBATALKAN);
        bookingRepo.simpan();
        return refund;
    }

    /** Reschedule booking LUNAS (minimal H-3 jam, jadwal baru minimal H-60 menit, durasi tetap). */
    public void reschedule(
            Booking b,
            LocalDateTime mulaiBaru,
            int durasiBaru,
            LocalDateTime sekarang
    ) {
        perbaruiStatus(sekarang);

        if (b.getStatus() != StatusBooking.LUNAS) {
            throw new IllegalStateException(
                    "Hanya booking lunas yang dapat diubah jadwal."
            );
        }

        if (!sekarang.isBefore(b.getMulai())) {
            throw new IllegalArgumentException(
                    "Jadwal yang sudah dimulai tidak dapat diubah."
            );
        }

        long menitSebelumMain =
                java.time.Duration.between(sekarang, b.getMulai()).toMinutes();

        if (menitSebelumMain < 3 * 60) {
            throw new IllegalArgumentException(
                    "Reschedule minimal 3 jam sebelum waktu main."
            );
        }

        if (durasiBaru != b.getDurasi()) {
            throw new IllegalArgumentException(
                    "Durasi booking yang sudah lunas tidak dapat diubah saat reschedule."
            );
        }

        if (durasiBaru < 1 || durasiBaru > MAKS_DURASI) {
            throw new IllegalArgumentException(
                    "Durasi booking 1 sampai " + MAKS_DURASI + " jam."
            );
        }

        if (mulaiBaru == null
                || mulaiBaru.getMinute() != 0
                || mulaiBaru.getHour() < JAM_BUKA
                || mulaiBaru.plusHours(durasiBaru).toLocalDate().isAfter(mulaiBaru.toLocalDate())
                || mulaiBaru.getHour() + durasiBaru > JAM_TUTUP) {
            throw new IllegalArgumentException(
                    "Jadwal berada di luar jam operasional."
            );
        }

        if (mulaiBaru.isBefore(sekarang.plusMinutes(MINIMAL_SEBELUM_MAIN_MENIT))) {
            throw new IllegalArgumentException(
                    "Jadwal baru minimal " + MINIMAL_SEBELUM_MAIN_MENIT + " menit sebelum waktu main."
            );
        }

        if (!isSlotTersedia(b.getLapangan(), mulaiBaru, durasiBaru, b)) {
            throw new IllegalArgumentException(
                    "Jadwal baru bentrok dengan booking lain."
            );
        }

        b.setMulai(mulaiBaru);
        b.setDurasi(durasiBaru);

        bookingRepo.simpan();
    }

    /** Lazy expiration: dipanggil saat buka aplikasi, cek jadwal, dan oleh Timer. */
    public void perbaruiStatus(LocalDateTime sekarang) {
        boolean berubah = false;
        for (Booking b : bookingRepo.findAll()) {
            if (b.isKedaluwarsa(sekarang)) {
                b.setStatus(StatusBooking.DIBATALKAN);
                berubah = true;
            } else if (b.getStatus() == StatusBooking.MENUNGGU_KONFIRMASI && !sekarang.isBefore(b.getMulai())) {
                b.setStatus(StatusBooking.DIBATALKAN);  // admin tidak konfirmasi sampai waktu main
                berubah = true;
            } else if (b.getStatus() == StatusBooking.LUNAS && !sekarang.isBefore(b.getSelesai())) {
                b.setStatus(StatusBooking.SELESAI);
                berubah = true;
            }
        }
        if (berubah) bookingRepo.simpan();
    }

    // ---------- laporan ----------
    public double pendapatanBersih(Booking b) { return b.getDibayar() - b.getRefund(); }

    public double totalPendapatan() {
        return bookingRepo.findAll().stream().mapToDouble(this::pendapatanBersih).sum();
    }

    public Map<JenisLapangan, Double> pendapatanPerJenis() {
        Map<JenisLapangan, Double> m = new EnumMap<>(JenisLapangan.class);
        for (JenisLapangan j : JenisLapangan.values()) m.put(j, 0.0);
        for (Booking b : bookingRepo.findAll()) m.merge(b.getLapangan().getJenis(), pendapatanBersih(b), Double::sum);
        return m;
    }

    public Map<StatusBooking, Long> jumlahPerStatus() {
        Map<StatusBooking, Long> m = new EnumMap<>(StatusBooking.class);
        for (StatusBooking s : StatusBooking.values()) m.put(s, 0L);
        for (Booking b : bookingRepo.findAll()) m.merge(b.getStatus(), 1L, Long::sum);
        return m;
    }

    public Map<Integer, Long> okupansiPerJam() {
    Map<Integer, Long> hasil = new LinkedHashMap<>();

    for (int jam = JAM_BUKA; jam < JAM_TUTUP; jam++) {
        hasil.put(jam, 0L);
    }

    for (Booking b : bookingRepo.findAll()) {
        if (b.getStatus() == StatusBooking.DIBATALKAN) continue;

        for (int jam = b.getMulai().getHour();
             jam < b.getSelesai().getHour();
             jam++) {

            if (hasil.containsKey(jam)) {
                hasil.merge(jam, 1L, Long::sum);
            }
        }
    }

    return hasil;
}

public Map<LocalDate, Long> trenHarian() {
    Map<LocalDate, Long> hasil = new TreeMap<>();

    for (Booking b : bookingRepo.findAll()) {
        if (b.getStatus() == StatusBooking.DIBATALKAN) continue;

        hasil.merge(
                b.getMulai().toLocalDate(),
                1L,
                Long::sum
        );
    }

    return hasil;
}

public Map<String, Long> topPelanggan() {
    Map<String, Long> hasil = new HashMap<>();

    for (Booking b : bookingRepo.findAll()) {
        if (b.getStatus() == StatusBooking.DIBATALKAN) continue;

        String nama = b.getPelanggan().getNama();
        hasil.merge(nama, 1L, Long::sum);
    }

    List<Map.Entry<String, Long>> urut =
            new ArrayList<>(hasil.entrySet());

    urut.sort(
            Map.Entry.<String, Long>comparingByValue()
                    .reversed()
                    .thenComparing(Map.Entry.comparingByKey())
    );

    Map<String, Long> hasilUrut = new LinkedHashMap<>();

    for (Map.Entry<String, Long> e : urut) {
        hasilUrut.put(e.getKey(), e.getValue());
    }

    return hasilUrut;
}

public void exportLaporanCsv(Path tujuan) throws IOException {
    StringBuilder csv = new StringBuilder();

    csv.append("ANALITIK OKUPANSI PER JAM\n");
    csv.append("Jam,Total Booking\n");

    for (Map.Entry<Integer, Long> e : okupansiPerJam().entrySet()) {
        csv.append(e.getKey())
                .append(":00,")
                .append(e.getValue())
                .append("\n");
    }

    csv.append("\nTREN HARIAN\n");
    csv.append("Tanggal,Total Booking\n");

    for (Map.Entry<LocalDate, Long> e : trenHarian().entrySet()) {
        csv.append(e.getKey())
                .append(",")
                .append(e.getValue())
                .append("\n");
    }

    csv.append("\nTOP PELANGGAN\n");
    csv.append("Pelanggan,Total Booking\n");

    for (Map.Entry<String, Long> e : topPelanggan().entrySet()) {
        String nama = e.getKey().replace("\"", "\"\"");
        csv.append("\"")
                .append(nama)
                .append("\",")
                .append(e.getValue())
                .append("\n");
    }

    Files.writeString(
            tujuan,
            csv.toString(),
            StandardCharsets.UTF_8
    );
}

    // ---------- struk ----------
    public String buatTeksStruk(Booking b) {
        StringBuilder sb = new StringBuilder();
        sb.append("==============================\n");
        sb.append("   STRUK BOOKING LAPANGAN\n");
        sb.append("==============================\n");
        sb.append(String.format("No. Booking : %s%n", b.getId()));
        sb.append(String.format("Pelanggan   : %s%n", b.getPelanggan().getNama()));
        sb.append(String.format("Lapangan    : %s (%s)%n", b.getLapangan().getNama(), b.getLapangan().getJenis()));
        sb.append(String.format("Tanggal     : %s%n", b.getMulai().format(Fmt.TANGGAL)));
        sb.append(String.format("Jam         : %s - %s (%d jam)%n", b.getMulai().format(Fmt.JAM),
                b.getSelesai().format(Fmt.JAM), b.getDurasi()));
        sb.append("------------------------------\n");
        sb.append(String.format("Biaya sewa  : %s%n", Fmt.rp(b.getSubtotal())));
        sb.append(String.format("Diskon      : -%s%n", Fmt.rp(b.getDiskon())));
        sb.append(String.format("TOTAL       : %s%n", Fmt.rp(b.getTotal())));
        sb.append(String.format("Metode      : %s%n", b.getMetode()));
        sb.append(String.format("Status      : %s%n", b.getStatus()));
        if (b.getRefund() > 0) sb.append(String.format("Refund      : %s%n", Fmt.rp(b.getRefund())));
        sb.append("==============================\n");
        sb.append("Terima kasih telah memesan!\n");
        return sb.toString();
    }

    public Path cetakStruk(Booking b) throws IOException {
        if (b.getStatus() != StatusBooking.LUNAS && b.getStatus() != StatusBooking.SELESAI)
            throw new IllegalStateException("Struk hanya tersedia untuk booking yang sudah lunas.");
        Files.createDirectories(folderStruk);
        Path f = folderStruk.resolve("STRUK-" + b.getId() + ".txt");
        Files.writeString(f, buatTeksStruk(b), StandardCharsets.UTF_8);
        return f;
    }
}
