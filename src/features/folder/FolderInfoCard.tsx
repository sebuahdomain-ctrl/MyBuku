import type { FolderSummary } from './folderMockData';

interface FolderInfoCardProps {
  summary: FolderSummary;
}

export function FolderInfoCard({ summary }: FolderInfoCardProps) {
  return (
    <div className="big">
      <div className="big-top">
        <span className="ico" aria-hidden="true">
          <svg
            width="24"
            height="24"
            viewBox="0 0 24 24"
            fill="none"
            stroke="#F5E6D0"
            strokeWidth="1.8"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" />
          </svg>
        </span>
        <span className="chip">{summary.storageLabel}</span>
      </div>

      <div>
        <span className="lbl">Folder utama</span>
        <strong className="path">{summary.path}</strong>
      </div>

      <div className="stats">
        {summary.stats.map((item) => (
          <div key={item.label}>
            <strong>{item.value}</strong>
            <span>{item.label}</span>
          </div>
        ))}
      </div>
    </div>
  );
}
