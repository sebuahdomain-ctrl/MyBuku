# Ringkasan Project

> Diisi lewat TAHAP 1. Berisi arah dan konteks proyek, jarang berubah. Fitur, langkah, dan statusnya ada di `peta-project.md`.

## Tentang proyek
- Nama proyek: MyBuku
- Jenis: app Android, offline, dibuild lewat GitHub
- Tujuan: pembaca pribadi untuk membuka file ebook (EPUB/PDF) yang sudah ada di HP, tanpa internet
- Untuk siapa: pengguna yang punya file EPUB atau PDF sendiri di HP

## Tech stack dan cara membuat
- Perlu data / login: tidak. Front-end saja, tanpa server, login, atau database online. Semua data (buku, rak, progres, statistik) disimpan di HP
- Bahasa / framework: Kotlin + Jetpack Compose (Android native)
- Android minimum: Android 10 ke atas
- Tools dan integrasinya: build APK lewat GitHub

## Aturan kode
- Struktur folder kode: satu fitur, satu folder (contoh: `rak/`, `baca/`, `tanda/`, `progres/`, `statistik/`, `pengaturan/`, dan `data/` untuk penyimpanan di HP). Fitur baru selalu dibuat sebagai file baru, supaya file lama tidak makin panjang
- Gaya penamaan: PascalCase untuk file dan class (contoh: `RakScreen.kt`), camelCase untuk fungsi dan variabel (contoh: `bukaBuku`). Kode memakai bahasa Inggris, teks yang dilihat pengguna memakai bahasa Indonesia
- Hal yang tidak boleh diubah: folder `.github/` (pengaturan build otomatis di GitHub), jangan diubah tanpa persetujuan user

## Catatan penting
- App harus bisa dipakai penuh tanpa internet.
- File buku asli tetap di tempatnya (tidak disalin). Pengguna bisa memilih satu folder untuk dipindai otomatis dan juga menambah buku satuan dari mana saja. Data rak, tanda, highlight, progres, dan statistik disimpan di dalam app.
- Backup data: ekspor dan impor manual (satu file data; file buku tidak ikut).
