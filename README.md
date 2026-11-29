# ArenaBook — Sistem Booking Lapangan Olahraga

**ArenaBook** adalah aplikasi desktop manajemen dan reservasi lapangan olahraga berbasis **Java Swing murni** (JDK 17+, tanpa library eksternal). Aplikasi ini dirancang dengan arsitektur berlapis (*layered architecture*: `model`, `repository`, `service`, `view`, `exception`, `util`), penyimpanan persisten lokal berbasis CSV, serta antarmuka **Soft-Light Modern** beraksen teal yang konsisten di Linux maupun Windows.

---

## Informasi Proyek & Tim Pengembang

- **Mata Kuliah**: Pemrograman Berorientasi Objek *(Final Project)*
- **Dosen Pengampu**: Arif Rohmadi, S.Kom., M.Cs.

| No | Nama Lengkap | NIM |
| :-: | :--- | :--- |
| 1 | Imam Alfandiyansa | `L0125047` |
| 2 | Septian Bagas Trihadiansyah | `L0125067` |
| 3 | Tangguh Reksa Hfiy | `L0125132` |

---

## Fitur Utama

### Autentikasi & Keamanan
- Login multi-role (Admin & Pelanggan) dan registrasi akun pelanggan baru (tier awal `BIASA`).
- Hashing password **Salted SHA-256** (salt acak 16-byte Base64 per akun menggunakan `SecureRandom`) dengan kompatibilitas mundur terhadap format lama tanpa salt.
- Halaman **Profil & Keamanan** bagi pelanggan untuk memperbarui nama tampilan dan mengganti password secara aman (memverifikasi password lama serta menyegarkan sidebar dan judul jendela secara langsung).

### Portal Pelanggan
- **Jadwal & Booking Harian**: Grid ketersediaan real-time per jenis olahraga pada jam operasional `08:00–22:00` (durasi `1–3` jam, pemesanan minimal `60 menit` sebelum main), deteksi anti-bentrok otomatis, batas pembayaran `30 menit`, dan pemilih tanggal kalender pop-up interaktif (`ModernDatePicker`).
- **Cari Slot Lintas Lapangan**: Pencarian cepat untuk melihat seluruh lapangan yang kosong pada tanggal, jam, dan durasi tertentu dari semua cabang olahraga sekaligus.
- **Booking Berulang**: Pemesanan otomatis `2–4` periode secara **Harian** (interval 1 hari) atau **Mingguan** (interval 7 hari) dengan validasi atomik (*all-or-nothing*), estimasi biaya real-time seluruh periode, dan pengelompokan melalui `grupId` (`GRP-<UUID>`).
- **Pembayaran Fleksibel**: `E-Wallet` langsung berstatus `LUNAS`; `Transfer` dan `Tunai` berstatus `MENUNGGU_KONFIRMASI` hingga diverifikasi Admin.
- **Ubah Jadwal (Reschedule)**: Mengubah tanggal dan jam mulai untuk booking berstatus `LUNAS` minimal `3 jam` sebelum jadwal lama dan jadwal baru minimal `60 menit` dari waktu sekarang (mendukung pergeseran yang sebagian tumpang tindih dengan slot lama sendiri; durasi dikunci tetap agar nominal pembayaran tetap akurat).
- **Pembatalan & Refund Bertingkat**: Perhitungan refund otomatis khusus booking `LUNAS` sebelum waktu main (`>= 24 jam`: **100%**, `3–24 jam`: **50%**, `< 3 jam`: **0%**).
- **Cetak Struk Resmi**: Pratinjau dan penyimpanan struk pembayaran untuk booking `LUNAS` / `SELESAI` ke file teks `struk/STRUK-<ID>.txt`.
- **Upgrade Member Berbayar**: Pengajuan kenaikan tier ke tingkat lebih tinggi (`BIASA → SILVER` **Rp50.000**, `BIASA → GOLD` **Rp75.000**, `SILVER → GOLD` **Rp30.000**) untuk menikmati diskon otomatis (`BIASA` 0%, `SILVER` 5%, `GOLD` 10%).

