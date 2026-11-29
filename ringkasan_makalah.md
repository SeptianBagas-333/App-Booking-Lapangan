# Ringkasan Teknis Proyek App-Booking-Lapangan (ArenaBook)

Dokumen ini merupakan rangkuman teknis lengkap berdasarkan seluruh kode sumber final pada folder `src/`, `test/`, dan `data/` proyek **Sistem Booking Lapangan Olahraga (ArenaBook)** berbasis Java Swing murni (JDK 17+, tanpa dependensi/library eksternal).

---

## 1. Struktur Direktori Final

Total kode sumber: **41 file Java** di `src/`, **2 file pengujian** di `test/`, dan **4 file data CSV** di `data/`.

```text
App-Booking-Lapangan/
├── src/
│   ├── Main.java
│   ├── exception/
│   │   ├── BatasBayarLewatException.java
│   │   ├── JadwalBentrokException.java
│   │   ├── LoginGagalException.java
│   │   └── PembatalanTidakValidException.java
│   ├── model/
│   │   ├── Admin.java
│   │   ├── Booking.java
│   │   ├── Cancelable.java
│   │   ├── Diskon.java
│   │   ├── DiskonMember.java
│   │   ├── DiskonTanpa.java
│   │   ├── JenisLapangan.java
│   │   ├── Lapangan.java
│   │   ├── LapanganBadminton.java
│   │   ├── LapanganBasket.java
│   │   ├── LapanganFutsal.java
│   │   ├── LapanganMinisoccer.java
│   │   ├── LapanganPadel.java
│   │   ├── Member.java
│   │   ├── Pelanggan.java
│   │   ├── Pembayaran.java
│   │   ├── PembayaranEWallet.java
│   │   ├── PembayaranTransfer.java
│   │   ├── PembayaranTunai.java
│   │   ├── StatusBooking.java
│   │   ├── StatusUpgrade.java
│   │   ├── UpgradeMember.java
│   │   └── User.java
│   ├── repository/
│   │   ├── BookingRepository.java
│   │   ├── CsvFile.java
│   │   ├── LapanganRepository.java
│   │   ├── UpgradeMemberRepository.java
│   │   └── UserRepository.java
│   ├── service/
│   │   ├── AuthService.java
│   │   ├── BookingService.java
│   │   └── UpgradeMemberService.java
│   ├── util/
│   │   └── Fmt.java
│   └── view/
│       ├── AdminFrame.java
│       ├── LoginFrame.java
│       ├── PelangganFrame.java
│       └── UiUtil.java
├── test/
│   ├── GuiSmoke.java
│   └── LogicTest.java
└── data/
    ├── booking.csv
    ├── lapangan.csv
    ├── upgrade_member.csv
    └── users.csv
```

### Skema Penyimpanan Data CSV (`data/`, pemisah kolom `|`, UTF-8)
| File | Format Kolom | Keterangan |
|---|---|---|
| `data/users.csv` | `id\|role\|username\|passwordHash\|nama\|member` | Menyimpan akun Admin (`member = -`) dan Pelanggan (`BIASA`/`SILVER`/`GOLD`). Dibuat otomatis dengan 3 akun awal (`admin`, `budi`, `siti`) jika belum ada. |
| `data/lapangan.csv` | `id\|jenis\|nama` | Menyimpan daftar fasilitas lapangan. Dibuat otomatis dengan 9 lapangan bawaan dari 5 cabang olahraga jika belum ada. |
| `data/booking.csv` | `id\|pelangganId\|lapanganId\|mulai\|durasi\|waktuDibuat\|batasBayar\|status\|metode\|subtotal\|diskon\|total\|dibayar\|refund` | Menyimpan seluruh riwayat dan status transaksi reservasi lapangan. |
| `data/upgrade_member.csv` | `id\|pelangganId\|dariTier\|keTier\|biaya\|metode\|status\|waktuPengajuan\|waktuSelesai` | Menyimpan riwayat pengajuan, konfirmasi, pembatalan, maupun revert/downgrade upgrade member. |

---

## 2. Inventaris Kelas & Konsep PBO per Package

### A. Default Package (`src/Main.java`)
- **`Main`** (`public class`)
  - **Method**: `main(String[] args)`
  - **Fungsi**: Titik masuk (entry point) aplikasi. Menginisialisasi tema terang global melalui `UiUtil.initTemaTerang()`, membentuk seluruh repository (`UserRepository`, `LapanganRepository`, `BookingRepository`, `UpgradeMemberRepository`) dan service (`BookingService`, `UpgradeMemberService`, `AuthService`), menjalankan *lazy expiration* awal (`bs.perbaruiStatus(LocalDateTime.now())`), lalu membuka `LoginFrame` dalam mode layar penuh melalui `UiUtil.tampilkanMaksimal(...)` di Event Dispatch Thread (EDT).

### B. Package `model` (23 File)

#### 1. Abstract Classes
- **`model.User`** (`public abstract class`)
  - **Atribut**: `id`, `username`, `passwordHash`, `nama` (seluruhnya `private final`).
  - **Method**: `abstract getRole()`, `cocokPassword(String)`, `static hash(String)` (SHA-256 hex), serta getter `getId()`, `getUsername()`, `getPasswordHash()`, `getNama()`.
- **`model.Lapangan`** (`public abstract class`)
  - **Konstanta**: `PENGALI_JAM_SIBUK = 1.25`, `PENGALI_AKHIR_PEKAN = 1.15`.
  - **Atribut**: `id`, `nama` (`private final`).
  - **Method**: `abstract getJenis()`, `abstract getTarifDasar()`, `getBiayaTambahan()` (default `0`), `getKeterangan()` (default `""`), `static isJamSibuk(int)`, `static isAkhirPekan(LocalDate)`, `hitungBiaya(LocalDateTime, int)` (Template Method yang memanfaatkan polymorphism subclass), `getId()`, `getNama()`, `toString()`.

#### 2. Interfaces
- **`model.Diskon`** (`public interface`)
  - **Method**: `hitungDiskon(double subtotal)`, `getNama()`.
  - **Fungsi**: Kontrak *Strategy Pattern* perhitungan potongan harga berdasarkan level member.
