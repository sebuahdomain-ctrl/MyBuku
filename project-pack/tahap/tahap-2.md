# TAHAP 2: Tampilan / mockup

Tujuan: daftar halaman disepakati dan semua mockup HTML ada di `ui-ux/`. Mockup adalah rancangan tampilan dan alur, BUKAN kode front-end yang berjalan.
Syarat: TAHAP 1 sudah siap (fitur sudah ada di `peta-project.md`). Kalau belum, kasih tahu user, lalu ikuti keputusannya.

## Aturan tahap ini
- Mockup dibuat oleh USER dan ditaruh di `ui-ux/`. AI mengusulkan halaman apa saja yang perlu, lalu memeriksa hasilnya.
- AI hanya membuat file mockup kalau user secara eksplisit memintanya untuk halaman tertentu. Aturannya: satu file HTML mandiri per halaman, nama huruf kecil (contoh: `beranda.html`), tertaut antar halaman lewat tautan relatif, tanpa logika sungguhan, isi contoh secukupnya.
- Hanya urus halaman yang disetujui user. Jangan menambah halaman sendiri.
- Aturan bertanya dan rangkuman ada di `mulai-dari-sini.md`.

## Alur pertama kali
1. Rencanakan halaman yang diperlukan berdasarkan fitur di `peta-project.md`.
2. Usulkan daftar halaman sebagai daftar bernomor: nama file, fungsi satu kalimat, dan tertaut ke halaman mana. Sebutkan jumlahnya. Beri ★ pada yang wajib. User menjawab nomor atau menyesuaikan, termasuk usulannya sendiri.
3. Rangkuman ✅/❌/❓. Tunggu user setuju.
4. Tulis daftar halaman yang disetujui di bagian Tampilan `peta-project.md` (status: menunggu mockup dari user). Berhenti dan minta user menaruh mockup di `ui-ux/`, lalu memanggil "TAHAP 2" lagi.
5. Saat user bilang mockup sudah ditaruh: periksa isi `ui-ux/`.
   - Semua halaman di daftar ada? Beri tahu yang kurang atau berlebih.
   - Tautan antar halaman nyambung? Beri tahu yang putus. Jangan ubah sendiri.
6. Kalau sudah lengkap dan user puas: perbarui bagian Tampilan di `peta-project.md` (status sudah ada, daftar file acuan), timpa "Posisi terakhir": Tahap 2 selesai. Berhenti dan kabari user ia tinggal bilang "TAHAP 3". Kalau langkah sudah pernah ditulis di TAHAP 3 dengan tampilan polos, sarankan user memanggil "TAHAP 3" untuk menambah langkah "sambungkan ke mockup".

## Kalau tahap ini diulang untuk mengubah mockup
- Kalau instruksi user jelas (contoh: "TAHAP 2: halaman keranjang diganti"), buka HANYA halaman itu. Perubahan kecil langsung dikerjakan atau diperiksa tanpa rangkuman panjang.
- Kalau perubahan meluas ke halaman lain atau ke fitur, buat rangkuman dulu dan tunggu setuju.
- Terapkan aturan "Kalau tahap yang diulang berdampak ke hal lain" di `mulai-dari-sini.md`, terutama kalau ada langkah yang acuan UI-nya berubah.
- Perbarui bagian Tampilan di `peta-project.md` kalau daftar halaman berubah.
