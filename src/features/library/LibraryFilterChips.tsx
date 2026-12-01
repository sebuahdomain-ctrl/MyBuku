import type { LibraryFilter } from '../../types/book';

interface LibraryFilterChipsProps {
  activeFilter: LibraryFilter;
  onSelectFilter: (filter: LibraryFilter) => void;
}

const FILTER_OPTIONS: { value: LibraryFilter; label: string }[] = [
  { value: 'all', label: 'Semua Buku' },
  { value: 'PDF', label: 'PDF' },
  { value: 'EPUB', label: 'EPUB' },
];

export function LibraryFilterChips({ activeFilter, onSelectFilter }: LibraryFilterChipsProps) {
  return (
    <div className="lib-chips" role="group" aria-label="Filter format buku">
      {FILTER_OPTIONS.map((option) => (
        <button
          key={option.value}
          type="button"
          className={`lib-chip${activeFilter === option.value ? ' on' : ''}`}
          aria-pressed={activeFilter === option.value}
          onClick={() => onSelectFilter(option.value)}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}
