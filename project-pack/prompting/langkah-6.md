# Langkah 6: Layar tetap menyala, statistik bulanan, highlight EPUB, dan cari kata EPUB

## Konteks
MyBuku (app Android, Kotlin + Jetpack Compose, offline) sudah bisa membaca PDF dan EPUB, punya Rak berstatus, halaman Statistik (hari ini, pekan ini, streak, grafik 7 hari), serta ekspor dan impor data. Langkah ini menambah empat hal, dikerjakan BERURUTAN dari yang ringan ke yang berat: (A) layar tetap menyala saat membaca, (B) statistik bulanan, (C) highlight teks di EPUB, (D) cari kata di EPUB.

## Cara mengerjakan (supaya tidak terlalu berat)
- [ ] Kerjakan urutan A, B, C, D. Selesaikan satu bagian sampai app bisa dibuild dan bagian sebelumnya tidak rusak, baru lanjut ke bagian berikutnya.
- [ ] Untuk tiap bagian, buka hanya file yang dibutuhkan bagian itu. Jangan membaca seluruh proyek.
- [ ] Kalau waktu atau ukuran kerja tidak cukup untuk semua, berhenti di bagian terakhir yang sudah rapi dan stabil, lalu laporkan bagian mana yang belum. Jangan menyisakan bagian yang setengah jadi.

## Tugas

### A. Layar tetap menyala saat membaca
- [ ] Selama layar baca (PDF atau EPUB) tampil, layar HP tidak mati sendiri walau waktu layar mati bawaan HP hanya 15 detik atau 1 menit. Pakai cara bawaan Android untuk menahan layar tetap menyala.
- [ ] Penahan dilepas begitu layar baca ditutup (kembali ke Rak) atau app ke latar belakang, sehingga di luar layar baca layar HP kembali mengikuti pengaturan sistem.
- [ ] Tambah satu pilihan hidup/mati "Layar tetap menyala saat membaca" di tempat pengaturan tema dan ukuran huruf yang sudah ada. Bawaannya hidup. Pilihan disimpan dan tetap ada setelah app ditutup.

### B. Statistik bulanan
- [ ] Tambah bagian bulanan di halaman Statistik yang sudah ada, di bawah grafik 7 hari. Bagian yang lama tidak diubah.
- [ ] Tampilkan: nama bulan dan tahun, total waktu baca bulan itu, jumlah hari membaca (hari dengan waktu baca lebih dari 0), dan rata-rata per hari.
- [ ] Rata-rata per hari = total dibagi jumlah hari yang sudah berjalan di bulan itu (bulan berjalan: sampai hari ini; bulan lalu: seluruh hari bulan itu).
- [ ] Diagram batang sederhana satu batang per hari dari tanggal 1 sampai akhir bulan, digambar sendiri dengan Compose. Label tanggal cukup tiap beberapa hari (contoh: 1, 5, 10, 15, 20, 25, 30) supaya tidak berdesakan di layar HP.
- [ ] Tombol bulan sebelumnya dan bulan berikutnya. Tidak bisa maju melewati bulan ini, dan tidak bisa mundur lebih awal dari bulan yang punya data waktu baca paling awal.
- [ ] Pakai tabel waktu baca per hari yang sudah ada. TIDAK ada tabel baru dan TIDAK ada migrasi database untuk bagian ini.
- [ ] Bulan tanpa data tampil nol dan batang kosong dengan jelas, tanpa crash. Pakai pemformat waktu yang sudah ada (contoh: "1 jam 25 menit").

### C. Highlight teks di EPUB
- [ ] Buka dulu kode pembaca EPUB (WebView) dan cara progres serta tanda halaman EPUB disimpan.
- [ ] User bisa memilih (menyorot) teks di halaman EPUB lalu memilih "Highlight". Teks itu diberi warna latar kuning (satu warna saja).
- [ ] Highlight tersimpan per buku dan tampil lagi saat buku dibuka ulang, termasuk setelah app ditutup total.
- [ ] Mengetuk teks yang sudah di-highlight menampilkan pilihan "Hapus highlight".
- [ ] Daftar highlight per buku (layar sederhana dari layar baca EPUB): tiap baris berisi cuplikan teks dan nama bab. Mengetuk baris melompat ke posisi highlight itu.
- [ ] Simpan di tabel BARU lewat migrasi Room (versi database naik satu dari yang sekarang): id buku, bab, posisi teks di bab, teks terpilih, dan waktu dibuat. Data lama TIDAK boleh hilang dan app TIDAK boleh crash setelah update.
- [ ] Pembaca EPUB sekarang berjalan tanpa JavaScript. Menyorot dan mewarnai teks kemungkinan butuh JavaScript. Kalau perlu, aktifkan HANYA untuk halaman buku lokal, tanpa akses internet, dan sebut keputusan ini di laporan akhir.
- [ ] Ikutkan highlight di ekspor dan impor data: naikkan `versiFormat` menjadi 2. File cadangan lama (versi 1) tetap bisa diimpor, dan highlight dianggap kosong.