### Panel Admin
- **Manajemen Booking**: Filter berdasarkan status, konfirmasi pembayaran `Transfer`/`Tunai`, pembatalan booking dengan kalkulasi refund otomatis, serta **Booking Walk-in** untuk tamu tanpa akun (langsung `LUNAS` dengan metode `Tunai (Walk-in)`).
- **Manajemen Upgrade Member**: Konfirmasi pengajuan menunggu, batalkan pengajuan menunggu, serta fitur **Batalkan & Downgrade** untuk mengoreksi transaksi upgrade `LUNAS` terbaru milik pelanggan secara LIFO (mengembalikan tier asal dan menghapus nominal dari laporan pendapatan).
- **Daftar Lapangan & Papan Jadwal Hari Ini**: Daftar lengkap 9 lapangan bawaan dari 5 cabang olahraga beserta tarifnya, serta halaman **Papan Jadwal Hari Ini** berbentuk matriks seluruh lapangan vs jam operasional dengan indikator warna pastel (`Kosong`, `Terisi (Pelanggan)`, `Terisi (Walk-in)`) dan tooltip detail booking saat hover.
- **Laporan Pendapatan, Analitik & Export CSV**: Ringkasan KPI pendapatan bersih gabungan (*Booking Bersih setelah refund + Upgrade Member LUNAS*), rincian per jenis lapangan dan status transaksi, dialog **Analitik Admin** bertab (*Okupansi per Jam*, *Tren Harian*, *Top Pelanggan*), serta ekspor laporan analitik ke file `.csv`.

### Otomatisasi & UI/UX
- **Lazy Expiration & Auto-Refresh 30 Detik**: Pembaruan status otomatis saat aplikasi dibuka, pindah halaman, maupun melalui `javax.swing.Timer` setiap 30 detik (`MENUNGGU_BAYAR` melewati batas 30 menit → `DIBATALKAN`, `MENUNGGU_KONFIRMASI` melewati waktu mulai → `DIBATALKAN`, `LUNAS` melewati waktu selesai → `SELESAI`).
- **Tampilan Soft-Light Modern Konsisten**: Jendela utama otomatis *maximized*, komponen custom Swing anti-aliased (`ShadowCardPanel`, `ModernButton`, `ModernTextField`, `ModernPasswordField`, `ModernDatePicker`, `PastelSlotRenderer`, `PapanSlotRenderer`, `KpiCard`), dan tema terang lintas OS (`CrossPlatformLookAndFeel`).

---

## Tabel Tarif Lapangan & Aturan Harga Dinamis

### Tarif Dasar & Biaya Tambahan (9 Lapangan Bawaan)

| Jenis Lapangan | Unit Bawaan | Tarif Dasar / Jam | Biaya Tambahan / Booking | Keterangan |
| :--- | :--- | ---: | ---: | :--- |
| **Futsal** | Futsal A (`FUT1`), Futsal B (`FUT2`) | Rp120.000 | Rp0 | Rumput sintetis |
| **Minisoccer** | Minisoccer 1 (`MIN1`) | Rp350.000 | Rp25.000 | Lampu dan wasit |
| **Basket** | Basket Indoor (`BAS1`) | Rp150.000 | Rp0 | Lantai indoor |
| **Badminton** | Badminton 1–3 (`BAD1`–`BAD3`) | Rp50.000 | Rp10.000 | Shuttlecock |
| **Padel** | Padel 1–2 (`PAD1`–`PAD2`) | Rp200.000 | Rp30.000 | Sewa raket dan bola |

### Aturan Pengali Harga & Diskon
- **Jam Sibuk (`17:00–22:00`)**: tarif per jam dikali **`1,25x`** (dihitung per jam pada rentang durasi).
- **Akhir Pekan (`Sabtu–Minggu`)**: tarif per jam dikali **`1,15x`** (bersifat kumulatif dengan jam sibuk menjadi **`1,4375x`**).
- **Diskon Member**: potongan otomatis dari biaya sewa (subtotal) — `BIASA` **0%**, `SILVER` **5%**, `GOLD` **10%**.
- **Refund Pembatalan** *(khusus status `LUNAS` sebelum jam main)*: `>= 24 jam` **100%**, `3–24 jam` **50%**, `< 3 jam` **0%**.

---

## Akun Demo Bawaan

