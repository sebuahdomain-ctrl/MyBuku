# Langkah 4: Statistik baca

## Konteks
MyBuku (app Android, Kotlin + Jetpack Compose, offline) sudah bisa membaca PDF dan EPUB lengkap, punya progres baca, dan Rak yang dikelompokkan menurut status (sedang dibaca, mau dibaca, selesai). Langkah ini menambah halaman statistik baca: berapa lama user membaca, berapa buku selesai, streak hari berturut-turut, persentase progres tiap buku, dan grafik waktu baca 7 hari terakhir. Semua data disimpan di HP, tanpa internet.

## Tugas
- [ ] Buka dulu kode layar baca PDF, layar baca EPUB, dan penyimpanan status yang sudah ada. Pasang pencatat waktu dengan perubahan sekecil mungkin di layar-layar itu.
- [ ] Catat waktu baca: hitung detik saat layar baca (PDF atau EPUB) sedang tampil dan app berada di depan. Berhenti menghitung saat layar baca ditutup, app ke latar belakang, atau layar HP mati. Mulai lagi saat kembali.
- [ ] Simpan waktu baca per hari: tabel BARU lewat migrasi Room (versi database naik) berisi tanggal dan total detik membaca hari itu. Data yang sudah ada TIDAK boleh hilang dan app TIDAK boleh crash setelah update.
- [ ] Simpan waktu saat layar baca ditutup, saat app ke latar belakang, dan berkala sekitar tiap 30 detik selama membaca, supaya waktu tidak hilang kalau app tertutup paksa. Jangan menyimpan di setiap detik.
- [ ] Pergantian hari mengikuti jam HP (tengah malam waktu setempat). Satu pekan dihitung Senin sampai Minggu.
- [ ] Tambah tombol "Statistik" di Rak yang membuka halaman statistik, dan tombol kembali ke Rak.
- [ ] Halaman statistik menampilkan: total waktu baca hari ini, total waktu baca pekan ini, jumlah buku selesai (buku berstatus "selesai"), dan streak.
- [ ] Streak: jumlah hari berturut-turut sampai hari ini di mana user membaca minimal 1 menit per hari. Kalau hari ini belum membaca tapi kemarin membaca, streak kemarin tetap tampil dan baru putus setelah hari ini lewat tanpa membaca. Kalau belum pernah membaca, streak 0.
- [ ] Grafik waktu baca 7 hari terakhir (termasuk hari ini): diagram batang sederhana, satu batang per hari dengan label hari dan menit di tiap batang. Gambar sendiri dengan Compose, tanpa library grafik tambahan.
- [ ] Daftar persentase progres tiap buku: satu baris per buku (nama dan persen), buku yang belum pernah dibuka tidak menampilkan persen. Ambil dari progres yang sudah tersimpan (PDF dan EPUB).
- [ ] Kalau belum ada data waktu baca, tampilkan nol dan batang kosong dengan jelas, jangan crash.
- [ ] Tampilkan waktu dalam format mudah dibaca (contoh: "1 jam 25 menit", "12 menit", "0 menit").

## Fitur / hasil yang diinginkan
- User bisa melihat seberapa banyak dan seberapa rutin ia membaca.
- Waktu baca hanya dihitung saat benar-benar membaca (layar baca tampil), bukan saat app terbuka di Rak.
- Angka tetap benar setelah app ditutup lalu dibuka lagi.
- Belum ada statistik per buku (waktu baca tiap buku), target harian, pengingat, atau berbagi hasil.
- Prioritas utama: akurat, stabil, dan ringan.

## Acuan UI/UX
- Belum ada, pakai tampilan polos: satu halaman berisi teks angka, diagram batang hitam sederhana, dan daftar teks. Tanpa warna dan tanpa desain. Jangan mengarang desain sendiri.
- Beri nama jelas pada elemen tampilan (contoh: `tombol-statistik`, `halaman-statistik`, `teks-waktu-hari-ini`, `teks-waktu-pekan-ini`, `teks-buku-selesai`, `teks-streak`, `grafik-7-hari`, `batang-hari`, `daftar-progres-buku`).

## Aturan khusus langkah ini
- Struktur kode: logika pencatat waktu dan perhitungan statistik di folder `statistik/` (file baru), tabel dan akses data di `data/`. Layar `baca/` dan `epub/` hanya memanggil fungsi dari `statistik/`. Fitur baru = file baru. Logika dipisah dari tampilan.
- Penamaan: PascalCase untuk file dan class, camelCase untuk fungsi dan variabel. Kode berbahasa Inggris, teks yang dilihat pengguna berbahasa Indonesia.
- Penyimpanan dan perhitungan berjalan di luar thread utama supaya layar tidak macet.
- HP uji: RAM kecil (3 GB). Pencatat waktu harus ringan dan tidak boleh membuat layar baca lebih berat.
- Tidak ada deteksi "user diam" di langkah ini. Waktu dihitung selama layar baca tampil.
- Jangan mengubah cara kerja layar baca, progres, tanda halaman, tema, dan status rak, selain menambah panggilan pencatat waktu.
- Jangan mengubah folder `.github/` tanpa persetujuan user.
- Sebut di laporan akhir: batas 1 menit untuk streak, awal pekan di hari Senin, dan interval simpan 30 detik adalah rekomendasi AI, supaya user bisa mengganti kalau mau.
- Jangan menambah fitur di luar daftar tugas ini.

## Selesai kalau
- Membaca beberapa menit lalu membuka Statistik: waktu hari ini dan pekan ini bertambah sesuai lama membaca.
- Waktu tidak bertambah saat app di latar belakang, layar HP mati, atau user hanya berada di Rak.
- Jumlah buku selesai sama dengan jumlah buku berstatus "selesai" di Rak.
- Streak benar: bertambah saat membaca di hari berurutan, dan kembali ke 0 setelah ada hari terlewat tanpa membaca.
- Grafik 7 hari menampilkan tujuh batang dengan label hari dan menit yang sesuai.
- Daftar persentase tiap buku sesuai progres di Rak.
- Tutup app total, buka lagi: semua angka statistik masih sama.
- Update dari versi sebelumnya tidak menghapus data dan tidak crash, dan statistik kosong tampil rapi.
