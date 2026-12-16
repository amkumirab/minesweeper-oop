package minesweeper.model.cell;

import java.util.Objects;

import minesweeper.interfaces.Rewardable;
import minesweeper.model.Board;
import minesweeper.model.Board.CellRevealOutcome;
import minesweeper.model.BonusType;
import minesweeper.model.Player;

/**
 * A cell that hides a reward.  Revealing it benefits the player.
 *
 * Inheritance  : extends Cell.
 * Subtyping    : implements Rewardable (multityping).
 * Polymorphism : the onReveal() override grants the reward and returns the bonus outcome.
 * Configuration: a shared BonusType enum value determines which reward to grant.
 */
public class BonusCell extends Cell implements Rewardable {

    private final BonusType bonusType;
    private       boolean   collected;

    // ── constructor ──────────────────────────────────────────────────────────

    public BonusCell(int row, int col, BonusType bonusType) {
        super(row, col);
        this.bonusType = Objects.requireNonNull(bonusType, "bonusType");
        this.collected = false;
    }

    // ── getters ──────────────────────────────────────────────────────────────

    public BonusType getBonusType()  { return bonusType; }
    public boolean   isCollected()   { return collected;  }

    // ── Cell hook ────────────────────────────────────────────────────────────

    @Override
    protected final void validateRevealBoard(Board<? extends Cell> board) {
        if (bonusType == BonusType.REVEAL_SAFE_CELLS) Objects.requireNonNull(board, "board");
    }

    @Override
    protected CellRevealOutcome onReveal(Player player, Board<? extends Cell> board) {
        collect(player, board);
        return CellRevealOutcome.BONUS;
    }

    @Override
    public String getRevealDescription() { return getRewardDescription(); }

    // ── Rewardable ───────────────────────────────────────────────────────────

    /**
     * Applies a detached bonus once without opening it. The spent cell cannot be installed.
     * A player is required; only a safe-reveal bonus also requires a board.
     */
    @Override
    public void applyReward(Player player, Board<? extends Cell> board) {
        requireUnplaced();
        collect(player, board);
    }

    private void collect(Player player, Board<? extends Cell> board) {
        Objects.requireNonNull(player, "player");
        validateRevealBoard(board);
        if (collected) return;
        collected = true;

        switch (bonusType) {
            case EXTRA_LIFE       -> player.gainLife();
            case REVEAL_SAFE_CELLS -> board.revealRandomSafeCells(3, player);
            case UNDO_LAST_MOVE    -> player.setUndoAvailable(true);
        }

        player.addScore(bonusType.getScoreValue());
    }

    @Override
    public String getRewardDescription() {
        return bonusType.getDisplayName() + " — " + bonusType.getDescription();
    }

    // ── display ──────────────────────────────────────────────────────────────

    @Override
    public String getRevealedSymbol() { return "B"; }

    @Override
    public String getType() { return "BONUS"; }
}