> **Catatan**: Daftar akun demo sengaja tidak ditampilkan di layar login agar antarmuka tetap bersih dan menyerupai aplikasi produksi. Gunakan kredensial berikut untuk keperluan pengujian maupun penilaian.

| Role | Username | Password | Tier Member / Diskon |
| :--- | :--- | :--- | :--- |
| **Admin** | `admin` | `admin123` | Administrator |
| **Pelanggan** | `budi` | `budi123` | `GOLD` (Diskon 10%) |
| **Pelanggan** | `siti` | `siti123` | `BIASA` (Diskon 0%) |

---

## Struktur Direktori & Penerapan Konsep PBO

### Struktur Direktori

```text
App-Booking-Lapangan/
├── data/                 # Persistensi CSV lokal (dibuat otomatis jika belum ada)
│   ├── users.csv
│   ├── lapangan.csv
│   ├── booking.csv
│   └── upgrade_member.csv
├── src/
│   ├── Main.java         # Entry point aplikasi
│   ├── exception/        # 4 custom checked exception domain bisnis
│   ├── model/            # Entitas, kelas abstrak, interface, enum, strategi
│   ├── repository/       # Layer akses & serialisasi file CSV
│   ├── service/          # Seluruh logika bisnis (Auth, Booking, UpgradeMember)
│   ├── util/             # Formatter rupiah, tanggal, dan jam (Fmt)
│   └── view/             # Antarmuka Java Swing (Login, Pelanggan, Admin, UiUtil)
├── test/
│   ├── LogicTest.java    # Pengujian otomatis logika bisnis & persistensi
│   └── GuiSmoke.java     # Uji smoke rendering frame Swing
├── run.sh                # Skrip kompilasi & jalankan (Linux/macOS)
├── run.bat               # Skrip kompilasi & jalankan (Windows)
└── README.md
```

### Pemetaan Konsep PBO pada Kode Sumber

| Konsep PBO | Implementasi Nyata di Proyek |
| :--- | :--- |
| **Encapsulation** | Seluruh atribut entitas (`User`, `Lapangan`, `Booking`, `UpgradeMember`) bersifat `private` dengan akses getter/setter terkontrol dan validasi di layer `service` & `enum`. |
| **Inheritance** | `Admin` & `Pelanggan` mewarisi `User`; `LapanganFutsal`, `LapanganMinisoccer`, `LapanganBasket`, `LapanganBadminton`, `LapanganPadel` mewarisi `Lapangan`; frame mewarisi `JFrame`. |
| **Polymorphism & Strategy** | Method overriding `hitungBiaya()`/`getTarifDasar()`/`getBiayaTambahan()` pada `Lapangan`; Strategy Pattern pada `Diskon` (`DiskonTanpa`, `DiskonMember`) dan `Pembayaran` (`PembayaranEWallet`, `PembayaranTransfer`, `PembayaranTunai`); overloading `buatBookingBerulang()` & `isSlotTersedia()`. |
| **Abstraction & Interface** | Kelas abstrak `User` dan `Lapangan`; interface `Pembayaran`, `Diskon`, dan `Cancelable` (diimplementasikan oleh `Booking`). |
| **Rich Enum** | `Member` menyimpan persentase diskon; `StatusBooking` dan `StatusUpgrade` menyimpan aturan transisi status (`bolehDibayar()`, `bolehDikonfirmasi()`, `bolehDibatalkan()`, `mengunciSlot()`, `bolehDiRevert()`); `JenisLapangan` menyimpan label tampilan. |
| **Custom Exception** | `LoginGagalException`, `JadwalBentrokException`, `BatasBayarLewatException`, dan `PembatalanTidakValidException` untuk penanganan kesalahan bisnis eksplisit. |
| **Composition** | `Booking` menyusun referensi ke `Pelanggan` dan `Lapangan`; `UpgradeMember` menyusun `Pelanggan`; layer `service` menyusun `repository` melalui *constructor injection*. |

