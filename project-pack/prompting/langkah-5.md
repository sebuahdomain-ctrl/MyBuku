# Langkah 5: Ekspor dan impor data

## Konteks
MyBuku (app Android, Kotlin + Jetpack Compose, offline) menyimpan semua data di HP: daftar buku di Rak beserta statusnya, progres baca, tanda halaman, dan statistik baca. Kalau app dihapus atau HP diganti, data itu hilang. Langkah ini menambah backup manual: ekspor semua data ke satu file, dan impor dari file itu untuk memulihkannya. File buku sendiri TIDAK ikut karena buku memang tetap di tempat aslinya.

## Tugas
- [ ] Buka dulu kode penyimpanan data yang sudah ada (tabel buku, status, progres PDF dan EPUB, tanda halaman PDF dan EPUB, dan statistik). Pakai ulang akses data yang sudah ada, tanpa mengubah cara kerjanya.
- [ ] Buat satu layar atau dialog "Cadangan data" yang dibuka dari Rak lewat tombol, berisi dua tombol: "Ekspor data" dan "Impor data".
- [ ] Ekspor: user memilih tempat dan nama file lewat pemilih file bawaan Android (`CreateDocument`). Nama usulan berisi tanggal (contoh: `mybuku-cadangan-2026-12-02.json`). Isi file berupa teks JSON yang berisi: daftar buku (alamat file, nama tampilan, jenis, tanggal ditambahkan, status rak), progres PDF dan EPUB, tanda halaman PDF dan EPUB, dan waktu baca per hari.
- [ ] Beri nomor versi format di dalam file (contoh: `"versiFormat": 1`) supaya data baru, seperti highlight, bisa ditambahkan di versi berikutnya tanpa merusak file lama.
- [ ] Impor: user memilih file lewat pemilih file bawaan Android (`OpenDocument`). Sebelum menimpa, tampilkan konfirmasi "Data yang ada sekarang akan diganti dengan data dari file. Lanjutkan?" dengan tombol Lanjut dan Batal.
- [ ] Impor memakai prinsip semua atau tidak sama sekali: seluruh perubahan dijalankan dalam satu transaksi. Kalau file rusak, bukan file cadangan MyBuku, atau versi formatnya lebih baru dari yang dikenal app, tampilkan pesan jelas dan data yang ada TIDAK berubah.
- [ ] Setelah impor berhasil, tampilkan pesan "Data berhasil dipulihkan" beserta jumlah buku yang dipulihkan, lalu kembali ke Rak yang sudah terisi.
- [ ] Alamat file buku di HP baru berbeda dan izin aksesnya tidak ikut. Buku hasil impor yang filenya tidak bisa dibuka ditandai "file tidak ditemukan" (seperti yang sudah ada), tanpa crash dan tanpa menghapus datanya.
- [ ] Sambungkan kembali buku ke filenya: saat user memilih folder dan menjalankan "Pindai ulang folder", file yang nama dan jenisnya sama dengan buku yang sudah ada di data (berstatus "file tidak ditemukan") dipasangkan ke buku itu dengan memperbarui alamat filenya, sehingga progres, tanda, dan statusnya kembali terhubung. Jangan membuat buku ganda. Kalau ada dua file dengan nama dan jenis sama, jangan dipasangkan otomatis dan biarkan sebagai buku baru.
- [ ] Beri tahu user di layar cadangan, dalam satu kalimat pendek, bahwa setelah impor di HP baru ia perlu menyalin folder buku dan memilih folder buku di Rak lalu "Pindai ulang folder".

## Fitur / hasil yang diinginkan
- Satu file berisi semua data bacaan user, bisa disimpan di mana saja dan dipindah ke HP lain.
- Impor memulihkan Rak, status, progres, tanda halaman, dan statistik seperti semula.
- File buku tidak disalin dan tidak ikut dalam file cadangan.
- Pengaturan tampilan (tema, ukuran huruf) dan level zoom tidak ikut di langkah ini.
- Tidak ada backup otomatis, backup ke internet, atau penjadwalan. Semuanya manual.
- Prioritas utama: data tidak boleh rusak atau hilang karena impor yang gagal.

## Acuan UI/UX
- Belum ada, pakai tampilan polos: satu layar atau dialog dengan dua tombol teks dan pesan teks. Tanpa warna dan tanpa desain. Jangan mengarang desain sendiri.
- Beri nama jelas pada elemen tampilan (contoh: `tombol-cadangan-data`, `tombol-ekspor-data`, `tombol-impor-data`, `dialog-konfirmasi-impor`, `teks-hasil-cadangan`, `teks-pesan-error`).

## Aturan khusus langkah ini
- Struktur kode: logika ekspor dan impor di folder `cadangan/` (file baru), tampilan di `rak/` atau `cadangan/`, akses data di `data/`. Fitur baru = file baru. Logika dipisah dari tampilan.
- Penamaan: PascalCase untuk file dan class, camelCase untuk fungsi dan variabel. Kode berbahasa Inggris, teks yang dilihat pengguna berbahasa Indonesia.
- Ekspor dan impor berjalan di luar thread utama supaya layar tidak macet, dengan tampilan "sedang memproses" sederhana.
- File cadangan hanya berisi teks (JSON). Tidak boleh berisi isi buku atau gambar.
- HP uji: RAM kecil (3 GB). Tulis dan baca file cadangan secara bertahap (jangan memuat semuanya sekaligus kalau data banyak) dan jaga kode ringan.
- Format file cadangan adalah rekomendasi AI (JSON dengan nomor versi). Sebut di laporan akhir, bersama aturan "impor menimpa data yang ada" dan cara pemasangan ulang buku lewat nama dan jenis file, supaya user bisa mengganti kalau mau.
- Jangan mengubah cara kerja fitur yang sudah ada, kecuali bagian pindai ulang yang perlu menyambungkan buku hasil impor.
- Jangan menyalin, memindahkan, atau mengubah file buku user.
- Jangan mengubah folder `.github/` tanpa persetujuan user.
- Jangan menambah fitur di luar daftar tugas ini.

## Selesai kalau
- Menekan "Ekspor data" dan memilih tempat menghasilkan satu file JSON yang bisa dibuka sebagai teks dan berisi data bacaan.
- Hapus semua data (atau pasang di HP lain), impor file tadi: Rak, status, progres, tanda halaman, dan statistik kembali seperti sebelum diekspor.
- Setelah buku di HP baru dipilih lewat folder dan "Pindai ulang folder", buku lama tersambung ke filenya dan progres, tanda, serta statusnya tetap ada, tanpa buku ganda.
- Impor file yang rusak atau bukan file cadangan MyBuku menampilkan pesan jelas, tidak crash, dan data yang ada tidak berubah.
- Menekan Batal di konfirmasi tidak mengubah data apa pun.
- Tidak ada file buku yang tersalin atau masuk ke dalam file cadangan.
