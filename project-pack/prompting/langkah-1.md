# Langkah 1: Zoom dan ketuk sisi layar (PDF)

## Konteks
MyBuku (app Android, Kotlin + Jetpack Compose, offline) sudah punya pilihan folder, daftar buku di Rak, layar baca PDF (geser halaman, progres baca, tanda halaman, tema terang/gelap), dan semuanya sudah berjalan. Langkah ini menambah dua kemudahan baca di layar baca PDF: zoom dengan cubit dua jari, dan pindah halaman dengan mengetuk sisi layar. EPUB tidak disentuh di langkah ini.

## Tugas
- [ ] Buka dulu kode layar baca PDF yang sudah ada dan pahami cara kerjanya. Tambahkan fitur baru tanpa mengubah cara kerja yang sudah ada.
- [ ] Zoom: cubit dua jari untuk memperbesar dan memperkecil halaman, dengan batas 1x sampai 4x (batas ini rekomendasi AI, user menyerahkan keputusannya).
- [ ] Saat halaman diperbesar, halaman bisa digeser ke segala arah (atas, bawah, kiri, kanan) dan tidak bisa digeser keluar dari tepi halaman.
- [ ] Halaman dirender ulang sesuai level zoom supaya tulisan tetap tajam, bukan sekadar gambar yang dibesarkan. Render hanya bagian halaman yang terlihat di layar, bukan seluruh halaman, supaya gambar tidak raksasa di memori.
- [ ] Saat zoom di atas 1x, geser satu jari dipakai untuk menggeser halaman yang diperbesar (bukan pindah halaman). Pindah halaman saat sedang zoom dilakukan lewat ketuk sisi layar. Saat zoom 1x, geser pindah halaman tetap berfungsi seperti sekarang.
- [ ] Level zoom TIDAK di-reset otomatis saat pindah halaman. Tidak ada ketuk dua kali, tombol plus minus, atau tombol reset zoom. Kembali ke 1x lewat cubit memperkecil.
- [ ] Simpan level zoom per buku. Tabelnya BARU (id buku dan level zoom), lewat migrasi Room (versi database naik). Data yang sudah ada TIDAK boleh hilang dan app TIDAK boleh crash setelah update.
- [ ] Simpan level zoom setelah user selesai mencubit dan saat layar baca ditutup. Jangan menyimpan di setiap gerakan cubit.
- [ ] Saat buku dibuka lagi, langsung pakai level zoom yang tersimpan. Kalau belum ada, mulai dari 1x.
- [ ] Ketuk sisi layar: ketuk sisi kanan pindah ke halaman berikutnya, ketuk sisi kiri pindah ke halaman sebelumnya. Area ketuk: sekitar sepertiga lebar layar di kiri dan kanan, bagian tengah tidak melakukan apa-apa (ukuran ini rekomendasi AI).
- [ ] Ketuk di halaman pertama sisi kiri, atau di halaman terakhir sisi kanan, tidak melakukan apa-apa dan tidak crash.
- [ ] Ketuk sisi layar tidak boleh ikut terpicu saat user sedang mencubit atau menggeser halaman.
- [ ] Penyimpanan halaman terakhir (progres) tetap bekerja untuk pindah halaman lewat ketuk sisi layar.

## Fitur / hasil yang diinginkan
- User bisa memperbesar halaman PDF sampai 4x dan tulisan tetap tajam.
- Halaman yang diperbesar bisa digeser ke segala arah dengan nyaman.
- Level zoom tiap buku diingat setelah app ditutup lalu dibuka lagi.
- User bisa membalik halaman dengan satu ketukan di sisi layar, tanpa harus menggeser.
- Prioritas utama: stabil. Lebih baik sederhana tapi tidak crash dan tidak macet.

## Acuan UI/UX
- Belum ada, pakai tampilan polos: tidak ada tombol atau elemen tampilan baru. Zoom dan ketuk sisi layar hanya gerakan di layar baca. Tanpa warna dan tanpa desain. Jangan mengarang desain sendiri.
- Beri nama jelas pada bagian kode yang terkait supaya mudah disambung ke mockup nanti (contoh: `area-ketuk-kiri`, `area-ketuk-kanan`, `halaman-pdf-zoom`).

## Aturan khusus langkah ini
- Struktur kode: logika zoom dan logika ketuk sisi layar masing-masing di file baru di folder `baca/`, tabel zoom di folder `data/`. Fitur baru = file baru. Logika dipisah dari tampilan.
- Penamaan: PascalCase untuk file dan class, camelCase untuk fungsi dan variabel. Kode berbahasa Inggris, teks yang dilihat pengguna berbahasa Indonesia.
- Pemuatan dan render ulang halaman berjalan di luar thread utama supaya layar tidak macet. Penyimpanan ke database juga di luar thread utama.
- Pembaca PDF bawaan Android hanya bisa membuka satu halaman pada satu waktu. Pertahankan aturan ini dan tutup halaman segera setelah selesai dirender.
- HP uji: RAM kecil (3 GB). Batasi ukuran gambar yang dirender dan jumlah gambar di memori, dan bebaskan memori gambar yang sudah tidak dipakai. Render ulang saat zoom boleh ditunda sebentar (mis. setelah gerakan berhenti) supaya tidak berat.
- Jangan mengubah cara kerja progres baca, tanda halaman, dan tema yang sudah ada.
- Jangan mengubah folder `.github/` tanpa persetujuan user.
- Sebut di laporan akhir: batas zoom, ukuran area ketuk, dan cara geser saat zoom adalah rekomendasi AI, supaya user bisa mengganti kalau mau.
- Jangan menambah fitur di luar daftar tugas ini.

## Selesai kalau
- Mencubit dua jari memperbesar halaman sampai maksimal 4x dan memperkecil sampai minimal 1x, dan tulisan tetap tajam saat diperbesar.
- Halaman yang diperbesar bisa digeser ke segala arah dan tidak bisa keluar dari tepi halaman.
- Saat zoom 1x, geser pindah halaman berfungsi seperti sebelumnya.
- Mengetuk sisi kanan layar pindah ke halaman berikutnya dan sisi kiri ke halaman sebelumnya, termasuk saat sedang di-zoom.
- Mengetuk bagian tengah layar tidak melakukan apa-apa.
- Tutup app total, buka lagi, buka buku yang tadi di-zoom: level zoom masih sama.
- Update dari versi sebelumnya tidak menghapus data (daftar buku, progres, tanda halaman, tema) dan tidak crash.
- PDF besar (300 halaman atau lebih) tetap lancar saat di-zoom dan tidak crash.
