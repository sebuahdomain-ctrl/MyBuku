import type { TransferStep } from './folderMockData';

interface TransferStepListProps {
  steps: TransferStep[];
}

export function TransferStepList({ steps }: TransferStepListProps) {
  return (
    <>
      <h2 className="h2">Pindahkan buku ke sini</h2>
      <div className="cards">
        {steps.map((step) => (
          <div className="mini" key={step.number}>
            <span className="num">{step.number}</span>
            <div>
              <b>{step.title}</b>
              <span>{step.description}</span>
            </div>
          </div>
        ))}
      </div>
    </>
  );
}
