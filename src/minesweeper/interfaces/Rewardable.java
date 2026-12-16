package minesweeper.interfaces;

import minesweeper.model.Board;
import minesweeper.model.Player;
import minesweeper.model.cell.Cell;

/**
 * Abstraction / Subtyping: Marks a cell as rewarding — revealing it benefits the player.
 * A cell supplies its installed gameplay effect through the Cell.onReveal hook.
 */
public interface Rewardable {

    /**
     * Applies a detached reward; this is not the installed gameplay entry point.
     *
     * @param player the receiving player
     * @param board  a non-null board for rewards that open other cells
     */
    void applyReward(Player player, Board<? extends Cell> board);

    /**
     * Returns a human-readable description of the reward.
     */
    String getRewardDescription();
}