### Persistensi Data CSV (`data/`, Delimiter `|`, UTF-8)
- **`data/users.csv`** — Data akun pengguna (`id|role|username|salt|passwordHash|nama|member`; kompatibel baca format lama 6 kolom tanpa salt).
- **`data/lapangan.csv`** — Daftar 9 fasilitas lapangan (`id|jenis|nama`).
- **`data/booking.csv`** — Data reservasi lengkap termasuk tamu walk-in & grup booking berulang (`id|pelangganId|lapanganId|mulai|durasi|waktuDibuat|batasBayar|status|metode|subtotal|diskon|total|dibayar|refund|namaTamu|grupId`).
- **`data/upgrade_member.csv`** — Riwayat pengajuan dan transaksi upgrade member (`id|pelangganId|dariTier|keTier|biaya|metode|status|waktuPengajuan|waktuSelesai`).

> Menghapus folder `data/` akan mereset seluruh data ke kondisi awal secara otomatis saat aplikasi dijalankan kembali. Struk pembayaran yang dicetak tersimpan di folder `struk/`.

---

## Prasyarat & Cara Menjalankan

### Prasyarat
- **JDK 17 atau lebih baru** (disarankan full JDK dengan dukungan AWT/Swing non-headless).

### Opsi 1 — Melalui File Aplikasi (GitHub Releases)
1. Buka halaman **Releases** pada repositori GitHub ini dan unduh berkas `ArenaBook.jar`.
2. Jalankan melalui terminal/Command Prompt:
   ```bash
   java -jar ArenaBook.jar
   ```
   *(Atau klik ganda langsung pada file `ArenaBook.jar` jika asosiasi Java Runtime sudah terpasang di sistem Anda.)*

### Opsi 2 — Melalui Skrip Bawaan
- **Linux / macOS**:
  ```bash
  chmod +x run.sh
  ./run.sh
  ```
- **Windows**:
  Jalankan klik ganda pada `run.bat` atau melalui Command Prompt:
  ```bat
  run.bat
  ```

### Opsi 3 — Melalui IntelliJ IDEA
1. Buka folder root proyek `App-Booking-Lapangan` di IntelliJ IDEA.
2. Pastikan Project SDK diatur ke **JDK 17+**.
3. Buka [src/Main.java](src/Main.java) lalu klik tombol **Run** (`Main.main()`).

> **Catatan Linux Wayland (Fractional Scaling)**: Jika tampilan antarmuka Swing terasa terlalu kecil pada layar HiDPI/Wayland, jalankan dengan opsi VM tambahan:
> ```bash
> java -Dsun.java2d.uiScale=2 -cp out Main
> ```

---

## Pengujian Otomatis

Proyek dilengkapi dua kelas pengujian di folder `test/`:
1. **`LogicTest`** (`test/LogicTest.java`) — **130 test case otomatis** tanpa GUI yang memverifikasi seluruh logika bisnis dan persistensi CSV (Auth, Biaya & Pengali, Booking/Bentrok/Kedaluwarsa, Pembayaran & Konfirmasi Admin, Refund, Selesai/Laporan/Struk, Persistensi CSV, Upgrade Member & Batalkan-Downgrade, Salted SHA-256 & Ubah Profil, Cari Lapangan Kosong, Booking Berulang Atomik, Booking Walk-in, Reschedule, serta Analitik & Export CSV).
2. **`GuiSmoke`** (`test/GuiSmoke.java`) — Uji *smoke test* rendering seluruh layar utama (`LoginFrame`, `PelangganFrame` tab Jadwal & Riwayat, serta `AdminFrame`) tanpa exception.

### Perintah Menjalankan Pengujian

**Linux / macOS:**
```bash
mkdir -p out
javac -encoding UTF-8 -d out $(find src test -name '*.java')
java -ea -cp out LogicTest
java -cp out GuiSmoke
```

**Windows (Command Prompt):**
```bat
if not exist out mkdir out
dir /s /b src\*.java test\*.java > sources.txt
javac -encoding UTF-8 -d out @sources.txt
java -ea -cp out LogicTest
java -cp out GuiSmoke
```

> **Catatan**: `GuiSmoke` memerlukan lingkungan grafis (X11/Wayland/Windows Desktop) serta JDK non-headless. Output keberhasilan yang diharapkan adalah `SEMUA 130 PENGUJIAN LULUS` untuk `LogicTest` dan `GUI SMOKE OK` untuk `GuiSmoke`.
