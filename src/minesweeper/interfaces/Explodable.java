package minesweeper.interfaces;

import minesweeper.model.Player;

/**
 * Abstraction / Subtyping: Marks a cell as dangerous — it can detonate and affect the Player.
 * Both MineCell and TrapCell implement this interface (multityping / subtyping polymorphism).
 */
public interface Explodable {

    /**
     * Triggers a detached hazard's effect; installed gameplay uses Cell.onReveal.
     *
     * @param player the non-null player affected
     */
    void explode(Player player);

    /**
     * Returns whether this cell has already been triggered.
     */
    boolean hasTriggered();
}