- **`model.Cancelable`** (`public interface`)
  - **Method**: `bolehDibatalkan(LocalDateTime sekarang)`, `hitungRefund(LocalDateTime sekarang)`.
  - **Fungsi**: Kontrak abstraksi untuk entitas transaksi yang dapat dibatalkan dan dihitung nilai refund-nya.
- **`model.Pembayaran`** (`public interface`)
  - **Konstanta**: `DAFTAR_METODE = {"E-Wallet", "Transfer", "Tunai"}`.
  - **Method**: `perluKonfirmasiAdmin()`, `getNamaMetode()`, serta factory statis `static Pembayaran dari(String nama)`.

#### 3. Concrete Classes
- **`model.Admin`** (`extends User`)
  - **Method**: Override `getRole()` mengembalikan `"ADMIN"`.
- **`model.Pelanggan`** (`extends User`)
  - **Atribut**: `private Member member`.
  - **Method**: Override `getRole()` (`"PELANGGAN"`), `getMember()`, `setMember(Member)`, dan `getDiskon()` yang mengembalikan strategi `DiskonTanpa` (jika `BIASA`) atau `DiskonMember(member)`.
- **`model.LapanganFutsal`** (`extends Lapangan`) — `FUTSAL`, tarif dasar `Rp120.000/jam`, biaya tambahan `Rp0`, keterangan `"Rumput sintetis"`.
- **`model.LapanganMinisoccer`** (`extends Lapangan`) — `MINISOCCER`, tarif dasar `Rp350.000/jam`, biaya tambahan `Rp25.000`, keterangan `"Biaya tambahan: lampu dan wasit"`.
- **`model.LapanganBasket`** (`extends Lapangan`) — `BASKET`, tarif dasar `Rp150.000/jam`, biaya tambahan `Rp0`, keterangan `"Lantai indoor"`.
- **`model.LapanganBadminton`** (`extends Lapangan`) — `BADMINTON`, tarif dasar `Rp50.000/jam`, biaya tambahan `Rp10.000`, keterangan `"Biaya tambahan: shuttlecock"`.
- **`model.LapanganPadel`** (`extends Lapangan`) — `PADEL`, tarif dasar `Rp200.000/jam`, biaya tambahan `Rp30.000`, keterangan `"Biaya tambahan: sewa raket dan bola"`.
- **`model.Booking`** (`implements Cancelable`)
  - **Atribut**: `id`, `pelanggan` (*composition*), `lapangan` (*composition*), `mulai`, `durasi`, `waktuDibuat`, `batasBayar`, `status`, `metode`, `subtotal`, `diskon`, `total`, `dibayar`, `refund`.
  - **Method**: `getSelesai()`, `isKedaluwarsa(LocalDateTime)`, `bentrok(Lapangan, LocalDateTime, int)`, override `bolehDibatalkan(LocalDateTime)`, override `hitungRefund(LocalDateTime)`, serta getter & setter status/metode/dibayar/refund.
- **`model.UpgradeMember`** (`public class`)
  - **Atribut**: `id`, `pelanggan`, `dariTier`, `keTier`, `biaya`, `metode`, `status`, `waktuPengajuan`, `waktuSelesai`.
  - **Method**: Getter seluruh atribut, `setStatus(StatusUpgrade)`, `setWaktuSelesai(LocalDateTime)`.
- **`model.DiskonMember`** (`implements Diskon`)
  - **Atribut**: `private final Member member`.
  - **Method**: `hitungDiskon(subtotal)` (`subtotal * member.getPersen() / 100.0`), `getNama()`.
- **`model.DiskonTanpa`** (`implements Diskon`)
  - **Method**: `hitungDiskon(subtotal)` (`0`), `getNama()` (`"Tanpa diskon"`).
- **`model.PembayaranEWallet`** (`implements Pembayaran`) — `perluKonfirmasiAdmin() -> false`, `getNamaMetode() -> "E-Wallet"`.
- **`model.PembayaranTransfer`** (`implements Pembayaran`) — `perluKonfirmasiAdmin() -> true`, `getNamaMetode() -> "Transfer"`.
- **`model.PembayaranTunai`** (`implements Pembayaran`) — `perluKonfirmasiAdmin() -> true`, `getNamaMetode() -> "Tunai"`.

#### 4. Enums
- **`model.Member`**: `BIASA(0)`, `SILVER(5)`, `GOLD(10)` — menyimpan `persen` diskon dengan `getPersen()`.
- **`model.JenisLapangan`**: `FUTSAL`, `MINISOCCER`, `BASKET`, `BADMINTON`, `PADEL` — menyimpan `label` ramah pengguna melalui `toString()`.
- **`model.StatusBooking`**: `MENUNGGU_BAYAR`, `MENUNGGU_KONFIRMASI`, `LUNAS`, `DIBATALKAN`, `SELESAI` — memuat aturan transisi state langsung di dalam enum: `bolehDibayar()`, `bolehDikonfirmasi()`, `bolehDibatalkan()`, dan `mengunciSlot()`.
- **`model.StatusUpgrade`**: `MENUNGGU_KONFIRMASI`, `LUNAS`, `DIBATALKAN` — memuat aturan transisi state: `bolehDikonfirmasi()`, `bolehDibatalkan()`, `bolehDiRevert()`.

### C. Package `repository` (5 File)
- **`repository.CsvFile`** (`final class`, package-private)
  - **Method**: `static baca(Path)` (membaca UTF-8, mengabaikan baris kosong, memecah kolom berdasarkan `\|`), `static tulis(Path, List<String>)` (membuat folder otomatis dan menulis UTF-8).
- **`repository.UserRepository`** (`public class`)
  - **Atribut**: `Path file`, `List<User> data`.
  - **Method**: Konstruktor (load dari `users.csv` atau seed 3 akun default), `simpan()`, `findAll()`, `findByUsername(String)`, `findById(String)`, `nextId()` (`U001`, ...), `tambah(User)`, `perbaruiMember(Pelanggan, Member)`, `sinkronDariFile()`.
- **`repository.LapanganRepository`** (`public class`)
  - **Atribut**: `Path file`, `List<Lapangan> data`.
  - **Method**: Konstruktor (load dari `lapangan.csv` atau seed 9 lapangan), `static buat(JenisLapangan, String, String)` (*Factory Method*), `findAll()`, `findByJenis(JenisLapangan)`, `findById(String)`.
