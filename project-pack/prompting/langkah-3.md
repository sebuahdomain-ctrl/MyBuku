# Langkah 3: Status rak

## Konteks
MyBuku (app Android, Kotlin + Jetpack Compose, offline) sudah bisa membaca PDF dan EPUB lengkap dengan progres baca dan tanda halaman. Sekarang Rak menampilkan semua buku dalam satu daftar polos (nama, jenis, persen progres, dan penanda "file tidak ditemukan"). Langkah ini mengelompokkan buku di Rak berdasarkan status: sedang dibaca, mau dibaca, dan selesai.

## Tugas
- [ ] Buka dulu kode Rak, tabel buku, dan penyimpanan progres yang sudah ada. Pakai ulang yang bisa dipakai, tanpa mengubah cara kerjanya.
- [ ] Buat tabel status buku sebagai tabel BARU lewat migrasi Room (versi database naik): id buku dan status (sedang dibaca, mau dibaca, atau selesai). Data buku, progres, dan tanda halaman yang sudah ada TIDAK boleh hilang dan app TIDAK boleh crash setelah update.
- [ ] Buku yang belum punya status dianggap "mau dibaca". Saat update dari versi sebelumnya, buku yang sudah punya progres diisi otomatis: progres 100% menjadi "selesai", progres di bawah itu menjadi "sedang dibaca".
- [ ] Di Rak, tampilkan tiga kelompok yang bisa dipilih: "Sedang dibaca", "Mau dibaca", dan "Selesai". Satu kelompok tampil pada satu waktu, dan kelompok awal yang tampil adalah "Sedang dibaca". Tiap pilihan kelompok menampilkan jumlah bukunya.
- [ ] Baris buku di dalam kelompok tetap menampilkan nama, jenis, persen progres, dan penanda "file tidak ditemukan" seperti sekarang.
- [ ] Kalau satu kelompok kosong, tampilkan pesan "Belum ada buku di sini".
- [ ] Tambah tombol "Ubah status" di tiap baris buku yang membuka pilihan tiga status. Memilih satu status langsung memindahkan buku ke kelompok itu.
- [ ] Perubahan otomatis: buku berstatus "mau dibaca" yang dibuka untuk pertama kali pindah ke "sedang dibaca".
- [ ] Perubahan otomatis: buku pindah ke "selesai" saat progresnya BARU mencapai 100% (halaman terakhir PDF atau akhir bab terakhir EPUB). Ini hanya terjadi saat progres mencapai 100%, bukan setiap kali buku dibuka.
- [ ] Pilihan manual user selalu diutamakan. Buku yang sudah "selesai" lalu dibuka lagi tetap "selesai" kecuali user mengubahnya sendiri.
- [ ] Buku yang ditandai "file tidak ditemukan" tetap muncul di kelompoknya dan datanya tidak dihapus.
- [ ] Buku baru dari pindai folder atau tambah buku satuan langsung masuk ke "Mau dibaca".
- [ ] Status tersimpan dan tetap ada setelah app ditutup lalu dibuka lagi.

## Fitur / hasil yang diinginkan
- Rak terbagi tiga kelompok yang gampang dipindah-pindah, dan tiap buku ada di tepat satu kelompok.
- Status berubah otomatis di dua momen (pertama dibuka, dan selesai dibaca), tapi user selalu bisa mengubahnya sendiri.
- Belum ada pencarian, pengurutan khusus, sampul buku, atau rak buatan sendiri.
- Prioritas utama: stabil dan data tidak hilang.

## Acuan UI/UX
- Belum ada, pakai tampilan polos: tiga tombol teks sebagai pilihan kelompok di atas daftar, dan satu tombol teks di tiap baris. Tanpa warna dan tanpa desain. Jangan mengarang desain sendiri.
- Beri nama jelas pada elemen tampilan (contoh: `tab-sedang-dibaca`, `tab-mau-dibaca`, `tab-selesai`, `teks-jumlah-buku`, `tombol-ubah-status`, `pilihan-status`, `teks-kelompok-kosong`).

## Aturan khusus langkah ini
- Struktur kode: logika status di folder `status/` (file baru), tabel dan akses data di `data/`, tampilan kelompok di `rak/`. Fitur baru = file baru. Logika dipisah dari tampilan. Layar `baca/` dan `epub/` hanya memanggil fungsi dari `status/`.
- Penamaan: PascalCase untuk file dan class, camelCase untuk fungsi dan variabel. Kode berbahasa Inggris, teks yang dilihat pengguna berbahasa Indonesia.
- Penyimpanan ke database berjalan di luar thread utama supaya layar tidak macet.
- HP uji: RAM kecil (3 GB), jaga kode ringan.
- Jangan mengubah cara kerja pindai folder, tambah buku, progres, tanda halaman, dan tema.
- Jangan mengubah folder `.github/` tanpa persetujuan user.
- Sebut di laporan akhir: kelompok awal yang tampil, aturan perpindahan otomatis, dan pengisian status buku lama saat update adalah rekomendasi AI, supaya user bisa mengganti kalau mau.
- Jangan menambah fitur di luar daftar tugas ini.

## Selesai kalau
- Rak menampilkan tiga kelompok, dan tiap buku muncul di tepat satu kelompok dengan jumlah yang benar.
- Menekan "Ubah status" dan memilih status baru langsung memindahkan buku ke kelompok itu.
- Membuka buku "mau dibaca" untuk pertama kali memindahkannya ke "sedang dibaca".
- Membaca sampai halaman terakhir (PDF) atau akhir bab terakhir (EPUB) memindahkan buku ke "selesai".
- Tutup app total, buka lagi: status semua buku masih sama.
- Update dari versi sebelumnya tidak menghapus data dan tidak crash, dan buku lama masuk ke kelompok yang sesuai progresnya.
- Buku dengan "file tidak ditemukan" tetap tampil di kelompoknya tanpa crash.
