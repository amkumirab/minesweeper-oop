package minesweeper;

import minesweeper.exceptions.InvalidCoordinateException;
import minesweeper.model.Board;
import minesweeper.model.Player;
import minesweeper.model.cell.Cell;
import minesweeper.model.cell.NormalCell;
import minesweeper.model.cell.MineCell;
import minesweeper.model.cell.BonusCell;
import minesweeper.model.BonusType;
import minesweeper.model.Debuff;
import minesweeper.model.cell.TrapCell;
import java.util.List;
import java.util.Random;

/** Regression tests for the public Cell and Board contracts. */
public final class BoardInvariantTests {
    public static void main(String[] args) throws Exception {
        run("Effect-free reveal cannot leave a conflicting flag", () -> {
            Cell cell = new NormalCell(0, 0);
            cell.flag();
            cell.reveal();
            check(cell.isRevealed() && !cell.isFlagged(), "An open cell cannot retain a flag");
        });
        run("Invalid placements leave the existing tile untouched", () -> {
            Cell tile = new NormalCell(0, 0);
            Board<Cell> board = new Board<>(1, 1);
            board.setCell(0, 0, tile);
            rejects(IllegalArgumentException.class, () -> board.setCell(0, 0, null));
            rejects(IllegalArgumentException.class, () -> board.setCell(0, 0, new NormalCell(0, 1)));
            rejects(InvalidCoordinateException.class, () -> board.setCell(-1, 0, tile));
            check(board.getCell(0, 0) == tile, "Rejected placements must not replace an existing tile");
        });
        run("A cell cannot be shared by two boards or placed twice", () -> {
            Board<Cell> first = new Board<>(1, 2);
            Board<Cell> second = new Board<>(1, 1);
            Cell tile = new NormalCell(0, 0);
            first.setCell(0, 0, tile);
            first.setCell(0, 0, tile);
            rejects(IllegalArgumentException.class, () -> first.setCell(0, 1, tile));
            rejects(IllegalStateException.class, () -> second.setCell(0, 0, tile));
            first.setCell(0, 0, new NormalCell(0, 0));
            second.setCell(0, 0, tile);
            check(second.getCell(0, 0) == tile, "Replacing a tile must release its ownership");
        });
        run("An attached cell can only be opened through its board", () -> {
            Board<Cell> board = new Board<>(1, 1);
            Cell tile = new NormalCell(0, 0);
            Player player = new Player("Player", 1);
            board.setCell(0, 0, tile);
            rejects(IllegalStateException.class, tile::reveal);
            rejects(IllegalStateException.class, tile::forceReveal);
            rejects(IllegalStateException.class, () -> tile.reveal(player, board));
            rejects(IllegalArgumentException.class, () -> board.reveal(new NormalCell(0, 0), player));
            check(!tile.isRevealed() && board.getRevealedSafeCells() == 0 && player.getScore() == 0,
                    "Rejected reveals must not affect state, progress or score");
            board.reveal(tile, player);
            check(board.isComplete() && player.getScore() == 1, "Only the valid board reveal must count");
            board.setCell(0, 0, new NormalCell(0, 0));
            check(!board.isComplete() && board.getRevealedSafeCells() == 0, "Replacement must not keep stale progress");
            rejects(IllegalArgumentException.class, () -> board.setCell(0, 0, tile));
        });
        run("Installed hazards and bonuses cannot trigger effects outside the reveal path", () -> {
            MineCell mine = new MineCell(0, 0);
            MineCell flaggedMine = new MineCell(0, 1);
            BonusCell bonus = new BonusCell(0, 2, BonusType.EXTRA_LIFE);
            Board<Cell> board = new Board<>(1, 3);
            board.setCell(0, 0, mine);
            board.setCell(0, 1, flaggedMine);
            board.setCell(0, 2, bonus);
            board.toggleFlag(0, 1);
            Player player = new Player("Player", 1);
            rejects(IllegalStateException.class, () -> mine.explode(player));
            rejects(IllegalStateException.class, () -> bonus.applyReward(player, board));
            check(board.exposeRandomMine(new Random(0)), "There is one eligible mine");
            check(mine.isRevealed() && !mine.hasTriggered() && !flaggedMine.isRevealed(),
                    "Exposure must show only the unflagged mine, without effects");
            check(!board.exposeRandomMine(new Random(0)) && player.getLives() == 1,
                    "Exposure must not trigger damage or open a flagged mine");
            board.reveal(bonus, player);
            check(board.isComplete() && player.getLives() == 2, "The normal reward path must still work");
        });
        run("Spent detached effects cannot replace a resident", () -> {
            Board<Cell> board = new Board<>(1, 1);
            NormalCell resident = new NormalCell(0, 0);
            resident.flag();
            board.setCell(0, 0, resident);
            Player player = new Player("Player", 2);
            MineCell mine = new MineCell(0, 0);
            TrapCell trap = new TrapCell(0, 0, TrapCell.TrapEffect.FREEZE_NEXT_MOVE);
            BonusCell bonus = new BonusCell(0, 0, BonusType.EXTRA_LIFE);
            mine.explode(player);
            trap.explode(player);
            bonus.applyReward(player, null);
            check(player.getLives() == 2 && player.hasDebuff(Debuff.FREEZE) && player.getScore() == 10,
                    "Valid detached effects must still work");
            for (Cell spent : List.of(mine, trap, bonus)) {
                check(!spent.isRevealed(), "Direct capabilities do not open detached cells");
                rejects(IllegalArgumentException.class, () -> board.setCell(0, 0, spent));
                check(board.getCell(0, 0) == resident && board.getFlaggedCount() == 1
                                && board.getRevealedSafeCells() == 0 && !board.isComplete(),
                        "Failed installation must preserve the resident's identity, flags, and progress");
                rejects(IllegalStateException.class, resident::forceReveal);
            }
            board.toggleFlag(0, 0);
            check(board.reveal(resident, player) == Board.CellRevealOutcome.NORMAL
                    && board.isComplete() && player.getScore() == 11, "Resident must still be playable");
        });
        run("Null bonus and trap types are rejected at construction", () -> {
            rejects(NullPointerException.class, () -> new BonusCell(0, 0, null));
            rejects(NullPointerException.class, () -> new TrapCell(0, 0, null));
        });
        run("Missing players cannot spend detached effects", () -> {
            MineCell mine = new MineCell(0, 0);
            TrapCell trap = new TrapCell(0, 0, TrapCell.TrapEffect.FREEZE_NEXT_MOVE);
            BonusCell bonus = new BonusCell(0, 0, BonusType.EXTRA_LIFE);
            rejects(NullPointerException.class, () -> mine.explode(null));
            rejects(NullPointerException.class, () -> trap.explode(null));
            rejects(NullPointerException.class, () -> bonus.applyReward(null, null));
            check(!mine.hasTriggered() && !trap.hasTriggered() && !bonus.isCollected()
                            && !mine.isRevealed() && !trap.isRevealed() && !bonus.isRevealed(),
                    "Invalid direct calls must not spend or open any cell");
            Player player = new Player("Player", 2);
            mine.explode(player);
            trap.explode(player);
            bonus.applyReward(player, null);
            check(player.getLives() == 2 && player.getScore() == 10 && player.hasDebuff(Debuff.FREEZE),
                    "Valid retries must apply all three effects");
        });
        run("A safe-reveal bonus needs a board before the cell opens or spends its reward", () -> {
            Board<Cell> board = new Board<>(1, 2);
            BonusCell bonus = new BonusCell(0, 0, BonusType.REVEAL_SAFE_CELLS);
            Player player = new Player("Player", 1);
            rejects(NullPointerException.class, () -> bonus.reveal(player, null));
            rejects(NullPointerException.class, () -> bonus.applyReward(player, null));
            rejects(NullPointerException.class, () -> bonus.applyReward(null, board));
            check(!bonus.isCollected() && !bonus.isRevealed() && player.getScore() == 0,
                    "Bad arguments must not open the bonus, spend it, or change the score");
            board.setCell(0, 0, bonus);
            board.setCell(0, 1, new NormalCell(0, 1));
            rejects(NullPointerException.class, () -> board.reveal(bonus, null));
            check(!bonus.isCollected() && !bonus.isRevealed() && board.getRevealedSafeCells() == 0,
                    "An invalid board-driven reveal must leave progress unchanged");
            check(board.reveal(bonus, player) == Board.CellRevealOutcome.BONUS && bonus.isCollected()
                    && board.isComplete() && player.getScore() == 16, "A valid retry must grant the bonus");
        });
        run("Extra life at the representable limit keeps the player alive", () -> {
            Player player = new Player("Player", Integer.MAX_VALUE - 1);
            player.gainLife();
            new BonusCell(0, 0, BonusType.EXTRA_LIFE).applyReward(player, null);
            check(player.getLives() == Integer.MAX_VALUE && player.isAlive() && player.getScore() == 10,
                    "Life count must saturate without dropping the bonus score");
        });
        run("Neighbour queries require an in-bounds origin", () -> {
            Board<Cell> board = new Board<>(2, 2);
            check(board.getNeighbourCoords(0, 0).size() == 3, "Corner must have exactly three neighbours");
            rejects(IllegalArgumentException.class, () -> board.getNeighbourCoords(-1, 0));
            rejects(IllegalArgumentException.class, () -> board.getNeighbourCoords(0, 2));
        });
        run("Manual layout edits can refresh adjacent clues", () -> {
            Board<Cell> board = new Board<>(1, 2);
            NormalCell normal = new NormalCell(0, 0);
            MineCell mine = new MineCell(0, 1);
            mine.forceReveal();
            board.setCell(0, 0, normal);
            board.setCell(0, 1, mine);
            board.calculateAdjacentCounts();
            check(mine.isRevealed() && !mine.hasTriggered() && normal.getAdjacentDanger() == 1,
                    "Effect-free display must not consume the hazard, and clues still count it");
            board.setCell(0, 1, new NormalCell(0, 1));
            board.calculateAdjacentCounts();
            check(normal.getAdjacentDanger() == 0, "Recalculating after manual edits must refresh clues");
        });
        System.out.println("12/12 board invariant tests passed.");
    }

    private static void run(String name, Action action) throws Exception {
        action.run();
        System.out.println("PASS: " + name);
    }

    private static void rejects(Class<? extends Exception> type, Action action) throws Exception {
        try { action.run(); }
        catch (Exception error) {
            if (type.isInstance(error)) return;
            throw error;
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @FunctionalInterface private interface Action { void run() throws Exception; }
}