- **`repository.BookingRepository`** (`public class`)
  - **Atribut**: `Path file`, `List<Booking> data`.
  - **Method**: Konstruktor (merekonstruksi relasi objek `Booking` terhadap `UserRepository` & `LapanganRepository`), `simpan()`, `findAll()`, `findById(String)`, `nextId()` (`BK0001`, ...), `tambah(Booking)`.
- **`repository.UpgradeMemberRepository`** (`public class`)
  - **Atribut**: `Path file`, `List<UpgradeMember> data`.
  - **Method**: Konstruktor (load dari `upgrade_member.csv` & relasi ke `UserRepository`), `simpan()`, `findAll()`, `findById(String)`, `nextId()` (`UP0001`, ...), `tambah(UpgradeMember)`.

### D. Package `service` (3 File)
- **`service.AuthService`** (`public class`)
  - **Atribut**: `UserRepository repo`.
  - **Method**: `login(username, password)` (`throws LoginGagalException`), `registrasi(username, password, nama)` (`throws LoginGagalException`).
- **`service.BookingService`** (`public class`)
  - **Konstanta**: `JAM_BUKA = 8`, `JAM_TUTUP = 22`, `MAKS_DURASI = 3`, `BATAS_BAYAR_MENIT = 30`, `MINIMAL_SEBELUM_MAIN_MENIT = 60`.
  - **Inner Class**: `public static class Rincian` (`sewa`, `diskon`, `total`, `namaDiskon`).
  - **Atribut**: `BookingRepository bookingRepo`, `LapanganRepository lapanganRepo`, `Path folderStruk`.
  - **Method**: Query (`getLapangan()`, `getLapangan(JenisLapangan)`, `getSemuaBooking()`, `getBookingPelanggan(Pelanggan)`, `cariById(String)`, `cariBookingAktif(...)`, `isSlotTersedia(...)`), biaya (`hitungRincian(...)`), alur transaksi (`buatBooking(...)`, `bayar(...)`, `konfirmasi(...)`, `batalkan(...)`, `perbaruiStatus(...)`), laporan (`pendapatanBersih(Booking)`, `totalPendapatan()`, `pendapatanPerJenis()`, `jumlahPerStatus()`), dan struk (`buatTeksStruk(Booking)`, `cetakStruk(Booking)`).
- **`service.UpgradeMemberService`** (`public class`)
  - **Konstanta**: `BIAYA_BIASA_KE_SILVER = 50_000`, `BIAYA_BIASA_KE_GOLD = 75_000`, `BIAYA_SILVER_KE_GOLD = 30_000`.
  - **Atribut**: `UpgradeMemberRepository upgradeRepo`, `UserRepository userRepo`.
  - **Method**: `hitungBiaya(Member, Member)`, `getTargetUpgradeTersedia(Member)`, `adaPengajuanMenunggu(Pelanggan)`, `segarkanPelanggan(Pelanggan)`, `getSemuaPengajuan()`, `getPengajuanPelanggan(Pelanggan)`, `cariById(String)`, `ajukanUpgrade(...)`, `konfirmasi(...)`, `batalkan(...)`, `validasiBatalkanDanDowngrade(UpgradeMember)`, `batalkanDanDowngrade(...)`, `totalPendapatan()`, `jumlahPerStatus()`.

### E. Package `exception` (4 File)
Seluruhnya merupakan *checked exception* (`extends Exception`) untuk menangani pelanggaran aturan bisnis secara eksplisit:
- **`exception.LoginGagalException`** — kesalahan autentikasi (username/password salah) atau validasi registrasi (panjang karakter, karakter `|`, username duplikat).
- **`exception.JadwalBentrokException`** — slot waktu dan lapangan yang dipilih bertabrakan dengan booking aktif lain.
- **`exception.BatasBayarLewatException`** — percobaan membayar booking yang telah melampaui batas bayar 30 menit dan otomatis dibatalkan.
- **`exception.PembatalanTidakValidException`** — pembatalan ditolak karena status tidak memenuhi syarat atau waktu bermain sudah dimulai.

### F. Package `util` (1 File)
- **`util.Fmt`** (`public final class`)
  - **Konstanta**: `TANGGAL` (`dd-MM-yyyy`), `JAM` (`HH:mm`), `LENGKAP` (`dd-MM-yyyy HH:mm`).
  - **Method**: `static rp(double)` (format Rupiah dengan pemisah ribuan titik, contoh `Rp120.000`), `static waktu(LocalDateTime)`.

### G. Package `view` (4 File)
- **`view.UiUtil`** (`public final class`) — fondasi tema soft light, inisialisasi Look & Feel (`initTemaTerang()`), manajemen jendela (`tampilkanMaksimal(JFrame)`), helper dialog modern (`info`, `error`, `konfirmasi`, `konfirmasiDanger`, `showFormDialog`, `showPreviewDialog`), helper tabel (`isiTabelBooking`, `isiTabelUpgrade`, `styleModernTable`), styling kontrol (`styleComboBox`, `styleDateSpinner`, `styleScrollPane`), serta seluruh komponen Swing/Graphics2D custom.
- **`view.LoginFrame`** (`public class extends JFrame`) — layar autentikasi kartu melayang responsif dengan `CardLayout` dua mode (`LOGIN` dan `REGISTER`), tanpa menampilkan daftar akun demo di UI.
- **`view.PelangganFrame`** (`public class extends JFrame`) — portal pelanggan ber-sidebar dengan 3 halaman (`Jadwal & Booking`, `Riwayat Pemesanan`, `Upgrade Member`), dialog booking/pembayaran/struk, dan `Timer` auto-refresh 30 detik.
- **`view.AdminFrame`** (`public class extends JFrame`) — panel administrasi ber-sidebar dengan 4 halaman (`Manajemen Booking`, `Upgrade Member`, `Daftar Lapangan`, `Laporan Pendapatan` berbasis KPI visual), serta `Timer` auto-refresh 30 detik.

---

### Penerapan Nyata Pilar PBO dalam Proyek
1. **Encapsulation (Enkapsulasi)**
   - Seluruh field entitas (`User`, `Lapangan`, `Booking`, `UpgradeMember`) dideklarasikan `private` (dan `final` untuk atribut identitas/immutable), hanya dapat diakses melalui getter atau dimutasi melalui setter/method terkontrol. Utilitas seperti `CsvFile`, `Fmt`, dan `UiUtil` memakai konstruktor `private` agar tidak dapat diinstansiasi.
