import { useRef, useState, type UIEvent } from 'react';
import { BookCard } from '../features/library/BookCard';
import { LibraryEmptyState } from '../features/library/LibraryEmptyState';
import { LibraryFilterChips } from '../features/library/LibraryFilterChips';
import { LibraryHero } from '../features/library/LibraryHero';
import '../features/library/library.css';
import { filterLibraryBooks } from '../features/search/searchBooks';
import type { LibraryFilter } from '../types/book';
import { DUMMY_BOOKS, DUMMY_LAST_READ, USE_EMPTY_LIBRARY_MOCK } from '../utils/dummyData';

const HERO_MAX_HEIGHT = 340;
const HERO_COLLAPSE_DELTA = 176;
const HERO_MAX_RADIUS = 32;

export function Perpustakaan() {
  const [filter, setFilter] = useState<LibraryFilter>('all');
  const [searchQuery, setSearchQuery] = useState('');
  const [isSearchOpen, setIsSearchOpen] = useState(false);
  const heroRef = useRef<HTMLElement>(null);
  const fullRef = useRef<HTMLDivElement>(null);
  const stripRef = useRef<HTMLDivElement>(null);

  const books = USE_EMPTY_LIBRARY_MOCK ? [] : DUMMY_BOOKS;

  if (books.length === 0) {
    return <LibraryEmptyState />;
  }

  const filteredBooks = filterLibraryBooks(books, filter, searchQuery);

  const handleSearchOpen = () => {
    setIsSearchOpen(true);
  };

  const handleSearchClose = () => {
    setIsSearchOpen(false);
    setSearchQuery('');
  };

  const handleScroll = (event: UIEvent<HTMLDivElement>) => {
    const s = event.currentTarget.scrollTop;

    if (heroRef.current) {
      heroRef.current.style.height = `${HERO_MAX_HEIGHT - Math.min(HERO_COLLAPSE_DELTA, s)}px`;
      const radius = Math.round(HERO_MAX_RADIUS * (1 - Math.min(1, s / HERO_COLLAPSE_DELTA)));
      heroRef.current.style.borderRadius = `0 0 ${radius}px ${radius}px`;
    }

    if (fullRef.current) {
      fullRef.current.style.opacity = String(Math.max(0, 1 - s / 110));
      fullRef.current.style.pointerEvents = s > 110 ? 'none' : 'auto';
    }

    if (stripRef.current) {
      stripRef.current.style.opacity = String(Math.min(1, Math.max(0, (s - 90) / 90)));
      stripRef.current.style.pointerEvents = s > 150 ? 'auto' : 'none';
    }
  };

  return (
    <div className="lib-page">
      <div className="lib-scroll" onScroll={handleScroll}>
        <div className="lib-spacer" />
        <div className="lib-body">
          <LibraryFilterChips activeFilter={filter} onSelectFilter={setFilter} />

          <div className="lib-list">
            {filteredBooks.length > 0 ? (
              filteredBooks.map((book) => <BookCard key={book.id} book={book} />)
            ) : (
              <div className="lib-empty-filter">Tidak ada buku yang cocok</div>
            )}
          </div>
        </div>
      </div>

      <LibraryHero
        book={DUMMY_LAST_READ}
        heroRef={heroRef}
        fullRef={fullRef}
        stripRef={stripRef}
        isSearchOpen={isSearchOpen}
        searchQuery={searchQuery}
        onSearchOpen={handleSearchOpen}
        onSearchClose={handleSearchClose}
        onSearchQueryChange={setSearchQuery}
      />
    </div>
  );
}
