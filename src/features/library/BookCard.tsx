import type { LibraryBook } from '../../types/book';

interface BookCardProps {
  book: LibraryBook;
}

export function BookCard({ book }: BookCardProps) {
  return (
    <article className="lib-item">
      <div className="lib-cover lib-cover-sm" style={{ background: book.coverColor }} />
      <div className="lib-item-meta">
        <div className="lib-item-title">{book.title}</div>
        <div className="lib-item-author">{book.author}</div>
        <div className="lib-bar lib-item-bar">
          <i style={{ width: `${book.progress}%` }} />
        </div>
      </div>
      <span className="lib-badge">{book.format}</span>
    </article>
  );
}
