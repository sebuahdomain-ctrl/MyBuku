import type { TabId } from '../types/navigation';
import './BottomNav.css';

interface BottomNavProps {
  activeTab: TabId;
  onSelectTab: (tab: TabId) => void;
}

export function BottomNav({ activeTab, onSelectTab }: BottomNavProps) {
  return (
    <nav className="nav" aria-label="Menu utama">
      <button
        type="button"
        className={`nb${activeTab === 'perpustakaan' ? ' on' : ''}`}
        aria-current={activeTab === 'perpustakaan' ? 'page' : undefined}
        onClick={() => onSelectTab('perpustakaan')}
      >
        <svg
          width="22"
          height="22"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.8"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <path d="M4 4v16M9 4v16M14 5l4 15 3-1-4-15z" />
        </svg>
        <span>Perpustakaan</span>
      </button>

      <button
        type="button"
        className={`nb${activeTab === 'bookmark' ? ' on' : ''}`}
        aria-current={activeTab === 'bookmark' ? 'page' : undefined}
        onClick={() => onSelectTab('bookmark')}
      >
        <svg
          width="22"
          height="22"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.8"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <path d="M6 4h12v17l-6-4-6 4z" />
        </svg>
        <span>Bookmark</span>
      </button>

      <button
        type="button"
        className={`nb${activeTab === 'folder' ? ' on' : ''}`}
        aria-current={activeTab === 'folder' ? 'page' : undefined}
        onClick={() => onSelectTab('folder')}
      >
        <svg
          width="22"
          height="22"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.8"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" />
        </svg>
        <span>Folder</span>
      </button>
    </nav>
  );
}