2. **Inheritance (Pewarisan)**
   - Hierarki `User` -> `Admin` dan `Pelanggan`.
   - Hierarki `Lapangan` -> `LapanganFutsal`, `LapanganMinisoccer`, `LapanganBasket`, `LapanganBadminton`, `LapanganPadel`.
   - Hierarki UI Swing: `LoginFrame`, `PelangganFrame`, `AdminFrame` mewarisi `JFrame`; komponen custom di `UiUtil` mewarisi `JPanel`, `JButton`, `JTextField`, `JPasswordField`, `JTabbedPane`, `BasicComboBoxUI`, `BasicSpinnerUI`, `BasicScrollBarUI`, dan `DefaultTableCellRenderer`.
3. **Polymorphism (Polimorfisme)**
   - `Lapangan.hitungBiaya(...)` memanggil `getTarifDasar()` dan `getBiayaTambahan()` secara polimorfik sehingga satu formula berlaku untuk seluruh 5 jenis lapangan.
   - `BookingService.bayar(...)` dan `UpgradeMemberService.ajukanUpgrade(...)` menerima parameter bertipe `Pembayaran` dan memanggil `perluKonfirmasiAdmin()` tanpa `if-else` berdasarkan string nama metode.
   - `BookingService.hitungRincian(...)` memanggil `p.getDiskon().hitungDiskon(sewa)` secara polimorfik (`DiskonMember` vs `DiskonTanpa`).
   - `LoginFrame.login()` menerima `User` dari `AuthService.login(...)` dan menavigasikan `Admin` ke `AdminFrame` atau `Pelanggan` ke `PelangganFrame`.
4. **Abstraction & Interface**
   - Kelas abstrak `User` dan `Lapangan` memisahkan kerangka umum dari detail spesifik tiap peran/jenis lapangan.
   - Interface `Diskon` (*Strategy Pattern*), `Pembayaran` (*Strategy + Static Factory*), dan `Cancelable` (diimplementasikan oleh `Booking`) memisahkan kontrak perilaku dari implementasi konkret.
5. **Rich Enum (Enum Berperilaku)**
   - `Member` menyimpan besaran persentase diskon; `StatusBooking` dan `StatusUpgrade` mengenkapsulasi aturan transisi status (`bolehDibayar()`, `bolehDikonfirmasi()`, `bolehDibatalkan()`, `mengunciSlot()`, `bolehDiRevert()`) sehingga validasi tidak tersebar di lapisan GUI.
6. **Custom Exception**
   - 4 kelas *checked exception* di package `exception` (`LoginGagalException`, `JadwalBentrokException`, `BatasBayarLewatException`, `PembatalanTidakValidException`) membuat penanganan kesalahan domain menjadi terstruktur, deskriptif, dan mudah diuji di `LogicTest`.
7. **Composition & Architectural Layering**
   - `Booking` mengomposisikan objek `Pelanggan` dan `Lapangan`; `UpgradeMember` mengomposisikan `Pelanggan`.
   - Pemisahan tanggung jawab (*Separation of Concerns*) ketat antara `model`, `repository`, `service`, dan `view`.

---

## 3. Aturan Bisnis & Fitur Final yang Berjalan

1. **Autentikasi, Registrasi, & Hashing Password**
   - Password tidak pernah disimpan dalam bentuk plaintext, melainkan di-hash dengan **SHA-256** (`User.hash(String)`).
   - Validasi registrasi pelanggan baru (`AuthService.registrasi`): username minimal **3 karakter**, password minimal **4 karakter**, nama wajib diisi, karakter pemisah CSV `|` dilarang, username unik (case-insensitive). Pelanggan baru otomatis berstatus `Member.BIASA`.
   - Akun demo bawaan (terbentuk otomatis jika `users.csv` belum ada): `admin/admin123` (Admin), `budi/budi123` (Pelanggan GOLD), `siti/siti123` (Pelanggan BIASA).

2. **Jenis Lapangan, Daftar Bawaan, & Tarif Dasar**
   | Jenis | Tarif Dasar / Jam | Biaya Tambahan / Booking | Lapangan Bawaan (9 unit) |
   |---|---:|---:|---|
   | **Futsal** | Rp120.000 | Rp0 | `FUT1` (Futsal A), `FUT2` (Futsal B) |
   | **Minisoccer** | Rp350.000 | Rp25.000 (lampu & wasit) | `MIN1` (Minisoccer 1) |
   | **Basket** | Rp150.000 | Rp0 | `BAS1` (Basket Indoor) |
   | **Badminton** | Rp50.000 | Rp10.000 (shuttlecock) | `BAD1`, `BAD2`, `BAD3` |
   | **Padel** | Rp200.000 | Rp30.000 (sewa raket & bola) | `PAD1`, `PAD2` |

3. **Tarif Dinamis (Jam Sibuk & Akhir Pekan)**
   - Jam sibuk (**17.00 – 22.00**, yakni jam mulai slot 17, 18, 19, 20, 21): tarif per jam dikalikan **`1,25`**.
   - Akhir pekan (**Sabtu & Minggu**): tarif per jam dikalikan **`1,15`**.
   - Keduanya dapat terakumulasi (`tarifDasar * 1,25 * 1,15`).
   - Perhitungan dilakukan **per jam secara iteratif** (sehingga booking lintas jam normal ke jam sibuk, misal 16:00–18:00, menghitung jam 16 normal dan jam 17 dengan pengali `1,25`), lalu dijumlahkan dengan `getBiayaTambahan()` sekali per booking.

4. **Diskon Member**
   - `BIASA`: **0%** (`DiskonTanpa`)
   - `SILVER`: **5%** (`DiskonMember`)
   - `GOLD`: **10%** (`DiskonMember`)
   - Dihitung dari total biaya sewa (`subtotal = sewa`, `diskon = d.hitungDiskon(sewa)`, `total = sewa - diskon`).

