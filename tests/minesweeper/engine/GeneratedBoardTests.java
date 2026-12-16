package minesweeper.engine;

import java.util.List;
import java.util.Random;
import minesweeper.exceptions.GameOverException;
import minesweeper.interfaces.Explodable;
import minesweeper.model.cell.*;

/** Exercises seeded layouts through the real engine, not handcrafted boards. */
public final class GeneratedBoardTests {
    public static void main(String[] args) throws Exception {
        List<GameSettings> modes = List.of(GameSettings.beginner(), GameSettings.intermediate(), GameSettings.expert(),
                new GameSettings.Builder().rows(5).cols(5).mineCount(16).build(),
                new GameSettings.Builder().bonusesEnabled(true).bonusCount(4).build(),
                new GameSettings.Builder().trapsEnabled(true).trapCount(8).livesEnabled(true).maxLives(10)
                        .timeLimitEnabled(true).timeLimitSeconds(30).build(),
                new GameSettings.Builder().rows(5).cols(5).mineCount(8).trapCount(4).trapsEnabled(true)
                        .bonusCount(4).bonusesEnabled(true).livesEnabled(true).maxLives(10)
                        .timeLimitEnabled(true).timeLimitSeconds(30).build(),
                new GameSettings.Builder().rows(30).cols(30).mineCount(200).build());
        int games = 0;
        for (GameSettings mode : modes) {
            for (int seed = 0; seed < 8; seed++) {
                for (int[] first : new int[][]{{0, 0}, {0, mode.getCols() / 2},
                        {mode.getRows() / 2, mode.getCols() / 2}}) {
                    verifyGame(mode, seed, first[0], first[1]);
                    games++;
                }
            }
        }
        System.out.println("PASS: " + games + " seeded games preserve generation, flag, reveal, score and victory invariants");
        System.out.println("1/1 generated-board test groups passed.");
    }

    private static void verifyGame(GameSettings settings, int seed, int firstRow, int firstCol) throws Exception {
        GameEngine engine = new GameEngine(settings, "Test", new Random(seed), () -> 0L);
        for (Cell cell : engine.getBoard().getAllCells()) {
            if (cell.getRow() != firstRow || cell.getCol() != firstCol) {
                engine.toggleFlag(cell.getRow(), cell.getCol());
            }
        }
        reveal(engine, firstRow, firstCol);

        List<Cell> cells = engine.getBoard().getAllCells();
        check(cells.stream().filter(MineCell.class::isInstance).count() == settings.getMineCount(), "Mine count");
        check(cells.stream().filter(TrapCell.class::isInstance).count()
                == (settings.isTrapsEnabled() ? settings.getTrapCount() : 0), "Trap count");
        check(cells.stream().filter(BonusCell.class::isInstance).count()
                == (settings.isBonusesEnabled() ? settings.getBonusCount() : 0), "Bonus count");
        for (Cell cell : cells) {
            int row = cell.getRow(), col = cell.getCol();
            boolean first = row == firstRow && col == firstCol;
            if (Math.abs(row - firstRow) <= 1 && Math.abs(col - firstCol) <= 1) {
                check(cell instanceof NormalCell, "Protected cell must be ordinary");
            }
            check(cell.isFlagged() == !first && cell.isRevealed() == first, "Flags must survive generation");
        }

        int lostLives = 0;
        for (Cell cell : cells) {
            if (cell instanceof TrapCell trap) {
                int before = engine.getLives();
                open(engine, trap);
                check(trap.hasTriggered(), "Trap must take effect on its actual reveal");
                int damage = trap.getEffect() == TrapCell.TrapEffect.LOSE_LIFE ? 1 : 0;
                check(engine.getLives() == before - damage, "Trap damage must match its configured effect");
                lostLives += damage;
            }
        }
        for (Cell cell : cells) {
            if (!(cell instanceof Explodable) && !cell.isRevealed()) open(engine, cell);
        }

        int expectedScore = 100, gainedLives = 0;
        for (Cell cell : cells) {
            check(!(cell.isFlagged() && cell.isRevealed()), "Impossible flag/reveal combination");
            if (cell instanceof NormalCell) expectedScore++;
            if (cell instanceof BonusCell bonus) {
                check(bonus.isCollected(), "Every safe bonus is collected before winning");
                expectedScore += bonus.getBonusType().getScoreValue();
                if (bonus.getBonusType() == minesweeper.model.BonusType.EXTRA_LIFE) gainedLives++;
            }
        }
        int initialLives = settings.isLivesEnabled() ? settings.getMaxLives() : 1;
        check(engine.getLives() == initialLives + gainedLives - lostLives, "Incorrect life accounting");
        check(engine.getScore() == expectedScore && engine.getState() == GameState.WON, "Incorrect victory or scoring");
        check(!engine.isTimerRunning() && engine.getBoard().isComplete(), "Completed game still active");
        check(!engine.toggleFlag(firstRow, firstCol), "Terminal flagging must not change the board");
    }

    private static void open(GameEngine engine, Cell cell) throws Exception {
        if (cell.isFlagged()) engine.toggleFlag(cell.getRow(), cell.getCol());
        // One pending Freeze can skip the first attempt.
        for (int attempt = 0; attempt < 2 && !cell.isRevealed() && engine.getState() == GameState.IN_PROGRESS; attempt++) {
            reveal(engine, cell.getRow(), cell.getCol());
        }
        check(cell.isRevealed(), "An unflagged target stayed hidden");
    }

    private static void reveal(GameEngine engine, int row, int col) throws Exception {
        try { engine.revealCell(row, col); }
        catch (GameOverException end) { check(end.isWon(), "Audit reached an unexpected loss"); }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
