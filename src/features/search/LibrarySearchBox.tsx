import { useEffect, useRef, type KeyboardEvent } from 'react';
import './search.css';

interface LibrarySearchBoxProps {
  isOpen: boolean;
  query: string;
  onOpen: () => void;
  onClose: () => void;
  onQueryChange: (value: string) => void;
}

const FOCUS_DELAY_MS = 140;

/**
 * Kolom pencarian di header Perpustakaan yang melebar halus ke kiri saat ikon cari diketuk.
 */
export function LibrarySearchBox({
  isOpen,
  query,
  onOpen,
  onClose,
  onQueryChange,
}: LibrarySearchBoxProps) {
  const inputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (!isOpen) {
      return;
    }

    const timerId = window.setTimeout(() => {
      inputRef.current?.focus();
    }, FOCUS_DELAY_MS);

    return () => {
      window.clearTimeout(timerId);
    };
  }, [isOpen]);

  const handleClose = () => {
    inputRef.current?.blur();
    onClose();
  };

  const handleKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'Escape') {
      handleClose();
    }
  };

  return (
    <div className={`lib-search-box${isOpen ? ' on' : ''}`}>
      <svg
        className="lib-search-icon"
        width="22"
        height="22"
        viewBox="0 0 24 24"
        fill="none"
        strokeWidth="1.8"
        strokeLinecap="round"
        strokeLinejoin="round"
        aria-hidden="true"
      >
        <circle cx="11" cy="11" r="6" />
        <path d="M20 20l-4-4" />
      </svg>

      <input
        ref={inputRef}
        type="search"
        className="lib-search-input"
        placeholder="Cari judul buku"
        aria-label="Cari buku"
        value={query}
        tabIndex={isOpen ? 0 : -1}
        onChange={(event) => onQueryChange(event.target.value)}
        onKeyDown={handleKeyDown}
      />

      <button
        type="button"
        className="lib-search-close"
        aria-label="Tutup pencarian"
        tabIndex={isOpen ? 0 : -1}
        onClick={handleClose}
      >
        <svg
          width="18"
          height="18"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          aria-hidden="true"
        >
          <path d="M6 6l12 12M18 6L6 18" />
        </svg>
      </button>

      <button
        type="button"
        className="lib-search-trigger"
        aria-label="Cari buku"
        aria-hidden={isOpen}
        tabIndex={isOpen ? -1 : 0}
        onClick={onOpen}
      />
    </div>
  );
}