5. **Alur Booking & Validasi Anti-Bentrok**
   - Jam operasional: **08:00 – 22:00** (hanya jam penuh, `menit == 0`, dan tidak boleh melewati pukul 22:00 atau berganti hari).
   - Durasi booking: **1 – 3 jam**.
   - Pemesanan minimal **60 menit** sebelum waktu mulai main.
   - Anti-bentrok (`Booking.bentrok`): memeriksa irisan rentang waktu (`mulai1 < selesai2 && mulai2 < selesai1`) pada lapangan yang sama terhadap seluruh booking berstatus pengunci slot (`MENUNGGU_BAYAR`, `MENUNGGU_KONFIRMASI`, `LUNAS`). Jika bentrok, melempar `JadwalBentrokException`.
   - Status awal booking adalah `MENUNGGU_BAYAR` dengan batas pembayaran **30 menit** sejak dibuat (dibatasi tidak melebihi waktu mulai main).

6. **Metode Pembayaran**
   - **E-Wallet**: tidak memerlukan konfirmasi admin (`perluKonfirmasiAdmin() == false`) -> status langsung **`LUNAS`**, `dibayar = total`.
   - **Transfer** & **Tunai**: memerlukan konfirmasi admin (`perluKonfirmasiAdmin() == true`) -> status menjadi **`MENUNGGU_KONFIRMASI`**, `dibayar = 0` hingga admin mengonfirmasi (barulah berubah `LUNAS` dan `dibayar = total`). Setelah masuk `MENUNGGU_KONFIRMASI`, batas 30 menit tidak lagi membatalkan booking; namun jika admin tidak mengonfirmasi hingga jam mulai main tiba, booking dibatalkan otomatis.

7. **Kebijakan Pembatalan & Refund**
   - Booking hanya dapat dibatalkan bila berstatus `MENUNGGU_BAYAR`, `MENUNGGU_KONFIRMASI`, atau `LUNAS` **dan** waktu sekarang masih sebelum jam mulai main (`sekarang.isBefore(mulai)`).
   - Refund hanya diberikan untuk booking berstatus **`LUNAS`** (berdasarkan selisih menit menuju waktu mulai main):
     - **`>= 24 jam`** (`>= 1440 menit`): refund **100%** dari nominal dibayar.
     - **`3 – 24 jam`** (`180 – 1439 menit`): refund **50%** dari nominal dibayar.
     - **`< 3 jam`** (`< 180 menit`): refund **0%**.
   - Booking `MENUNGGU_BAYAR` atau `MENUNGGU_KONFIRMASI` yang dibatalkan memiliki refund `Rp0` dan slot langsung dibebaskan kembali.

8. **Lazy Expiration & Auto-Refresh 30 Detik**
   - `BookingService.perbaruiStatus(LocalDateTime sekarang)` memperbarui 3 transisi otomatis tanpa memerlukan cron server terpisah:
     1. `MENUNGGU_BAYAR` melewati `batasBayar` -> `DIBATALKAN` (refund `0`, slot bebas).
     2. `MENUNGGU_KONFIRMASI` mencapai/melewati `mulai` -> `DIBATALKAN`.
     3. `LUNAS` mencapai/melewati `selesai` -> `SELESAI`.
   - Dipanggil saat startup (`Main`), saat aksi transaksi/cek jadwal, perpindahan menu, dan otomatis setiap **30 detik** via `javax.swing.Timer` di `PelangganFrame` dan `AdminFrame`.

9. **Cetak Struk**
   - Hanya tersedia untuk booking berstatus **`LUNAS`** atau **`SELESAI`** (`BookingService.cetakStruk`).
   - Menyimpan file teks berformat rapi ke `struk/STRUK-<ID>.txt` dan menampilkannya pada dialog pratinjau read-only di `PelangganFrame`.

10. **Upgrade Member Berbayar**
    - Hanya boleh naik ke tier lebih tinggi; downgrade atau tier sama ditolak (`IllegalArgumentException`).
    - Tarif upgrade final (`UpgradeMemberService`):
      - `BIASA -> SILVER`: **Rp50.000**
      - `BIASA -> GOLD`: **Rp75.000**
      - `SILVER -> GOLD`: **Rp30.000**
    - Tidak diperbolehkan mengajukan upgrade baru jika pelanggan masih memiliki pengajuan berstatus `MENUNGGU_KONFIRMASI`.
    - Pembayaran **E-Wallet** langsung `LUNAS`, tier langsung aktif & tersimpan ke `users.csv`, dan diskon baru langsung berlaku pada booking berikutnya.
    - Pembayaran **Transfer/Tunai** berstatus `MENUNGGU_KONFIRMASI`; tier baru aktif setelah admin mengonfirmasi. Jika ditolak/dibatalkan admin, pelanggan boleh mengajukan ulang.
    - Sinkronisasi `segarkanPelanggan(Pelanggan)` membaca ulang `users.csv` sehingga perubahan tier oleh admin langsung tercermin di sesi pelanggan (saat auto-refresh 30 detik maupun saat membuka dialog booking).

11. **Koreksi Admin: Batalkan & Downgrade**
    - Admin dapat membatalkan transaksi upgrade yang sudah **`LUNAS`** sekaligus mengembalikan tier pelanggan ke `dariTier` (`UpgradeMemberService.batalkanDanDowngrade`).
    - Validasi ketat (`validasiBatalkanDanDowngrade`) secara berurutan:
      1. Transaksi harus berstatus `LUNAS` (`bolehDiRevert()`).
      2. Tier member pelanggan saat ini (setelah sinkronisasi `users.csv`) harus sama dengan `keTier` transaksi.
      3. Harus merupakan transaksi `LUNAS` **terbaru** milik pelanggan (menerapkan urutan *LIFO*—contoh: jika pelanggan upgrade `BIASA -> SILVER` lalu `SILVER -> GOLD`, maka transaksi `SILVER -> GOLD` wajib di-revert lebih dulu sebelum `BIASA -> SILVER`).
      4. Pelanggan tidak sedang memiliki pengajuan berstatus `MENUNGGU_KONFIRMASI`.
    - Dampak: status transaksi berubah menjadi `DIBATALKAN`, `waktuSelesai` diperbarui, tier member di `users.csv` diturunkan ke `dariTier`, dan nominalnya otomatis keluar dari laporan pendapatan.

