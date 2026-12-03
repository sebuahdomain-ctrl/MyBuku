# TAHAP 4: Eksekusi satu langkah

Tujuan: mengerjakan satu langkah yang disebut user (contoh: "TAHAP 4 langkah 3").

## Alur
1. Cek bagian "Belum ditentukan" di `peta-project.md`. Kalau ada hal di sana yang dibutuhkan langkah ini, JANGAN mengarang: beri saran prioritas (aturan di `mulai-dari-sini.md`) dan tunggu keputusan user.
2. Buka HANYA file langkah yang disebut user (contoh: "langkah 3" -> `prompting/langkah-3.md`).
   - Kalau file langkah itu belum ada (di peta kolom Prompt "belum"), kasih tahu user bahwa langkah itu perlu ditulis dulu lewat "TAHAP 3". Jangan mengarang isinya.
3. Buka `ui-ux/` hanya jika file langkah itu memintanya. Ikuti mockup, jangan mengarang desain. Kalau acuannya "belum ada, pakai tampilan polos", buat kerangka minimal tanpa warna dan tanpa desain (aturan di `tahap/tahap-3.md` bagian "Kalau belum ada mockup"; buka bagian itu saja kalau perlu).
4. Kerjakan semua tugas di file langkah itu.
5. Perbarui baris langkah itu di tabel `peta-project.md` (status "selesai" dan satu kalimat hasil). Timpa "Posisi terakhir". Ringkasan tidak disentuh kecuali ada yang berubah di sana.
6. Berhenti. Jangan lanjut ke langkah berikutnya sebelum user menyebutnya.

## Bug atau error
- Kalau user melaporkan bug atau error dari sebuah langkah, perbaiki LANGSUNG di langkah itu. Jangan membuat langkah baru untuk bug.
- Buka hanya file kode yang terkait bug itu.
- Selama bug belum beres, tulis singkat di kolom "perlu perhatian" langkah itu di `peta-project.md`. Kosongkan kalau sudah beres.
- Kalau user memberi pesan error, perbaiki berdasarkan pesan itu. Kalau penyebabnya tidak jelas, tanya user (aturan bertanya ada di `mulai-dari-sini.md`).

## Catatan
- Kalau langkah sebelumnya belum berstatus selesai, kasih tahu singkat, lalu ikuti keputusan user.
- Kalau ada yang tidak jelas, tanya user.
- Kalau semua langkah yang file-nya ada sudah selesai dan masih ada langkah satu-baris di peta, sarankan user memanggil "TAHAP 3" untuk menulis batch berikutnya.
