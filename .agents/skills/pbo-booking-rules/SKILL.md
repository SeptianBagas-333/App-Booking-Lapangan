---
name: pbo-booking-rules
description: Gunakan skill ini setiap kali menambah fitur, memperbaiki bug, atau mengubah kode di proyek Java Swing App-Booking-Lapangan.
---

# Aturan Pengembangan Proyek PBO Booking Lapangan

1. Pertahankan struktur package yang ada (`model`, `repository`, `service`, `view`, `exception`, `util`) tanpa merombak arsitektur utama.
2. Gunakan Java Swing murni (jangan bermigrasi ke JavaFX atau memakai CSS eksternal).
3. Seluruh penyimpanan data wajib menggunakan format CSV berpemisah `|` mengikuti pola `repository/CsvFile.java` di folder `data/`.
4. Gunakan ulang hierarki class OOP yang sudah ada (seperti `model.Pembayaran` dan enum `Member`) bila relevan.
5. Setiap penambahan atau perubahan logika bisnis wajib disertai pembaruan test case di `test/LogicTest.java`, lalu jalankan pengujian tersebut untuk memastikan semuanya lulus.
