---
name: swing-soft-modern-ui
description: Gunakan skill ini setiap kali mendesain ulang atau memoles tampilan UI/UX Java Swing pada proyek App-Booking-Lapangan dengan gaya soft light, gradasi halus, dan komponen interaktif.
---

# Panduan Desain UI/UX Java Swing — Soft Light & Modern Interactive

## 1. Aturan Teknis Mutlak
- Gunakan **Java Swing murni & Graphics2D** tanpa library eksternal (tanpa Maven/Gradle, tanpa JavaFX, tanpa CSS, tanpa bergantung pada file gambar PNG/JPG eksternal).
- **Jangan mengubah logika bisnis** di `src/model/`, `src/repository/`, dan `src/service/`. Perubahan hanya di `src/view/` (dan `Main.java` hanya jika perlu inisialisasi UI default/font).
- Pertahankan seluruh fitur, validasi, auto-refresh 30 detik, serta kompatibilitas `test/LogicTest.java` dan `test/GuiSmoke.java`.
- Selalu aktifkan `KEY_ANTIALIASING` dan `KEY_TEXT_ANTIALIASING` pada semua custom `paintComponent`.

## 2. Sistem Warna (Soft Terang + Gradasi Halus)
- **Canvas Background:** Gradasi vertikal/diagonal sangat lembut `#F8FAFC` -> `#EFF8F7`.
- **Card Surface:** `#FFFFFF` dengan sudut membulat (`arc = 16`), border tipis `#E2E8F0`, dan *soft drop shadow* bertingkat (alpha rendah) agar tampak melayang dan tidak flat.
- **Sidebar / Nav Surface:** `#FFFFFF` atau `#F8FAFC` dengan pemisah kanan tipis `#E2E8F0`; item aktif memakai latar pastel `#E6FFFA` dan teks/ikon `#0D9488`.
- **Primary Gradient Accent:** `#14B8A6` -> `#0D9488` (hover: `#0D9488` -> `#0F766E`, pressed: `#115E59`).
- **Secondary / Outline Button:** Latar `#FFFFFF`, border `#CBD5E1`, teks `#334155`, hover latar `#F1F5F9`.
- **Danger Button (Soft):** Latar `#FFF1F2` atau gradasi `#F43F5E` -> `#E11D48` untuk aksi destruktif.
- **Tipografi:** Heading `#0F172A`, Body `#334155`, Muted `#64748B`.
- **Slot Jadwal & Status Pill Badge (Pastel + Garis Kiri 3px):**
  - Kosong / Lunas / Selesai: Latar `#DCFCE7`, aksen `#10B981`, teks `#065F46`.
  - Terisi / Dibatalkan: Latar `#FFE4E6`, aksen `#F43F5E`, teks `#9F1239`.
  - Milik Anda (Booking sendiri): Latar `#E0F2FE`, aksen `#0EA5E9`, teks `#075985`.
  - Menunggu Bayar / Menunggu Konfirmasi: Latar `#FEF3C7`, aksen `#F59E0B`, teks `#92400E`.
  - Tidak Tersedia / Lewat: Latar `#F1F5F9`, aksen `#CBD5E1`, teks `#94A3B8`.

## 3. Komponen Interaktif Wajib di `src/view/UiUtil.java`
- `GradientCanvasPanel`: Panel latar dengan gradasi terang halus dan aksen lingkaran/gelombang lembut transparan (alpha sangat tipis).
- `ShadowCardPanel`: Panel putih bersudut membulat dengan bayangan lembut (non-flat).
- `ModernButton`: Tombol membulat (`arc = 10–12`) dengan gradasi halus, `Cursor.HAND_CURSOR`, perubahan warna responsif saat *hover* dan *pressed*.
- `ModernTextField` & `ModernPasswordField`: Input membulat dengan *placeholder*, ikon vektor kecil di sisi kiri (digambar via `Graphics2D`, seperti ikon user dan gembok), *padding* lega, dan *focus ring* berwarna `#14B8A6` saat aktif.
- `SidebarNavButton`: Tombol navigasi kiri membulat dengan ikon vektor sederhana, efek *hover* halus, dan state aktif pastel teal.
- `PillBadgeRenderer` & `PastelSlotRenderer`: Renderer tabel untuk status berbentuk kapsul pastel dan sel jadwal pastel bergaris aksen kiri 3px lengkap dengan efek *hover* baris/sel.
- `KpiCard`: Kartu ringkasan statistik dengan label kecil di atas, angka besar tebal di tengah, dan lencana/ikon aksen lembut.
- `ModernScrollBarUI`: Scrollbar ramping membulat tanpa tombol panah klasik Swing.
