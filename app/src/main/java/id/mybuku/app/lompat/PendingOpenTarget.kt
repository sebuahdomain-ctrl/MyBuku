package id.mybuku.app.lompat

/**
 * Holds one open target for one book until the reader takes it.
 * The target is handed out once; a later open of the same book uses saved progress again.
 */
class PendingOpenTarget {
    private var bookId: Long? = null
    private var target: ReaderOpenTarget? = null

    /** Sets the target for the next opening of [forBookId]. Pass null to open from saved progress. */
    fun set(forBookId: Long, newTarget: ReaderOpenTarget?) {
        bookId = if (newTarget == null) null else forBookId
        target = newTarget
    }

    /** Returns the target if it belongs to [forBookId], and clears it either way. */
    fun take(forBookId: Long): ReaderOpenTarget? {
        val result = if (bookId == forBookId) target else null
        bookId = null
        target = null
        return result
    }
}
