package minesweeper.engine;

import minesweeper.exceptions.GameOverException;
import minesweeper.exceptions.InvalidCoordinateException;
import minesweeper.model.Board;
import minesweeper.model.BonusType;
import minesweeper.model.Debuff;
import minesweeper.model.Player;
import minesweeper.model.cell.*;

import java.util.*;
import java.util.function.LongSupplier;

/**
 * Central orchestrator of the game.
 *
 * Session responsibilities:
 *  - Board initialisation (lazy: generated on first click for a safe start)
 *  - Processing player actions: reveal, flag, undo
 *  - Evaluating win / loss conditions
 *  - Delegating time management to GameTimer
 *
 * The engine owns the board, player, and timer, and shares immutable settings.
 *
 * Cell subclasses apply reveal effects polymorphically; the engine handles
 * game-ending events and presents the board's typed outcomes to the UI.
 */
public class GameEngine {

    // ── owned session state and shared configuration ─────────────────────────
    private       Board<Cell>    board;
    private       Player         player;
    private final GameSettings   settings;
    private final String playerName;
    private       GameState      state;
    private       GameTimer      timer;

    private final Random random;
    private final LongSupplier nanoTime;

    // ── constructor ──────────────────────────────────────────────────────────

    public GameEngine(GameSettings settings, String playerName) {
        this(settings, playerName, new Random(), System::nanoTime);
    }