### D. Cari kata di EPUB
- [ ] Tambah tombol cari di layar baca EPUB. Tombol ini TIDAK tampil di layar baca PDF (pembaca PDF bawaan Android tidak bisa membaca teks di dalam PDF).
- [ ] User mengetik kata, lalu muncul daftar hasil: cuplikan kalimat yang memuat kata itu dan nama bab. Tidak peka huruf besar-kecil. Maksimal 100 hasil.
- [ ] Mengetuk satu hasil melompat ke posisi itu, dan kata ditandai sementara (beda dari highlight, tidak disimpan).
- [ ] Pencarian langsung di teks bab, tanpa tabel indeks baru. Jalan di luar thread utama, tampilkan "Mencari..." selama berjalan. Tidak ada hasil: tampilkan "Kata tidak ditemukan".

## Fitur / hasil yang diinginkan
- Membaca lama tanpa layar mati sendiri, tapi bisa dimatikan.
- Melihat seberapa banyak membaca dalam satu bulan dan membandingkan dengan bulan lalu.
- Menandai bagian penting di EPUB dan menemukannya lagi, serta mencari kata di dalam buku EPUB.
- Belum ada: warna highlight lain, catatan pada highlight, highlight di PDF, cari kata di PDF, cari di semua buku sekaligus.

## Acuan UI/UX
- Belum ada, pakai tampilan polos: teks, tombol biasa, diagram batang hitam sederhana, dan daftar teks. Tanpa desain tambahan. Jangan mengarang desain sendiri.
- Beri nama jelas pada elemen tampilan, contoh: `pilihan-layar-menyala`, `teks-nama-bulan`, `teks-waktu-bulan-ini`, `teks-rata-rata-harian`, `teks-hari-membaca`, `grafik-bulan`, `tombol-bulan-sebelumnya`, `tombol-bulan-berikutnya`, `tombol-highlight`, `tombol-hapus-highlight`, `daftar-highlight`, `tombol-cari`, `kotak-cari`, `daftar-hasil-cari`.

## Aturan khusus langkah ini
- Struktur kode: satu fitur satu folder, fitur baru = file baru. Layar menyala: pengaturan di `pengaturan/`, pemasangannya hanya panggilan kecil di layar baca. Statistik bulanan: file baru di `statistik/`. Highlight: folder baru `highlight/`. Cari kata: folder baru `cari/`. Tabel dan akses data di `data/`. Logika dipisah dari tampilan.
- Penamaan: PascalCase untuk file dan class, camelCase untuk fungsi dan variabel. Kode berbahasa Inggris, teks yang dilihat pengguna berbahasa Indonesia.
- Jangan mengubah cara kerja layar baca, progres, tanda halaman, tema, status rak, pencatat waktu, dan statistik yang sudah ada, selain menambah yang diminta di sini.
- Penyimpanan dan pencarian berjalan di luar thread utama. HP uji: RAM kecil (3 GB), jadi harus ringan.
- Jangan menyalin, memindahkan, atau mengubah file buku user.
- Jangan mengubah folder `.github/` tanpa persetujuan user.
- Sebut di laporan akhir sebagai rekomendasi AI (supaya user bisa mengganti): layar menyala bawaan hidup, warna highlight kuning, batas 100 hasil cari, cara menghitung rata-rata per hari, dan apakah JavaScript diaktifkan untuk highlight.
- Jangan menambah fitur di luar daftar tugas ini.

## Selesai kalau
- A: layar tidak mati sendiri saat membaca PDF dan EPUB; di Rak layar mengikuti pengaturan HP; kalau pilihan dimatikan, layar mati sesuai pengaturan HP; pilihan tetap setelah app ditutup.
- B: bagian bulanan menampilkan total, hari membaca, rata-rata, dan batang per hari yang sesuai dengan data; pindah bulan berjalan; bulan kosong tampil rapi; bagian statistik lama tidak berubah.
- C: highlight bisa dibuat, tampil lagi setelah buka ulang, bisa dihapus, daftar highlight melompat ke posisi yang benar; ekspor lalu impor mengembalikan highlight; file cadangan lama tetap bisa diimpor.
- D: mengetik kata menampilkan hasil dengan cuplikan dan bab; mengetuk hasil melompat ke posisi yang benar; tidak ada hasil tampil pesan; tombol cari tidak muncul di PDF.
- Update dari versi sebelumnya tidak menghapus data dan tidak crash.