12. **Laporan Pendapatan Gabungan**
    - **Pendapatan Bersih Booking**: `sum(booking.dibayar - booking.refund)` (termasuk sisa dana yang tidak di-refund dari pembatalan booking lunas).
    - **Pendapatan Upgrade Member**: `sum(upgrade.biaya)` khusus transaksi berstatus **`LUNAS`**.
    - **Total Pendapatan Gabungan**: `BookingService.totalPendapatan() + UpgradeMemberService.totalPendapatan()`.
    - Ditampilkan bersama breakdown pendapatan per `JenisLapangan` (menggunakan `EnumMap`) dan distribusi jumlah transaksi per `StatusBooking` serta `StatusUpgrade`.

---

## 4. Ringkasan Arsitektur UI/UX Final

Seluruh antarmuka dibangun menggunakan **Java Swing murni & `Graphics2D`** (dengan `KEY_ANTIALIASING` dan `KEY_TEXT_ANTIALIASING` aktif) bergaya **Soft Light Modern + Gradasi Teal** (`#F8FAFC -> #EFF8F7`, aksen `#14B8A6 -> #0D9488`, teks `#0F172A`/`#334155`/`#64748B`).

### A. Komponen Custom Utama di `src/view/UiUtil.java`
| Komponen / Helper | Fungsi Utama |
|---|---|
| `GradientCanvasPanel` | Latar kanvas gradasi lembut dengan aksen lingkaran & gelombang transparan proporsional. |
| `ShadowCardPanel` | Kartu putih (`#FFFFFF`) bersudut membulat (`arc = 14–22`) dengan *soft drop shadow* bertingkat & border tipis `#E2E8F0`. |
| `ModernButton` | Tombol membulat dengan 5 varian (`PRIMARY`, `SECONDARY`, `DANGER`, `DANGER_SOFT`, `GHOST`), efek hover/pressed, dan `HAND_CURSOR`. |
| `ModernTextField` & `ModernPasswordField` | Input membulat dengan *placeholder*, ikon vektor kiri (`USER`, `LOCK`, `BADGE`, `SEARCH`), focus ring teal, serta tombol ikon mata toggle lihat/sembunyikan password. |
| `AppSidebar` & `SidebarNavButton` | Sidebar navigasi kiri terang (`246px`) berisi branding `CourtEmblem` + ArenaBook, daftar menu berikon vektor dengan state aktif pastel teal bergaris aksen kiri, kartu profil + badge tier/peran, dan tombol Logout. |
| `TablessCardPane` | Subclass `JTabbedPane` tanpa bilah tab visual (dikendalikan oleh `SidebarNavButton`), sehingga tampilan bersih seperti `CardLayout` sekaligus tetap 100% kompatibel dengan `test/GuiSmoke.java`. |
| `KpiCard` | Kartu statistik laporan admin (judul, nilai besar tebal, subjudul, dan `PillLabel` aksen). |
| `PillLabel` & `PillBadgeRenderer` | Lencana kapsul pastel bertitik aksen untuk status booking, status upgrade, tier member, jenis lapangan, dan indikator auto-refresh. |
| `PastelSlotRenderer` | Renderer sel matriks jadwal (08:00–22:00) berbentuk blok pastel bergaris aksen kiri 3px (hijau Kosong, merah Terisi, biru Booking Anda, abu Tidak Tersedia) lengkap dengan efek hover sel. |
| `ModernHeaderRenderer` & `ModernCellRenderer` | Header & sel `JTable` berpadding lega, tinggi baris `38px`, dan efek hover baris halus. |
| `ModernComboBoxUI` & `ModernComboRenderer` | Dropdown `JComboBox` terang membulat dengan ikon chevron halus, focus ring teal, dan popup list ber-padding lega dengan highlight hover/selected pastel teal (`#E6FFFA`, teks `#0F766E`). |
| `ModernSpinnerUI` | Input tanggal `JSpinner` terang membulat dengan teks tegas `#0F172A`, border teal saat fokus, dan tombol panah atas/bawah terang berikon chevron anti-aliased. |
| `ModernScrollBarUI` (+ `styleScrollPane`) | Scrollbar ramping membulat tanpa tombol panah klasik (track terang/transparan, thumb `#CBD5E1`, hover `#94A3B8`, null-safe untuk horizontal/vertical bar). |
| Dialog Custom (`info`, `error`, `konfirmasi`, `konfirmasiDanger`, `showFormDialog`, `showPreviewDialog`) | Dialog modal seragam dengan ikon bulat `44x44` berpadding aman anti-clipping, `createWrappedMessageArea` (`JTextArea` word-wrap lebar tetap `370px` dengan kalkulasi tinggi otomatis akurat), tombol `Escape` untuk tutup, dan sizing berbasis `pack()`. |

### B. Navigasi & Struktur Tiap Layar Utama
- **`LoginFrame`**: Kartu melayang responsif di atas `GradientCanvasPanel` (lebar adaptif 860–1120px, otomatis menyembunyikan panel branding kiri bila lebar jendela `< 820px`). Panel kanan menggunakan `CardLayout` untuk berpindah mulus antara mode **Masuk** dan **Daftar Pelanggan Baru** dalam satu kartu. Bagian *"Lihat Akun Demo"* telah dihapus dari UI agar tampilan bersih dan profesional, sementara akun demo bawaan tetap tersedia di `UserRepository`/`AuthService`.
- **`PelangganFrame`**: `AppSidebar` kiri + `TablessCardPane` kanan untuk 3 menu (**Jadwal & Booking**, **Riwayat Pemesanan**, **Upgrade Member**). Terhubung ke `Timer` 30 detik untuk menyegarkan status booking, slot jadwal, dan tier member.
- **`AdminFrame`**: `AppSidebar` kiri + `CardLayout` kanan untuk 4 menu (**Manajemen Booking**, **Upgrade Member**, **Daftar Lapangan**, **Laporan Pendapatan** dengan 4 `KpiCard`, progress bar gradasi pendapatan per jenis lapangan, serta ringkasan status). Terhubung ke `Timer` 30 detik.

