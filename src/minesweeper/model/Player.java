package minesweeper.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Represents the human player.
 *
 * Encapsulation: all state is private; mutated only through controlled methods.
 * Composition  : owns a move-history stack and a debuff list.
 */
public class Player {

    private static final int MAX_HISTORY = 20;

    // ── encapsulated state ───────────────────────────────────────────────────
    private final String       name;
    private       int          lives;
    private       int          score;
    private       boolean      undoAvailable;
    private final List<Debuff> debuffs;
    private final Deque<int[]> moveHistory;   // stack: most-recent move on top

    // ── constructor ──────────────────────────────────────────────────────────

    public Player(String name, int initialLives) {
        this.name          = name;
        this.lives         = initialLives;
        this.score         = 0;
        this.undoAvailable = false;
        this.debuffs       = new ArrayList<>();
        this.moveHistory   = new ArrayDeque<>();
    }

    // ── life management ──────────────────────────────────────────────────────

    public void loseLife() {
        if (lives > 0) lives--;
    }

    /** The integer limit is a representation bound, not a cap at the starting lives. */
    public void gainLife() {
        if (lives < Integer.MAX_VALUE) lives++;
    }

    public boolean isAlive() { return lives > 0; }

    // ── score ────────────────────────────────────────────────────────────────

    public void addScore(int points) {
        if (points > 0) score += points;
    }

    // ── undo token ───────────────────────────────────────────────────────────

    public boolean isUndoAvailable() { return undoAvailable; }

    public void setUndoAvailable(boolean value) { this.undoAvailable = value; }

    public boolean consumeUndo() {
        if (!undoAvailable) return false;
        undoAvailable = false;
        return true;
    }

    // ── debuffs ──────────────────────────────────────────────────────────────

    public void addDebuff(Debuff effect) { debuffs.add(java.util.Objects.requireNonNull(effect, "effect")); }
    public boolean hasDebuff(Debuff effect) { return debuffs.contains(effect); }
    /** Removes one occurrence, returning false when the effect was not pending. */
    public boolean consumeDebuff(Debuff effect) { return debuffs.remove(effect); }
    public List<Debuff> getDebuffs() { return Collections.unmodifiableList(debuffs); }

    // ── move history ─────────────────────────────────────────────────────────

    public void recordMove(int row, int col) {
        moveHistory.push(new int[]{row, col});
        if (moveHistory.size() > MAX_HISTORY) {
            moveHistory.removeLast();
        }
    }

    /** Returns a copy of the most recent move [row, col], or null if no history. */
    public int[] peekLastMove() {
        int[] lastMove = moveHistory.peek();
        return lastMove == null ? null : lastMove.clone();
    }

    // ── getters ──────────────────────────────────────────────────────────────

    public String getName()  { return name;  }
    public int    getLives() { return lives; }
    public int    getScore() { return score; }
}
