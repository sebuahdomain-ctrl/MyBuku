export interface FolderStat {
  value: string;
  label: string;
}

export interface TransferStep {
  number: number;
  title: string;
  description: string;
}

export interface FolderSummary {
  storageLabel: string;
  path: string;
  stats: FolderStat[];
}

export const folderSummaryMock: FolderSummary = {
  storageLabel: 'Kartu SD',
  path: '/MyBuku',
  stats: [
    { value: '12', label: 'Buku' },
    { value: '2', label: 'Subfolder' },
    { value: '1,2 GB', label: 'Ukuran' },
  ],
};

export const transferStepsMock: TransferStep[] = [
  {
    number: 1,
    title: 'Buka File Manager',
    description: 'Aplikasi bawaan HP',
  },
  {
    number: 2,
    title: 'Masuk ke MyBuku',
    description: 'Di kartu SD',
  },
  {
    number: 3,
    title: 'Taruh PDF atau EPUB',
    description: 'Lalu ketuk Segarkan',
  },
];
