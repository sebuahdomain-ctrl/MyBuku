# Langkah 2: Baca EPUB lengkap

## Konteks
MyBuku (app Android, Kotlin + Jetpack Compose, offline) sudah punya pilihan folder, daftar buku di Rak (EPUB dan PDF, hanya alamat file yang disimpan), serta layar baca PDF lengkap dengan progres, tanda halaman, dan tema terang/gelap. Sekarang menekan buku EPUB hanya menampilkan pesan "EPUB belum didukung". Langkah ini membuat EPUB bisa dibuka dan dibaca, dengan fitur yang setara PDF: lanjut dari posisi terakhir, tanda halaman, dan tema, ditambah pengaturan ukuran huruf (khusus EPUB karena teksnya bisa mengalir).

## Tugas
- [ ] Buka dulu kode Rak, layar baca PDF, dan penyimpanan tema yang sudah ada. Pakai ulang yang bisa dipakai, tanpa mengubah cara kerja PDF.
- [ ] Saat user menekan buku EPUB di Rak, buka layar baca EPUB (menggantikan pesan "EPUB belum didukung").
- [ ] Baca isi file EPUB dari alamat file yang tersimpan, tanpa menyalin file. Ambil urutan bab (spine) dan judul buku dari file EPUB.
- [ ] Tampilkan satu bab pada satu waktu, dan hanya bab yang sedang dibuka yang dimuat di memori. Bab dibaca dengan cara menggulir ke bawah.
- [ ] Sediakan tombol "Bab sebelumnya" dan "Bab berikutnya", serta penunjuk "Bab X dari Y".
- [ ] Simpan posisi terakhir tiap buku EPUB: bab dan posisi gulir di dalam bab. Pakai tabel BARU lewat migrasi Room (versi database naik), terpisah dari tabel progres PDF. Data yang sudah ada TIDAK boleh hilang dan app TIDAK boleh crash setelah update.
- [ ] Simpan posisi otomatis setelah user berhenti menggulir sebentar, dan juga saat layar baca ditutup (tombol kembali atau app ke latar belakang). Jangan menyimpan di setiap gerakan gulir.
- [ ] Saat buku dibuka, langsung tampilkan posisi terakhir. Kalau belum ada, mulai dari awal buku.
- [ ] Di Rak, tampilkan persentase progres di baris buku EPUB. Persen dihitung perkiraan dari bab dan posisi di dalam bab. Buku yang belum pernah dibuka tidak menampilkan persen. Akhir bab terakhir dihitung 100%.
- [ ] Ukuran huruf: tombol "Huruf lebih kecil" dan "Huruf lebih besar", dengan beberapa tingkat dan batas minimal dan maksimal yang masih nyaman dibaca. Teks langsung berubah tanpa pindah bab. Simpan pilihan di HP (DataStore Preferences), berlaku untuk semua buku EPUB.
- [ ] Setelah ukuran huruf berubah, posisi baca tetap di bagian teks yang sama sebisa mungkin (jangan lompat ke awal bab).
- [ ] Tema terang/gelap di layar baca EPUB memakai pilihan tema yang sudah tersimpan di app dan tombol ganti tema yang sama seperti PDF. Terang: latar putih, teks hitam. Gelap: latar hitam, teks putih, diatur lewat warna teks dan latar (bukan membalik warna gambar). Gambar di dalam buku tidak berubah warna.
- [ ] Tanda halaman EPUB: tombol "Tandai halaman ini" menyimpan bab dan posisi gulir saat itu. Tabel BARU lewat migrasi Room, terpisah dari tanda halaman PDF. Tombol "Daftar tanda" membuka daftar tanda buku itu (diurutkan menurut urutan bab lalu posisi), menekan satu tanda melompat ke tempat itu, dan tiap tanda bisa dihapus. Kalau belum ada tanda, tampilkan "Belum ada tanda halaman".
- [ ] Menandai posisi yang hampir sama dengan tanda yang sudah ada (bab yang sama dan posisi sangat berdekatan) tidak boleh membuat tanda ganda. Kalau sudah bertanda, tombol berubah jadi "Hapus tanda".
- [ ] Kalau posisi tersimpan atau tanda menunjuk bab yang sudah tidak ada (file berubah), lompat ke bab terakhir yang ada dan jangan crash.
- [ ] Kalau file EPUB tidak bisa dibuka (hilang, rusak, atau berpassword/terkunci), tampilkan pesan jelas dan kembali ke Rak.
- [ ] Tombol kembali membawa user ke Rak.

