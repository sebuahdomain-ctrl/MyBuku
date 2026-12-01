import type { LibraryBook, LibraryFilter } from '../../types/book';

/**
 * Menyaring daftar buku berdasarkan filter format dan kata kunci judul (tanpa membedakan huruf besar/kecil).
 */
export function filterLibraryBooks(
  books: LibraryBook[],
  filter: LibraryFilter,
  query: string,
): LibraryBook[] {
  const normalizedQuery = query.trim().toLowerCase();

  return books.filter((book) => {
    const matchesFormat = filter === 'all' || book.format === filter;
    if (!matchesFormat) {
      return false;
    }

    if (!normalizedQuery) {
      return true;
    }

    return book.title.toLowerCase().includes(normalizedQuery);
  });
}
