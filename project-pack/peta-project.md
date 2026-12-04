# Peta Project

> Diisi lewat TAHAP 1 sampai 3, diperbarui setiap ada perubahan. Isinya hanya kondisi SEKARANG: yang berubah ditimpa di tempatnya, bukan ditambah sebagai catatan baru. Tidak ada riwayat di sini.

## Posisi terakhir
- Tahap terakhir yang selesai: TAHAP 4 langkah 7 (tampilan Rak sesuai `ui-ux/rak_v3.html`). Semua langkah yang ada sudah selesai.

## Fitur
- Yang terpenting: buka file EPUB, buka file PDF, rak buku, catat progres baca dan lanjut dari posisi terakhir
- Fitur lain (disetujui user):
  - Tanda halaman (bookmark) dan lompat balik ke tanda itu
  - Highlight teks (khusus EPUB)
  - Cari kata di dalam buku (khusus EPUB)
  - Layar tetap menyala saat membaca (PDF dan EPUB), bisa dimatikan di pengaturan
  - Statistik bulanan: total waktu, hari membaca, rata-rata per hari, grafik per hari, pindah antar bulan
  - Tema terang/gelap dan ukuran huruf
  - Zoom di layar baca PDF: cubit dua jari untuk zoom in dan zoom out, halaman dirender ulang supaya tetap tajam saat di-zoom, halaman yang diperbesar bisa digeser ke segala arah, batas zoom 1x sampai 4x (diserahkan user ke rekomendasi AI), level zoom diingat per buku setelah app ditutup
  - Pindah halaman dengan mengetuk sisi kanan dan kiri layar baca
  - Rak berdasarkan status: sedang dibaca, mau dibaca, selesai
  - Statistik baca: total waktu baca per hari dan per minggu, jumlah buku selesai, streak hari berturut-turut, persentase progres tiap buku, grafik waktu baca 7 hari terakhir
  - Tambah buku: pilih satu folder untuk dipindai otomatis, dan tambah buku satuan dari mana saja (file asli tetap di tempatnya)
  - Ekspor dan impor data (rak, tanda, highlight, progres, statistik) secara manual

## Tampilan
- Status mockup: 3 dari 6 halaman sudah ada di `ui-ux/`: `rak_v3.html` (acuan Rak terbaru; `rak.html` dan `rak_v2.html` adalah versi sebelumnya dan tidak diubah) dan `baca.html` (acuan layar baca, dari file user berjudul "Baca Opsi A"; file ini belum punya tautan ke halaman lain). Isinya: kisi dua kolom dengan sampul berbentuk 2:3 (buku tanpa gambar sampul memakai sampul warna polos), kartu "Lanjutkan" hanya di tab Semua, lima tab (Semua, Membaca, Antrean, Ditandai, Selesai) tanpa angka di sampingnya (jumlah buku atau tanda tampil sebagai satu baris kecil di atas daftar), tab berpindah dengan animasi geser dan bisa digeser dengan jari, ikon cari yang melebar halus jadi kolom cari dan menyaring judul, menu ubah status (muncul dan tertutup dengan animasi; memilih status memindahkan buku antar tab), atribut kartu buku (nama penulis, bar progres tipis di sampul, keterangan terakhir dibaca, label EPUB/PDF, persen), kedalaman lewat bayangan berlapis, efek punggung buku, dan menu bawah berbentuk pil mengambang, tombol mockup Kosong/Terisi/Ada buku hilang dan Terang/Gelap, dalam bingkai Android. Tab Ditandai di rak_v3 belum menampilkan highlight (belum diperbarui di mockup). `cadangan-data.html` (acuan Cadangan data, dari opsi B yang dipilih user: tab Ekspor dan Impor yang bisa digeser seperti halaman PDF, dialog konfirmasi impor di tengah layar, hasil berhasil dan gagal, dan kartu konfirmasi yang hilang sendiri setelah 5 detik atau digeser ke kiri/kanan). 3 halaman lain menunggu mockup dari user (halaman selain Rak masih memakai tampilan polos; Rak sudah memakai tampilan rak_v3)
- Palet warna (dipilih user): Gambut Terang, latar #F4E6D3, kartu #E8D2B6, aksen #C65A12, teks #3A2415, redup #85674D. Mode gelap (disetujui user): palet Gambut Pekat, latar #1C120B, kartu #2A1B11, aksen #E2711D, teks #F3E3D0, redup #A58B72
- Daftar halaman (6, disetujui user; semua buku EPUB dan PDF campur dalam satu rak, tiap buku diberi label kecil "EPUB" atau "PDF"):
  1. `rak_v3.html`: halaman utama, lima tab (Semua, Membaca, Antrean, Ditandai, Selesai), progres tiap buku, menu ubah status. Tab Ditandai berisi tanda halaman dan highlight dari semua buku (ketuk untuk membuka di layar baca; highlight diberi label kecil ★). Tertaut ke: baca, tambah-buku, statistik, cadangan-data.
  2. `baca.html`: satu layar baca untuk PDF dan EPUB (indikator zoom, tombol tambah tanda, tombol cari, menu Highlight / Hapus highlight, panel cari dengan "Mencari..." dan "Kata tidak ditemukan"). Tertaut ke: rak, pengaturan-baca.
  3. `pengaturan-baca.html`: tema terang/gelap, ukuran huruf, pilihan "Layar tetap menyala saat membaca". Tertaut ke: baca.
  4. `tambah-buku.html`: pilih folder, buku satuan, pindai ulang folder, proses dan hasil pemindaian. Tertaut ke: rak.
  5. `statistik.html`: bagian lama ditambah bagian bulanan (nama bulan, total, hari membaca, rata-rata, grafik per hari, tombol bulan sebelumnya/berikutnya). Tertaut ke: rak.
  6. `cadangan-data.html`: ekspor dan impor, dialog konfirmasi impor, hasil berhasil dan gagal. Tertaut ke: rak.