## Fitur / hasil yang diinginkan
- Satu buku EPUB bisa dibaca dari awal sampai akhir, bab demi bab.
- Tutup app total, buka lagi, tap buku: langsung lanjut di tempat terakhir.
- Ukuran huruf dan tema bisa diatur, dan pilihannya diingat.
- Tanda halaman EPUB berfungsi seperti di PDF, dan tanda tiap buku terpisah.
- Tidak ada pencarian kata, highlight, daftar isi, atau pilihan jenis huruf di langkah ini.
- Prioritas utama: stabil dan data tidak hilang.

## Acuan UI/UX
- Belum ada, pakai tampilan polos: teks buku memenuhi layar, tombol teks biasa untuk bab, ukuran huruf, ganti tema, tandai halaman, dan daftar tanda. Tanpa warna selain hitam dan putih untuk tema, tanpa desain. Jangan mengarang desain sendiri.
- Beri nama jelas pada elemen tampilan (contoh: `layar-baca-epub`, `teks-bab`, `tombol-bab-sebelumnya`, `tombol-bab-berikutnya`, `teks-nomor-bab`, `tombol-huruf-kecil`, `tombol-huruf-besar`, `tombol-tandai-halaman-epub`, `tombol-daftar-tanda-epub`, `teks-persen-progres`).

## Aturan khusus langkah ini
- Struktur kode: layar dan logika baca EPUB di folder `epub/` (file baru), logika ukuran huruf dan tema di `pengaturan/`, tabel dan akses data di `data/`. Fitur baru = file baru. Logika dipisah dari tampilan. Tampilan polos yang sudah ada di `baca/` dan `rak/` hanya memanggil fungsi dari folder baru.
- Cara membaca EPUB (rekomendasi AI, belum disetujui user secara khusus): baca file EPUB sendiri (berkas ZIP berisi daftar bab) dan tampilkan bab memakai komponen tampilan web bawaan Android (`WebView`) dengan ukuran huruf dan warna diatur lewat CSS yang disisipkan. Pilih cara paling ringan dan sederhana; hindari library besar kecuali benar-benar perlu. Sebutkan cara yang dipilih dan alasannya di laporan akhir supaya user bisa menggantinya.
- Isi buku tidak boleh menjalankan skrip (JavaScript dinonaktifkan untuk isi buku) dan tidak boleh mengakses internet atau file lain di HP. App tetap bisa dipakai penuh tanpa internet.
- Pembacaan file dan pemuatan bab berjalan di luar thread utama supaya layar tidak macet. Penyimpanan ke database juga di luar thread utama.
- HP uji: RAM kecil (3 GB). Muat satu bab pada satu waktu dan bebaskan memori bab sebelumnya. Kalau satu bab sangat panjang atau banyak gambar, app tidak boleh macet atau crash.
- Jangan mengubah cara kerja PDF (layar baca, progres, tanda halaman, tema, zoom, ketuk sisi layar), kecuali bagian kecil yang memang perlu disambung (mis. pilihan tema dipakai bersama).
- Jangan menyalin, memindahkan, atau mengubah file buku user.
- Jangan mengubah folder `.github/` tanpa persetujuan user.
- Penamaan: PascalCase untuk file dan class, camelCase untuk fungsi dan variabel. Kode berbahasa Inggris, teks yang dilihat pengguna berbahasa Indonesia.
- Jangan menambah fitur di luar daftar tugas ini.

## Selesai kalau
- Menekan buku EPUB di Rak membuka bab pertama, dan buku bisa dibaca sampai bab terakhir lewat gulir dan tombol bab.
- Tutup app total, buka lagi, tap buku EPUB: langsung di bab dan posisi terakhir. Persen di Rak sesuai posisi, dan buku yang belum dibuka tidak menampilkan persen.
- Mengubah ukuran huruf langsung mengubah teks, posisi baca tidak lompat jauh, dan pilihannya masih ada setelah app ditutup lalu dibuka lagi.
- Ganti tema mengubah latar dan teks ke gelap atau terang, gambar tidak terbalik warnanya, dan pilihan tema sama dengan di PDF.
- Menandai halaman lalu membuka daftar tanda: tanda itu muncul, menekannya melompat ke tempat yang benar, menghapusnya benar-benar menghilangkannya, dan tanda masih ada setelah app ditutup lalu dibuka lagi.
- File EPUB yang hilang, rusak, atau terkunci menampilkan pesan dan kembali ke Rak tanpa crash.
- Update dari versi sebelumnya tidak menghapus data (daftar buku, progres PDF, tanda halaman PDF, tema) dan tidak crash.
- Buku PDF tetap berjalan normal seperti sebelumnya.
