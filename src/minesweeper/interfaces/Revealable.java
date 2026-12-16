package minesweeper.interfaces;

/**
 * Effect-free opening and observation of a detached revealable object.
 * Gameplay reveals use the board, not this interface's no-argument operation.
 */
public interface Revealable {

    /**
     * Opens this detached element without applying a gameplay effect.
     */
    void reveal();

    /**
     * Returns whether this element has already been revealed.
     */
    boolean isRevealed();
}
