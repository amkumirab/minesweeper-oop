package minesweeper.model.cell;

import minesweeper.exceptions.CellAlreadyRevealedException;
import minesweeper.interfaces.Flaggable;
import minesweeper.interfaces.Revealable;
import minesweeper.model.Board;
import minesweeper.model.Board.CellAccess;
import minesweeper.model.Board.CellRevealOutcome;
import minesweeper.model.Player;
import java.util.Objects;

/**
 * Abstract base class for every cell on the board.
 *
 * OOP concepts demonstrated here:
 *  - Encapsulation  : only the owning board may open an installed cell
 *  - Abstraction    : the common reveal algorithm delegates effects to onReveal()
 *  - Inheritance    : NormalCell / MineCell / TrapCell / BonusCell all extend this class
 *  - Multityping    : implements both Revealable and Flaggable
 *  - String conversion: toString() provides a text representation for display
 */
public abstract class Cell implements Revealable, Flaggable {

    // ── encapsulated state ───────────────────────────────────────────────────
    private final int     row;
    private final int     col;
    private       boolean revealed;
    private       boolean flagged;
    private       CellAccess owner;

    // ── constructor ──────────────────────────────────────────────────────────
    protected Cell(int row, int col) {
        this.row      = row;
        this.col      = col;
        this.revealed = false;
        this.flagged  = false;
    }

    // ── Revealable ───────────────────────────────────────────────────────────

    /**
     * Opens a detached cell without effects. Installed cells must use their board.
     */
    @Override
    public final void reveal() {
        requireUnplaced();
        if (revealed) {
            throw new CellAlreadyRevealedException(row, col);
        }
        openWithoutEffect();
    }

    /**
     * Template method: protects revealed and flagged cells, then applies
     * the subclass's effect exactly once. The board tracks the returned outcome.
     */
    public final CellRevealOutcome reveal(Player player, Board<? extends Cell> board) {
        requireUnplaced();
        return revealWithEffect(player, board);
    }

    /** Board entry point; callers cannot obtain or create an ownership key. */
    public final CellRevealOutcome revealOnBoard(Player player, Board<? extends Cell> board, CellAccess access) {
        requireOwner(access);
        return revealWithEffect(player, board);
    }

    private CellRevealOutcome revealWithEffect(Player player, Board<? extends Cell> board) {
        if (revealed) return CellRevealOutcome.ALREADY_REVEALED;
        if (flagged) return CellRevealOutcome.FLAGGED;
        Objects.requireNonNull(player, "player");
        validateRevealBoard(board);
        openWithoutEffect();
        return onReveal(player, board);
    }

    public final void attachToBoard(CellAccess access) {
        requireUnplaced();
        owner = Objects.requireNonNull(access, "board access");
    }

    public final void detachFromBoard(CellAccess access) {
        requireOwner(access);
        owner = null;
    }

    protected final void requireUnplaced() {
        if (owner != null) throw new IllegalStateException("Use the owning board to change an installed cell.");
    }

    protected final void requireOwner(CellAccess access) {
        if (access == null || owner != access) throw new IllegalStateException("Cell belongs to a different board.");
    }

    /** Checks board requirements without changing state; most cell types need no board. */
    protected void validateRevealBoard(Board<? extends Cell> board) {}

    /**
     * The trusted gameplay extension point, called after validation and opening.
     * Override this hook, not a detached capability, to change a gameplay effect.
     */
    protected abstract CellRevealOutcome onReveal(Player player, Board<? extends Cell> board);

    /** Description used by the engine without knowing the concrete cell class. */
    public String getRevealDescription() { return "Cell revealed."; }

    @Override
    public final boolean isRevealed() { return revealed; }

    /**
     * Opens a detached cell for display without applying effects.
     */
    public final void forceReveal() {
        requireUnplaced();
        openWithoutEffect();
    }

    public final void showOnBoard(CellAccess access) {
        requireOwner(access);
        openWithoutEffect();
    }

    private void openWithoutEffect() {
        this.flagged = false;
        this.revealed = true;
    }

    // ── Flaggable ────────────────────────────────────────────────────────────

    @Override
    public final void flag() {
        if (!revealed) flagged = true;
    }

    @Override
    public final void unflag() { flagged = false; }

    @Override
    public final boolean isFlagged() { return flagged; }

    // ── position ─────────────────────────────────────────────────────────────

    public final int getRow() { return row; }
    public final int getCol() { return col; }

    // ── display ──────────────────────────────────────────────────────────────

    /**
     * Returns the single-character symbol shown when the cell is revealed.
     * Demonstrates <b>overriding polymorphism</b>.
     */
    public abstract String getRevealedSymbol();

    /**
     * Returns the logical type name of this cell (e.g., "MINE", "BONUS").
     */
    public abstract String getType();

    /**
     * Provides the cell's text representation when Java requests string conversion.
     * Hidden cells show "." (or "F" when flagged); revealed cells show their symbol.
     */
    @Override
    public String toString() {
        if (flagged)   return "F";
        if (!revealed) return ".";
        return getRevealedSymbol();
    }
}
