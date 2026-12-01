import { FolderActions } from '../features/folder/FolderActions';
import { FolderInfoCard } from '../features/folder/FolderInfoCard';
import { TransferStepList } from '../features/folder/TransferStepList';
import { folderSummaryMock, transferStepsMock } from '../features/folder/folderMockData';
import '../features/folder/folder.css';

export function Folder() {
  return (
    <section className="panel">
      <h1 className="h1">Folder</h1>
      <FolderInfoCard summary={folderSummaryMock} />
      <TransferStepList steps={transferStepsMock} />
      <FolderActions />
    </section>
  );
}