- Tombol khusus mockup (HANYA di mockup, dihapus saat dibuat di aplikasi): ganti tampilan Rak (Kosong / Terisi / Ada buku hilang), ganti tampilan Statistik (Kosong / Berisi), dan Terang / Gelap yang berlaku di semua halaman.
- Perbedaan PDF dan EPUB di layar baca (contoh: tombol cari hanya untuk EPUB) tidak dibuat di mockup; dipikirkan saat dibuat di aplikasi.

## Daftar langkah dan status
> Jumlah dan isi langkah ditetapkan user di TAHAP 3. Kolom Prompt: "ada" kalau `prompting/langkah-N.md` sudah ditulis, "belum" kalau baru satu baris di sini. Status: belum / selesai. Kolom terakhir satu kalimat, kosongkan kalau tidak ada.

| Langkah | Prompt | Status | Hasil / perlu perhatian |
|---------|--------|--------|-------------------------|
| 1: Zoom dan ketuk sisi layar (PDF). Cubit dua jari zoom 1x sampai 4x, halaman tetap tajam dan bisa digeser, zoom diingat per buku, serta pindah halaman dengan mengetuk sisi kanan dan kiri layar | ada | selesai | Zoom 1x-4x dengan render tajam area terlihat, simpan level zoom per buku (Room v4), dan ketuk sepertiga sisi kiri/kanan selesai dibuat (siap diuji via build GitHub). |
| 2: Baca EPUB lengkap. Buka dan baca EPUB, lanjut dari posisi terakhir, ukuran huruf, tema terang/gelap, dan tanda halaman | ada | selesai | Pembaca EPUB (ZIP + WebView offline tanpa JS), progres dan tanda halaman EPUB (Room v5), ukuran huruf DataStore, tema bersama PDF, dan progres di Rak selesai dibuat (siap diuji via build GitHub). |
| 3: Status rak. Kelompokkan buku: sedang dibaca, mau dibaca, selesai | ada | selesai | Tabel status buku (Room v6 dengan migrasi progres lama), pengelompokan tiga tab di Rak dengan jumlah buku, ubah status manual, dan perpindahan otomatis saat dibuka/100% selesai dibuat (siap diuji via build GitHub). |
| 4: Statistik baca. Waktu baca per hari dan per minggu, buku selesai, streak, grafik 7 hari | ada | selesai | Waktu baca dicatat saat layar baca tampil dan app di depan (simpan saat ditutup/ke latar belakang/tiap 30 detik, Room v7), halaman Statistik dengan tombol di Rak, streak (min. 1 menit/hari), grafik batang 7 hari, dan daftar progres buku selesai dibuat (siap diuji via build GitHub). |
| 5: Ekspor dan impor data. Simpan dan pulihkan data app (rak, progres, tanda, statistik) lewat satu file | ada | selesai | Layar Cadangan data (tombol di Rak): ekspor JSON bernomor versi 1 lewat CreateDocument, impor lewat OpenDocument dengan konfirmasi, dicek penuh dulu lalu ditulis dalam satu transaksi; pindai ulang folder memasangkan buku "file tidak ditemukan" ke file bernama dan berjenis sama (hanya kalau cuma satu pasangan). Zoom PDF tidak ikut dan dihapus saat impor (siap diuji via build GitHub). |
| 6: Layar tetap menyala, statistik bulanan, highlight EPUB, dan cari kata EPUB. Dikerjakan berurutan A sampai D dalam satu langkah | ada | selesai | Layar tetap menyala (DataStore, bawaan hidup), statistik bulanan (tanpa tabel baru), highlight EPUB kuning (Room v8 + JS lokal offline + cadangan versiFormat 2), dan cari kata EPUB (maks. 100 hasil di luar thread utama + tanda sementara) selesai dibuat (siap diuji via build GitHub). |
| 7: Tampilan Rak sesuai `ui-ux/rak_v3.html`. Lima tab geser (Semua, Membaca, Antrean, Ditandai, Selesai), kartu Lanjutkan, kisi sampul polos, cari judul, menu ubah status, menu bawah pil, tab Ditandai (tanda halaman dan highlight) | belum | selesai | Hanya kode tampilan (tanpa perubahan database); tema mengikuti tema pembaca; font memakai serif dan monospace bawaan (Newsreader dan IBM Plex Mono belum dipasang); tanpa gambar sampul asli dan tanpa nama penulis; ketuk di tab Ditandai hanya membuka buku (belum lompat ke posisi); Pilih folder, Tambah buku satuan, dan Pindai ulang ada di menu bawah ikon Tambah buku (belum diuji lewat build GitHub). |

## Belum ditentukan (di-skip user)
> Hal yang dilewati user. AI tidak mengisinya. Diputuskan user kapan siap (dengan memanggil tahap yang terkait). Hapus item dari daftar ini kalau sudah diputuskan.
- Tidak ada
