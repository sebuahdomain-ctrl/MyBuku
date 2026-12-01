import type { LastReadBook, LibraryBook } from '../types/book';

/**
 * Ubah ke `true` untuk menguji tampilan Perpustakaan keadaan kosong (pertama kali dibuka).
 * Ubah ke `false` untuk menampilkan daftar buku contoh.
 */
export const USE_EMPTY_LIBRARY_MOCK = false;

export const DUMMY_LAST_READ: LastReadBook = {
  title: 'Senja di Kota Tua',
  author: 'Rina Wulandari',
  format: 'EPUB',
  progress: 72,
  currentPage: 230,
  totalPages: 320,
  coverColor: '#2F5D50',
};

export const DUMMY_BOOKS: LibraryBook[] = [
  {
    id: '1',
    title: 'Senja di Kota Tua',
    author: 'Rina Wulandari',
    format: 'EPUB',
    progress: 72,
    coverColor: '#2F5D50',
  },
  {
    id: '2',
    title: 'Catatan Seorang Pengembara',
    author: 'Dimas Pratama',
    format: 'EPUB',
    progress: 35,
    coverColor: '#A8481F',
  },
  {
    id: '3',
    title: 'Dasar-Dasar Aljabar',
    author: 'A. Nugroho',
    format: 'PDF',
    progress: 10,
    coverColor: '#3A5878',
  },
  {
    id: '4',
    title: 'Peta Langit Malam',
    author: 'Sari Anindya',
    format: 'PDF',
    progress: 0,
    coverColor: '#6B3A5B',
  },
  {
    id: '5',
    title: 'Rumah di Ujung Jalan',
    author: 'Lestari Hadi',
    format: 'EPUB',
    progress: 0,
    coverColor: '#7A6A2F',
  },
  {
    id: '6',
    title: 'Algoritma Sederhana',
    author: 'B. Santoso',
    format: 'PDF',
    progress: 48,
    coverColor: '#8A3B3B',
  },
  {
    id: '7',
    title: 'Kumpulan Puisi Hujan',
    author: 'Maya Kusuma',
    format: 'EPUB',
    progress: 90,
    coverColor: '#2F4F4F',
  },
  {
    id: '8',
    title: 'Sejarah Singkat Nusantara',
    author: 'Hendra W.',
    format: 'PDF',
    progress: 5,
    coverColor: '#5B4A8A',
  },
];
