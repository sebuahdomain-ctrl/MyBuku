# TAHAP 3: Rancang langkah dan tulis prompt langkah

Tujuan: user paham tiap langkah (mau membuat apa, hasilnya seperti apa), lalu prompt langkah ditulis di `prompting/`.
Syarat: TAHAP 1 sudah selesai. TAHAP 2 (tampilan) boleh belum ada; lihat bagian "Kalau belum ada mockup". Kalau TAHAP 1 belum selesai, kasih tahu user, lalu ikuti keputusannya.

## Aturan tahap ini
- DILARANG menulis file apa pun sebelum user setuju di Rangkuman.
- USER yang memutuskan jumlah, urutan, dan nama langkah. AI mengusulkan.
- Cek "Belum ditentukan" di `peta-project.md`. Kalau ada hal di sana yang dibutuhkan langkah, JANGAN mengarang: beri saran prioritas (aturan di `mulai-dari-sini.md`) dan tunggu keputusan user.
- Aturan bertanya dan rangkuman ada di `mulai-dari-sini.md`.

## Aturan ukuran langkah
- Satu langkah = satu hasil yang bisa dites user.
- Kalau tugas satu langkah terlalu banyak, pecah jadi dua langkah. Jelaskan alasan pemecahannya.
- Fitur baru = file baru, supaya file lama tidak kepanjangan.

## Aturan khusus untuk website
- Kalau jenis proyek adalah website, mockup HTML di `ui-ux/` boleh dipakai langsung sebagai dasar tampilan.
- Langkah tampilan = pindahkan mockup apa adanya ke struktur proyek, dengan CSS dan JS dipisah ke file bersama (sesuai aturan kode di `ringkasan-project.md`). Desainnya tidak diubah.
- Langkah-langkah lainnya fokus ke logika (tombol berfungsi, data, login, dan seterusnya).
- Untuk jenis proyek lain (contoh: app Android), aturan ini tidak berlaku.

## Kalau belum ada mockup
- Langkah logika tetap boleh dirancang dan dikerjakan lebih dulu. Di file langkah, bagian Acuan UI/UX diisi: "belum ada, pakai tampilan polos".
- Tampilan polos = kerangka minimal untuk menguji logika (tombol, kotak, atau area seadanya), tanpa warna dan tanpa desain. AI TIDAK boleh mengarang desain sendiri.
- Kode logika dipisah dari kode tampilan. Elemen tampilan diberi nama jelas (contoh: `tombol-zoom-masuk`) supaya mudah disambung ke mockup nanti.
- Kalau mockup menyusul (user memanggil "TAHAP 2"), tambahkan satu langkah baru di akhir: "sambungkan ke mockup" (tampilan polos diganti mockup, logika dihubungkan lewat nama-nama tadi). Langkah itu ditulis lewat TAHAP 3 lagi.
- Beri tahu user risikonya: kalau mockup nanti jauh beda dari tampilan polos, bagian logika yang terkait posisi atau ukuran mungkin perlu disesuaikan.

## Cara menjelaskan langkah ke user
Untuk SETIAP langkah yang diusulkan, tulis dengan bahasa paling sederhana:
- **Mau membuat apa:** satu sampai dua kalimat pendek.
- **Hasilnya seperti apa:** apa yang bisa user lihat atau coba setelah langkah selesai.
- **Kenapa urutannya di situ:** satu kalimat.
Tujuannya user benar-benar paham, bukan sekadar setuju. Hindari istilah teknis; kalau terpaksa, beri analogi singkat.

## Batas per sesi
- Kalau total langkah 5 atau kurang: tulis semua file langkah sekarang.
- Kalau total langkah LEBIH dari 5: AI WAJIB mengusulkan menulis file untuk 3 langkah dulu. Satu sesi TAHAP 3 hanya menulis 3 langkah.
- Langkah sisanya hanya masuk `peta-project.md` sebagai SATU BARIS sederhana (judul + satu kalimat tujuan, contoh: "Langkah 11: buat halaman laporan penjualan"). File `langkah-N.md`-nya belum ditulis.

## Alur
1. Baca `ringkasan-project.md` dan `peta-project.md`. Kalau mockup sudah ada, buka `ui-ux/` hanya untuk melihat nama file mockup yang akan dirujuk.
2. Usulkan daftar langkah dengan penjelasan di atas. Sebutkan jumlah totalnya. Boleh berdiskusi atau minta rekomendasi lain.
3. Kalau total lebih dari 5, usulkan 3 langkah pertama yang ditulis sekarang.
4. Rangkuman ✅/❌/❓. Tunggu user setuju atau koreksi.
5. Rakit (baru boleh menulis file):
   - Isi tabel langkah di `peta-project.md`: semua langkah, kolom Prompt "ada" untuk yang ditulis sekarang dan "belum" untuk sisanya, status "belum".
   - Tulis `prompting/langkah-N.md` HANYA untuk langkah batch ini. Buka `prompting/_format-langkah.md` dan ikuti formatnya. Tiap file lengkap: fitur dan keinginan user ada di dalamnya, dan acuan UI/UX menunjuk file mockup yang sudah ada.
   - Timpa "Posisi terakhir": Tahap 3 selesai (sebut langkah berapa saja yang file-nya sudah ada).
6. Berhenti. Kabari user ia tinggal bilang "TAHAP 4 langkah 1".

## Kalau tahap ini diulang
- Biasanya dipakai setelah batch langkah sebelumnya selesai dikerjakan: tulis file untuk 3 langkah berikutnya (atau sisanya kalau 5 atau kurang), dengan alur yang sama.
- Boleh menyesuaikan baris satu-kalimat langkah yang belum ditulis berdasarkan hasil yang sudah jadi. Perubahan itu masuk rangkuman dulu.
- Langkah yang sudah selesai tidak diubah. Kalau ada yang perlu diperbaiki atau ditambah, buat langkah baru berisi selisihnya.
