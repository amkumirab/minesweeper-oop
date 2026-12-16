package minesweeper.model.cell;

import java.util.Objects;

import minesweeper.interfaces.Explodable;
import minesweeper.model.Board;
import minesweeper.model.Board.CellRevealOutcome;
import minesweeper.model.Player;
import minesweeper.model.Debuff;

/**
 * A cell that hides a trap.  Unlike a mine, a trap may apply a variety of
 * negative effects rather than always removing a life.
 *
 * Inheritance  : extends Cell.
 * Subtyping    : implements Explodable — shares the "dangerous cell" contract
 *                with MineCell without duplicate code.
 * Polymorphism : the onReveal() override applies a trap effect rather than always taking a life.
 * Extensibility: TrapEffect keeps the supported effects centralized and explicit.
 */
public class TrapCell extends Cell implements Explodable {

    // ── inner enum ───────────────────────────────────────────────────────────

    /**
     * New constants must also be handled by triggerEffect(Player).
     */
    public enum TrapEffect {
        LOSE_LIFE(
                "Lose a Life",
                "You lose one life! ❤ Gone."),
        REVEAL_RANDOM_MINE(
                "Mine Spotlight",
                "Tries to expose one unflagged hidden mine. 👁"),
        FREEZE_NEXT_MOVE(
                "Freeze",
                "Your next eligible reveal tries to open a random unflagged normal cell instead. 🧊");

        private final String displayName;
        private final String description;

        TrapEffect(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName()  { return displayName; }
        public String getDescription()  { return description; }
    }

    // ── fields ───────────────────────────────────────────────────────────────

    private final TrapEffect effect;
    private       boolean    triggered;

    // ── constructor ──────────────────────────────────────────────────────────

    public TrapCell(int row, int col, TrapEffect effect) {
        super(row, col);
        this.effect    = Objects.requireNonNull(effect, "effect");
        this.triggered = false;
    }

    // ── getters ──────────────────────────────────────────────────────────────

    public TrapEffect getEffect() { return effect; }

    // ── Cell hook ────────────────────────────────────────────────────────────

    @Override
    protected CellRevealOutcome onReveal(Player player, Board<? extends Cell> board) {
        triggerEffect(player);
        return CellRevealOutcome.TRAP;
    }

    @Override
    public String getRevealDescription() { return effect.getDescription(); }

    // ── Explodable ───────────────────────────────────────────────────────────

    /** Triggers a detached trap without opening it. A spent trap cannot be installed. */
    @Override
    public void explode(Player player) {
        requireUnplaced();
        triggerEffect(player);
    }

    private void triggerEffect(Player player) {
        Objects.requireNonNull(player, "player");
        if (triggered) return;
        this.triggered = true;
        switch (effect) {
            case LOSE_LIFE         -> player.loseLife();
            case REVEAL_RANDOM_MINE -> player.addDebuff(Debuff.REVEAL_MINE);
            case FREEZE_NEXT_MOVE   -> player.addDebuff(Debuff.FREEZE);
        }
    }

    @Override
    public boolean hasTriggered() { return triggered; }

    // ── display ──────────────────────────────────────────────────────────────

    @Override
    public String getRevealedSymbol() { return "T"; }

    @Override
    public String getType() { return "TRAP"; }
}