    GameEngine(GameSettings settings, String playerName, Random random, LongSupplier nanoTime) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.playerName = playerName;
        this.random = Objects.requireNonNull(random, "random");
        this.nanoTime = Objects.requireNonNull(nanoTime, "clock");
        startSession();
    }

    // ── initialisation ───────────────────────────────────────────────────────

    /**
     * Creates an empty board and prepares the timer (if enabled).
     * Mines are NOT placed yet — that happens on the first reveal (safe-start guarantee).
     * Repeated calls start a fresh session, preserving only the name and settings.
     */
    public void initialise() {
        startSession();
    }

    private void startSession() {
        if (timer != null) timer.stop();
        player = new Player(playerName, settings.isLivesEnabled() ? settings.getMaxLives() : 1);
        int rows = settings.getRows();
        int cols = settings.getCols();
        board = new Board<>(rows, cols);

        // Pre-fill every cell with a hidden NormalCell placeholder so the board
        // can be displayed before the first reveal (specials replace selected cells).
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                placeCell(r, c, new NormalCell(r, c));
            }
        }

        timer = new GameTimer(settings.isTimeLimitEnabled()
                ? settings.getTimeLimitSeconds()
                : 0, nanoTime);
        state = GameState.NOT_STARTED;
    }

    // ── player actions ───────────────────────────────────────────────────────

    /**
     * Main action: reveal the cell at (row, col).
     *
     * On first call the board is populated (safe-start: first click area is mine-free).
     * Handles debuffs, timer check, and win/loss detection.
     *
     * @throws InvalidCoordinateException if (row, col) is out of bounds
     * @throws GameOverException          if this action ends the game
     */
    public RevealResult revealCell(int row, int col)
            throws InvalidCoordinateException, GameOverException {

        assertGameInProgress();
        checkTimeLimit();

        // Validate before generating the board or consuming a pending debuff.
        Cell requestedCell = board.getCell(row, col);

        if (requestedCell.isRevealed()) {
            return new RevealResult(RevealResult.Outcome.ALREADY_REVEALED, row, col,
                    "That cell is already revealed.");
        }
        if (requestedCell.isFlagged()) {
            return flaggedReveal(row, col);
        }

        // ── first move: generate the board ──────────────────────────────────
        if (state == GameState.NOT_STARTED) {
            generateBoard(row, col);
            state = GameState.IN_PROGRESS;
            if (timer != null) timer.start();
        }

        // ── FREEZE debuff: skip this reveal, auto-reveal a safe cell instead ─
        if (player.consumeDebuff(Debuff.FREEZE)) {
            int revealed = board.revealRandomSafeCells(1, player);
            checkWin();
            return new RevealResult(RevealResult.Outcome.FROZEN, row, col,
                    revealed > 0 ? "❄ You were frozen! A random safe cell was revealed instead."
                            : "❄ You were frozen! No unflagged normal cell was available, so no cell was revealed.");
        }

        // ── normal reveal ────────────────────────────────────────────────────
        Board.CellRevealOutcome outcome = board.reveal(row, col, player);

        return switch (outcome) {
            case ALREADY_REVEALED ->
                    new RevealResult(RevealResult.Outcome.ALREADY_REVEALED, row, col,
                            "That cell is already revealed.");

            case FLAGGED -> flaggedReveal(row, col);

            case MINE -> {
                player.recordMove(row, col);
                yield handleMineHit(row, col);
            }

            case TRAP -> {
                player.recordMove(row, col);
                yield handleTrapHit(row, col);
            }

            case BONUS -> {
                player.recordMove(row, col);
                checkWin();
                yield new RevealResult(RevealResult.Outcome.BONUS, row, col,
                        "🎁 Bonus! " + board.getCell(row, col).getRevealDescription());
            }

            default -> {   // NORMAL / UNKNOWN
                player.recordMove(row, col);
                checkWin();
                yield new RevealResult(RevealResult.Outcome.NORMAL, row, col,
                        "Cell revealed.");
            }
        };
    }

    private static RevealResult flaggedReveal(int row, int col) {
        return new RevealResult(RevealResult.Outcome.FLAGGED, row, col, "Cell is flagged. Unflag it first.");
    }

    /**
     * Toggles a flag on/off at (row, col).
     *
     * @return whether the flag changed
     * @throws InvalidCoordinateException if out of bounds
     * @throws GameOverException if the time limit has expired
     */
    public boolean toggleFlag(int row, int col)
            throws InvalidCoordinateException, GameOverException {
        if (state != GameState.IN_PROGRESS && state != GameState.NOT_STARTED) return false;
        checkTimeLimit();
        return board.toggleFlag(row, col);
    }

    /**
     * Attempts to use the undo token granted by a BonusCell.
     * Effect: reveals one random safe cell on behalf of the player.
     * Keeps the token if no unflagged normal cell can be revealed.
     *
     * @return true if a cell was revealed and the token consumed, false otherwise
     * @throws GameOverException if time expires or the safe reveal triggers a win
     */
    public boolean useUndo() throws GameOverException {
        assertGameInProgress();
        checkTimeLimit();
        if (!player.isUndoAvailable()) return false;
        if (board.revealRandomSafeCells(1, player) == 0) return false;
        player.consumeUndo();
        checkWin();
        return true;
    }

    /**
     * Ends an active game when its time limit expires, without performing a move.
     * UIs may poll this method. Unstarted and finished games are left unchanged.
     *
     * @throws GameOverException once, when this check ends the game in a loss
     */
    public void checkTimeLimit() throws GameOverException {
        if (state == GameState.IN_PROGRESS && timer.isTimeUp()) {
            endGame(false);
            throw new GameOverException(false);
        }
    }

    // ── private helpers ──────────────────────────────────────────────────────

    private RevealResult handleMineHit(int row, int col) throws GameOverException {
        if (!player.isAlive()) {
            endGame(false);
            throw new GameOverException(false);
        }
        // Lives absorbed the hit
        return new RevealResult(RevealResult.Outcome.MINE, row, col,
                "💣 Mine! You lost a life. Lives remaining: " + player.getLives());
    }

    private RevealResult handleTrapHit(int row, int col)
            throws InvalidCoordinateException, GameOverException {

        // REVEAL_MINE debuff: expose one random hidden mine on the board
        if (player.consumeDebuff(Debuff.REVEAL_MINE)) {
            board.exposeRandomMine(random);
        }

        if (!player.isAlive()) {
            endGame(false);
            throw new GameOverException(false);
        }

        String effectDesc = board.getCell(row, col).getRevealDescription();

        return new RevealResult(RevealResult.Outcome.TRAP, row, col,
                "🪤 Trap! " + effectDesc
                + (player.hasDebuff(Debuff.FREEZE) ? " (next move frozen)" : "")
                + " | Lives: " + player.getLives());
    }

    private void checkWin() throws GameOverException {
        if (board.isComplete()) {
            endGame(true);
            throw new GameOverException(true);
        }
    }

    private void endGame(boolean won) {
        state = won ? GameState.WON : GameState.LOST;
        if (timer != null) timer.stop();
        if (!won) board.revealAllDangerCells();
        if (won)  player.addScore(100);  // win bonus
    }

    private void assertGameInProgress() throws GameOverException {
        if (state == GameState.WON)  throw new GameOverException(true);
        if (state == GameState.LOST) throw new GameOverException(false);
    }

    // ── board generation ─────────────────────────────────────────────────────

    /**
     * Populates the board with mines, traps, bonuses, and normal cells.
     * The 3×3 area around (firstRow, firstCol) is guaranteed mine/trap-free.
     */
    private void generateBoard(int firstRow, int firstCol) {
        int rows      = settings.getRows();
        int cols      = settings.getCols();
        int totalCells = rows * cols;

        // Build safe zone around first click
        Set<Integer> safeZone = new HashSet<>();
        safeZone.add(firstRow * cols + firstCol);
        for (int[] nb : board.getNeighbourCoords(firstRow, firstCol)) {
            safeZone.add(nb[0] * cols + nb[1]);
        }

        // Pool of positions available for danger placement
        List<Integer> available = new ArrayList<>(totalCells);
        for (int i = 0; i < totalCells; i++) {
            if (!safeZone.contains(i)) available.add(i);
        }
        Collections.shuffle(available, random);

        int mineEnd = settings.getMineCount();
        int trapEnd = mineEnd + (settings.isTrapsEnabled() ? settings.getTrapCount() : 0);
        int bonusEnd = trapEnd + (settings.isBonusesEnabled() ? settings.getBonusCount() : 0);
        TrapCell.TrapEffect[] trapEffects = TrapCell.TrapEffect.values();
        BonusType[] bonusTypes = BonusType.values();

        // Other slots already hold normal placeholders, including their pre-game flags.
        for (int i = 0; i < bonusEnd; i++) {
            int pos = available.get(i);
            int r = pos / cols, c = pos % cols;
            Cell special;
            if (i < mineEnd) special = new MineCell(r, c);
            else if (i < trapEnd) special = new TrapCell(r, c, trapEffects[random.nextInt(trapEffects.length)]);
            else special = new BonusCell(r, c, bonusTypes[random.nextInt(bonusTypes.length)]);
            placeCell(r, c, special);
        }
        board.calculateAdjacentCounts();
    }

    private void placeCell(int r, int c, Cell cell) {
        try {
            Cell previousCell = board.getCell(r, c);
            if (previousCell != null && previousCell.isFlagged()) {
                cell.flag();
            }
            board.setCell(r, c, cell);
        } catch (InvalidCoordinateException e) {
            throw new RuntimeException("Unexpected coordinate error during board generation", e);
        }
    }

    // ── getters ──────────────────────────────────────────────────────────────

    // Package access supports engine tests without exposing live objects to the UI.
    Board<Cell> getBoard() { return board; }
    Player getPlayer() { return player; }
    GameTimer getTimer() { return timer; }

    /** Returns a detached, immutable snapshot of one cell. */
    public CellView getCell(int row, int col) throws InvalidCoordinateException {
        return new CellView(board.getCell(row, col));
    }

    public String getPlayerName() { return player.getName(); }
    public int getLives() { return player.getLives(); }
    public int getScore() { return player.getScore(); }
    public boolean isUndoAvailable() { return player.isUndoAvailable(); }

    public boolean isTimerRunning() { return timer != null && timer.isRunning(); }
    public long getRemainingSeconds() { return timer.getRemainingSeconds(); }
    public String getFormattedElapsed() { return timer.getFormattedElapsed(); }
    public String getFormattedRemaining() { return timer.getFormattedRemaining(); }

    public GameSettings getSettings() { return settings; }
    public GameState    getState()    { return state;    }

    /** A nonnegative flag-based estimate, not a count of real or unrevealed mines. */
    public int getUnflaggedMineEstimate() {
        return Math.max(0, settings.getMineCount() - board.getFlaggedCount());
    }
}
