export function LibraryEmptyState() {
  const handleRequestPermission = () => {
    // TODO langkah 9
  };

  return (
    <div className="lib-page">
      <header className="lib-hero-empty">
        <h1>MyBuku</h1>
      </header>

      <div className="lib-scroll-empty">
        <section className="lib-empty">
          <svg width="200" height="120" viewBox="0 0 220 140" fill="none" aria-hidden="true">
            <rect
              x="30"
              y="30"
              width="34"
              height="86"
              rx="4"
              stroke="#DAAA63"
              strokeWidth="2"
              strokeDasharray="5 5"
            />
            <rect
              x="72"
              y="14"
              width="38"
              height="102"
              rx="4"
              stroke="#DAAA63"
              strokeWidth="2"
              strokeDasharray="5 5"
            />
            <rect
              x="118"
              y="40"
              width="32"
              height="76"
              rx="4"
              stroke="#DAAA63"
              strokeWidth="2"
              strokeDasharray="5 5"
            />
            <rect
              x="158"
              y="24"
              width="34"
              height="92"
              rx="4"
              stroke="#DAAA63"
              strokeWidth="2"
              strokeDasharray="5 5"
            />
            <rect x="14" y="116" width="192" height="10" rx="5" fill="#EADBC0" />
          </svg>

          <h2>Perpustakaanmu masih kosong</h2>
          <p>
            Izinkan MyBuku membuka penyimpanan HP, supaya buku PDF atau EPUB kamu bisa muncul di
            sini.
          </p>

          <div className="lib-empty-btns">
            <button type="button" className="lib-btn-dark" onClick={handleRequestPermission}>
              Izinkan akses penyimpanan
            </button>
          </div>
        </section>
      </div>
    </div>
  );
}
