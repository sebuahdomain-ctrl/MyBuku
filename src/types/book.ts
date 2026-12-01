export type BookFormat = 'PDF' | 'EPUB';

export type LibraryFilter = 'all' | BookFormat;

export interface LibraryBook {
  id: string;
  title: string;
  author: string;
  format: BookFormat;
  progress: number;
  coverColor: string;
}

export interface LastReadBook {
  title: string;
  author: string;
  format: BookFormat;
  progress: number;
  currentPage: number;
  totalPages: number;
  coverColor: string;
}
