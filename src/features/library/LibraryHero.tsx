import type { RefObject } from 'react';
import type { LastReadBook } from '../../types/book';
import { LibrarySearchBox } from '../search/LibrarySearchBox';

interface LibraryHeroProps {
  book: LastReadBook;
  heroRef: RefObject<HTMLElement>;
  fullRef: RefObject<HTMLDivElement>;
  stripRef: RefObject<HTMLDivElement>;
  isSearchOpen: boolean;
  searchQuery: string;
  onSearchOpen: () => void;
  onSearchClose: () => void;
  onSearchQueryChange: (value: string) => void;
}

export function LibraryHero({
  book,
  heroRef,
  fullRef,
  stripRef,
  isSearchOpen,
  searchQuery,
  onSearchOpen,
  onSearchClose,
  onSearchQueryChange,
}: LibraryHeroProps) {
  const handleContinueClick = () => {
    // TODO langkah 6
  };

  return (
    <header className="lib-hero" ref={heroRef}>
      <h1 className={`lib-hero-title${isSearchOpen ? ' is-faded' : ''}`}>MyBuku</h1>

      <LibrarySearchBox
        isOpen={isSearchOpen}
        query={searchQuery}
        onOpen={onSearchOpen}
        onClose={onSearchClose}
        onQueryChange={onSearchQueryChange}
      />

      <div className="lib-full" ref={fullRef}>
        <div className="lib-kicker">LANJUT BACA</div>
        <div className="lib-last-row">
          <div className="lib-cover lib-cover-lg" style={{ background: book.coverColor }} />
          <div className="lib-last-meta">
            <div className="lib-last-title">{book.title}</div>
            <div className="lib-last-sub">
              {book.author} · {book.format}
            </div>
            <div className="lib-bar lib-bar-dark">
              <i style={{ width: `${book.progress}%` }} />
            </div>
            <div className="lib-last-progress">
              {book.progress}% · Hal {book.currentPage} dari {book.totalPages}
            </div>
          </div>
        </div>
        <button type="button" className="lib-gold lib-gold-full" onClick={handleContinueClick}>
          Lanjutkan membaca
        </button>
      </div>

      <div className="lib-strip" ref={stripRef}>
        <div className="lib-strip-meta">
          <div className="lib-strip-title">{book.title}</div>
          <div className="lib-strip-sub">
            {book.author} · {book.format}
          </div>
        </div>
        <button type="button" className="lib-gold lib-gold-sm" onClick={handleContinueClick}>
          Lanjutkan
        </button>
      </div>
    </header>
  );
}
