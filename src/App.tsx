import { useState } from 'react';
import { BottomNav } from './components/BottomNav';
import { Bookmark } from './pages/Bookmark';
import { Folder } from './pages/Folder';
import { Perpustakaan } from './pages/Perpustakaan';
import type { TabId } from './types/navigation';

export function App() {
  const [activeTab, setActiveTab] = useState<TabId>('perpustakaan');

  const renderPage = () => {
    switch (activeTab) {
      case 'perpustakaan':
        return <Perpustakaan />;
      case 'bookmark':
        return <Bookmark />;
      case 'folder':
      default:
        return <Folder />;
    }
  };

  return (
    <div className="screen">
      <main className="scroll">{renderPage()}</main>
      <BottomNav activeTab={activeTab} onSelectTab={setActiveTab} />
    </div>
  );
}

export default App;
