# TAHAP 1: Fondasi proyek

Tujuan: semua fondasi proyek selesai dan disetujui, KECUALI tampilan. Hasilnya: `ringkasan-project.md` terisi, serta bagian Fitur dan Belum ditentukan di `peta-project.md`.

## Aturan tahap ini
- DILARANG menulis file apa pun sebelum user setuju di Rangkuman (langkah 5).
- JANGAN menanyakan atau membahas tampilan. Itu urusan TAHAP 2.
- Aturan bertanya (satu pertanyaan, banyak usulan bernomor, skip, "terserah") ada di `mulai-dari-sini.md`.
- Satu langkah wawancara boleh terdiri dari beberapa pertanyaan. JANGAN merangkum di tiap pertanyaan.
- Semua usulan datang dari AI, user tinggal menjawab setuju, tidak, atau nomor.

## Alur wawancara (satu per satu)
1. Ide dan tujuan: proyeknya apa, untuk siapa, nama proyeknya, dan jenisnya (website, app Android, atau lainnya). Nama dipakai untuk nama zip.
2. Fitur: usulkan daftar fitur (8-10 usulan bernomor), tandai ★ yang terpenting.
3. Tech stack dan cara membuat (sederhanakan):
   - Tanya dulu: proyek ini perlu menyimpan data atau login?
   - Kalau perlu istilah, pakai analogi: front-end = ruang makan (tampilan), back-end = dapur (logika), database = gudang (data).
   - Tawarkan: A. Front-end saja. B. Front-end + back-end + database simpel (contoh: Firebase atau Supabase). Beri rekomendasi.
   - Front-end di sini adalah kode tampilan yang berjalan, TERPISAH dari mockup.
4. Aturan kode: usulkan struktur folder kode, gaya penamaan, dan hal yang tidak boleh diubah (atau "tidak ada"). Cukup satu usulan lengkap supaya user tinggal menjawab "setuju". Usulkan juga agar fitur baru dibuat sebagai file baru supaya file lama tidak kepanjangan.
5. Cek kelengkapan lalu Rangkuman (lihat di bawah).
6. Rakit dan berhenti.

## Syarat "Tahap 1 siap"
AI baru boleh menyatakan Tahap 1 siap kalau semua ini sudah terjawab atau disetujui:
- Nama proyek dan jenisnya
- Tujuan dan siapa penggunanya
- Fitur terpenting (dan fitur lain kalau ada)
- Perlu data/login atau tidak, dan tech stack-nya
- Aturan kode (struktur folder, penamaan, hal yang tidak boleh diubah)

Kalau ada yang di-skip user, jangan diisi. Tulis "belum ditentukan". Kalau yang di-skip itu menghalangi pembuatan proyek, beri saran prioritas (aturan di `mulai-dari-sini.md`) dan tunggu keputusan user.

## Rangkuman (langkah 5)
Satu rangkuman untuk SEMUA yang dibahas di tahap ini, format ✅/❌/❓ di `mulai-dari-sini.md`. Untuk ❓, tampilkan saran prioritas. Tunggu user setuju atau koreksi.

## Rakit (langkah 6, baru boleh menulis file)
- Isi `ringkasan-project.md` (tentang proyek, tech stack, aturan kode, catatan penting).
- Isi bagian Fitur dan Belum ditentukan di `peta-project.md`. Bagian yang di-skip ditulis "belum ditentukan", jangan diisi.
- Timpa "Posisi terakhir" di `peta-project.md`: Tahap 1 selesai.
- Berhenti. Kabari user bahwa fondasi siap dan ia tinggal bilang "TAHAP 2".

## Kalau tahap ini diulang untuk mengubah fondasi
Baca `ringkasan-project.md` dan `peta-project.md`. Pastikan apa yang diubah (kalau belum jelas, tanya dengan usulan bernomor). Buat rangkuman kecil dan sebut file yang akan berubah. Setelah user setuju, timpa isinya di tempatnya. Terapkan aturan "Kalau tahap yang diulang berdampak ke hal lain" di `mulai-dari-sini.md`.
