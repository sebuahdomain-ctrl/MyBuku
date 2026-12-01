export function FolderActions() {
  const handleRefresh = () => {
    // TODO langkah 9
  };

  const handleChangeFolder = () => {
    // TODO langkah 9
  };

  return (
    <div className="btns">
      <button className="btn dark" type="button" onClick={handleRefresh}>
        Segarkan
      </button>
      <button className="btn" type="button" onClick={handleChangeFolder}>
        Ganti folder
      </button>
    </div>
  );
}