### C. Konsistensi Look & Feel Lintas OS (Anti-Bug Tema Gelap GTK Ubuntu)
- `UiUtil.initTemaTerang()` (dipanggil di `Main.main` dan terjamin lewat blok `static` di `UiUtil`) menggunakan `UIManager.getCrossPlatformLookAndFeelClassName()` (alih-alih `SystemLookAndFeel` / `GTKLookAndFeel`) serta menyetel ulang seluruh kunci `UIManager` (teks, input, combo box, spinner, list, tabel, scrollbar, popup, tooltip) ke palet soft terang `#FFFFFF`/`#0F172A`/`#E6FFFA`, sehingga komponen bawaan tidak pernah berubah menjadi gelap di Linux Ubuntu bertema gelap maupun berbeda drastis di Windows.

### D. Mekanisme Layar Penuh (Maximized)
- Helper terpusat `UiUtil.tampilkanMaksimal(JFrame frame)` menyetel `frame.setExtendedState(frame.getExtendedState() | JFrame.MAXIMIZED_BOTH)` sebelum `frame.setVisible(true)`, lalu memanggilnya kembali di dalam `SwingUtilities.invokeLater(...)` (dengan pengecekan `frame.isDisplayable()`) agar konsisten di GNOME/Ubuntu maupun Windows.
- Digunakan pada seluruh titik pembukaan jendela utama: `Main.java` (startup), `LoginFrame.login()` (pindah ke `AdminFrame`/`PelangganFrame`), serta `AdminFrame.logout()` dan `PelangganFrame.logout()` (kembali ke `LoginFrame`).
- Tiap frame tetap mempertahankan `setSize(...)` dan `setLocationRelativeTo(null)` sebagai ukuran cadangan saat pengguna menekan tombol *restore/unmaximize*, dan seluruh `JDialog` tidak di-maximize agar tetap proporsional di tengah layar.

---

## 5. Ringkasan Pengujian Otomatis

### A. `test/LogicTest.java` — 91 Pengujian Logika Bisnis (Tanpa GUI)
Menggunakan direktori sementara (`Files.createTempDirectory("bookingtest")`) yang dibersihkan otomatis di akhir pengujian, mencakup **8 kelompok uji** dengan total **91 assertion (`[OK]`)**:

| Kelompok Uji | Jumlah Cek | Cakupan Skenario |
|---|---:|---|
| 1. Auth | 4 | Login admin valid, tolak password salah (`LoginGagalException`), registrasi pelanggan baru (`Member.BIASA`), tolak username ganda. |
| 2. Biaya | 8 | Tarif futsal siang weekday, jam sibuk (`x1,25`), akhir pekan (`x1,15`), kombinasi sibuk + weekend, durasi lintas jam sibuk, biaya tambahan padel (+Rp30.000), diskon GOLD 10%, dan pelanggan tanpa diskon. |
| 3. Booking, Bentrok, & Kedaluwarsa | 10 | Status awal `MENUNGGU_BAYAR`, batas bayar 30 menit, tolak bentrok (`JadwalBentrokException`), izinkan lapangan lain di jam sama, tolak jam tidak penuh, tolak `< 60 menit` sebelum main, tolak melewati jam tutup, tolak pembayaran lewat batas (`BatasBayarLewatException`), pembatalan otomatis tanpa refund, dan pembebasan kembali slot. |
| 4. Pembayaran & Konfirmasi Admin | 5 | E-Wallet langsung `LUNAS`, Transfer menjadi `MENUNGGU_KONFIRMASI`, `dibayar == 0` sebelum konfirmasi, batas 30 menit tidak membatalkan transfer, dan konfirmasi admin mengubah ke `LUNAS` + `dibayar == total`. |
| 5. Refund | 9 | Perhitungan refund H-2 (100%), tepat 24 jam (100%), 22 jam (50%), tepat 3 jam (50%), 2 jam (0%), penyimpanan refund saat batalkan `LUNAS`, status `DIBATALKAN`, tolak pembatalan ulang (`PembatalanTidakValidException`), dan batal sebelum bayar tanpa refund. |
| 6. Selesai, Laporan, & Struk | 4 | Transisi otomatis `LUNAS -> SELESAI` setelah jam selesai, akurasi `totalPendapatan()` bersih (lunas + sisa refund), pembuatan file struk berisi `"TOTAL"`, dan penolakan cetak struk untuk booking belum lunas. |
| 7. Persistensi CSV (Booking) | 2 | Muat ulang `BookingRepository` menghasilkan jumlah booking sama serta status dan nilai refund konsisten dari `booking.csv`. |
| 8. Upgrade Member Berbayar, Revert/Downgrade, & Persistensi | 49 | Validasi tarif (`50rb`/`75rb`/`30rb`), tolak tier sama/downgrade/GOLD upgrade, E-Wallet langsung aktif & diskon 5% berlaku, Transfer menunggu konfirmasi + tolak pengajuan ganda + konfirmasi admin & diskon 10% berlaku + tolak konfirmasi ulang, Tunai ditolak admin + tolak batal ulang + pengajuan ulang berhasil, laporan pendapatan upgrade & gabungan, validasi penolakan revert transaksi lama & `DIBATALKAN`, revert berurutan (`GOLD -> SILVER -> BIASA`) beserta koreksi diskon & laporan pendapatan, persistensi `users.csv` & `upgrade_member.csv`, serta sinkronisasi `segarkanPelanggan` antar-instance repository. |
| **Total** | **91** | **Seluruh 91 pengujian lulus (`SEMUA 91 PENGUJIAN LULUS`).** |

### B. `test/GuiSmoke.java` — Pengujian Smoke Antarmuka Swing
- Menyiapkan lingkungan data sementara berisi booking `LUNAS` (E-Wallet), `MENUNGGU_KONFIRMASI` (Transfer), `MENUNGGU_BAYAR`, dan pengajuan upgrade member.
- Merender dan mengekspor 4 tangkapan layar PNG di `/tmp/` pada EDT (`SwingUtilities.invokeAndWait`) tanpa exception:
  1. `1_login.png` — `LoginFrame`.
  2. `2_jadwal.png` — `PelangganFrame` tab Jadwal & Booking (termasuk simulasi klik tombol `>` dua kali untuk berpindah tanggal).
  3. `3_riwayat.png` — `PelangganFrame` tab Riwayat Pemesanan.
  4. `4_admin.png` — `AdminFrame` Manajemen Booking.
- Output verifikasi: **`GUI SMOKE OK`**.

---

## 6. Cuplikan Kode Kunci (Code Snippets)

### a. Inheritance & Polymorphism (`src/model/Lapangan.java` & `src/model/LapanganPadel.java`)
```java
// src/model/Lapangan.java
public abstract class Lapangan {
    public static final double PENGALI_JAM_SIBUK = 1.25;   // 17.00 - 22.00
    public static final double PENGALI_AKHIR_PEKAN = 1.15; // Sabtu & Minggu

    public abstract JenisLapangan getJenis();
    public abstract double getTarifDasar();             // per jam
    public double getBiayaTambahan() { return 0; }      // per booking

    public double hitungBiaya(LocalDateTime mulai, int durasiJam) {
        double total = 0;
        for (int i = 0; i < durasiJam; i++) {
            double tarif = getTarifDasar();
            if (isJamSibuk(mulai.plusHours(i).getHour())) tarif *= PENGALI_JAM_SIBUK;
            if (isAkhirPekan(mulai.toLocalDate())) tarif *= PENGALI_AKHIR_PEKAN;
            total += tarif;
        }
        return total + getBiayaTambahan();
    }
}

// src/model/LapanganPadel.java
public class LapanganPadel extends Lapangan {
    public LapanganPadel(String id, String nama) { super(id, nama); }
    @Override public JenisLapangan getJenis() { return JenisLapangan.PADEL; }
    @Override public double getTarifDasar() { return 200000; }
    @Override public double getBiayaTambahan() { return 30000; }
    @Override public String getKeterangan() { return "Biaya tambahan: sewa raket dan bola"; }
}
```

### b. Abstraction / Interface & Strategy (`src/model/Diskon.java`, `src/model/DiskonMember.java`, `src/model/Cancelable.java`)
```java
// src/model/Diskon.java
public interface Diskon {
    double hitungDiskon(double subtotal);
    String getNama();
}

// src/model/DiskonMember.java
public class DiskonMember implements Diskon {
    private final Member member;
    public DiskonMember(Member member) { this.member = member; }

    @Override public double hitungDiskon(double subtotal) { return subtotal * member.getPersen() / 100.0; }
    @Override public String getNama() { return "Member " + member + " " + member.getPersen() + "%"; }
}

// src/model/Cancelable.java
public interface Cancelable {
    boolean bolehDibatalkan(LocalDateTime sekarang);
    double hitungRefund(LocalDateTime sekarang);
}
```

### c. Custom Exception & Validasi Booking (`src/service/BookingService.java`)
```java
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
```

### d. Validasi & Logika Batalkan & Downgrade (`src/service/UpgradeMemberService.java`)
```java
public void validasiBatalkanDanDowngrade(UpgradeMember u) {
    if (u == null) throw new IllegalArgumentException("Transaksi upgrade tidak ditemukan.");
    if (!u.getStatus().bolehDiRevert())
        throw new IllegalStateException("Hanya transaksi berstatus 'Lunas' yang dapat dibatalkan dan di-downgrade.");
    Pelanggan p = u.getPelanggan();
    segarkanPelanggan(p);
    if (p.getMember() != u.getKeTier())
        throw new IllegalStateException("Tidak dapat membatalkan transaksi ini karena tier member pelanggan saat ini ("
                + p.getMember() + ") tidak sama dengan tier tujuan transaksi (" + u.getKeTier() + ").");
    UpgradeMember lunasTerbaru = null;
    for (UpgradeMember item : upgradeRepo.findAll()) {
        if (item.getPelanggan().getId().equals(p.getId()) && item.getStatus() == StatusUpgrade.LUNAS) {
            lunasTerbaru = item;
        }
    }
    if (lunasTerbaru == null || !lunasTerbaru.getId().equals(u.getId()))
        throw new IllegalStateException("Hanya transaksi LUNAS terbaru milik pelanggan yang dapat dibatalkan dan di-downgrade.");
    if (adaPengajuanMenunggu(p))
        throw new IllegalStateException("Pelanggan masih memiliki pengajuan upgrade yang menunggu konfirmasi. Batalkan pengajuan tersebut terlebih dahulu.");
}

public void batalkanDanDowngrade(UpgradeMember u, LocalDateTime sekarang) {
    validasiBatalkanDanDowngrade(u);
    u.setStatus(StatusUpgrade.DIBATALKAN);
    u.setWaktuSelesai(sekarang);
    upgradeRepo.simpan();
    userRepo.perbaruiMember(u.getPelanggan(), u.getDariTier());
}
```

### e. Persistensi CSV Terpusat (`src/repository/CsvFile.java`)
```java
final class CsvFile {
    private CsvFile() {}

    static List<String[]> baca(Path file) {
        List<String[]> hasil = new ArrayList<>();
        try {
            for (String baris : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (!baris.isBlank()) hasil.add(baris.split("\\|", -1));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Gagal membaca " + file, e);
        }
        return hasil;
    }

    static void tulis(Path file, List<String> baris) {
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, baris, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Gagal menulis " + file, e);
        }
    }
}
```

### f. Komponen Custom `Graphics2D` (`PastelSlotRenderer` di `src/view/UiUtil.java`)
```java
@Override
protected void paintComponent(Graphics g) {
    super.paintComponent(g);
    Graphics2D g2 = (Graphics2D) g.create();
    enableAntiAliasing(g2);
    // ... (render kolom jam bila isTimeCol == true)
    int mx = 5, my = 4;
    int w = getWidth() - mx * 2, h = getHeight() - my * 2;
    if (w > 6 && h > 6) {
        Color fill = highlighted && "Kosong".equals(labelText)
                ? new Color(0xBB, 0xF7, 0xD0)
                : (highlighted ? slotBg.darker() : slotBg);
        g2.setColor(fill);
        g2.fill(new RoundRectangle2D.Double(mx, my, w, h, 8, 8));

        // Garis aksen vertikal 3px di sisi kiri
        g2.setColor(slotAccent);
        g2.fill(new RoundRectangle2D.Double(mx, my, 3.5, h, 3, 3));

        g2.setFont(fontLabel(12f));
        g2.setColor(slotText);
        FontMetrics fm = g2.getFontMetrics();
        String display = "-".equals(labelText) ? "Tidak Tersedia" : labelText;
        g2.drawString(display, mx + (w - fm.stringWidth(display)) / 2 + 1,
                my + (h - fm.getHeight()) / 2 + fm.getAscent());
    }
    g2.dispose();
}
```
