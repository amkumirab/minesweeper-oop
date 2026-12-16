package minesweeper.model;

import minesweeper.exceptions.InvalidCoordinateException;
import minesweeper.interfaces.Explodable;
import minesweeper.model.cell.*;

import java.util.*;

/**
 * The game board — a 2-D grid of cells.
 *
 * Parametric polymorphism: {@code Board<T extends Cell>} lets the engine work
 *   with any concrete cell type, or with the base {@code Cell} class itself.
 * Composition: the Board has exclusive logical ownership of each installed Cell.
 * The raw grid is private; raw model callers can still obtain live cell references.
 * Overloading: two {@code reveal()} variants — by coordinates and by cell object.
 */
public class Board<T extends Cell> {

    // ── encapsulated state ───────────────────────────────────────────────────
    private final int    rows;
    private final int    cols;
    private final T[][]  grid;
    private final CellAccess access = new CellAccess();

    /** Ownership key shared only by this board and its installed cells. */
    public static final class CellAccess {
        private CellAccess() {}
    }

    // ── constructor ──────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    public Board(int rows, int cols) {
        if (rows < 1 || cols < 1) throw new IllegalArgumentException("Board dimensions must be positive.");
        this.rows              = rows;
        this.cols              = cols;
        this.grid              = (T[][]) new Cell[rows][cols];
    }

    // ── cell access ──────────────────────────────────────────────────────────

    public T getCell(int row, int col) throws InvalidCoordinateException {
        validateCoords(row, col);
        return grid[row][col];
    }

    /**
     * Installs an eligible cell and releases the previous resident only after validation.
     * After manual layout edits, recalculate adjacent counts before using clues or revealing.
     */
    public void setCell(int row, int col, T cell) throws InvalidCoordinateException {
        validateCoords(row, col);
        if (cell == null || cell.getRow() != row || cell.getCol() != col) {
            throw new IllegalArgumentException("Cell must match its board coordinates.");
        }
        T previous = grid[row][col];
        if (previous == cell) return;
        if (isSafe(cell) && cell.isRevealed()) {
            throw new IllegalArgumentException("A safe cell must be hidden when installed.");
        }
        if ((cell instanceof Explodable danger && danger.hasTriggered())
                || (cell instanceof BonusCell bonus && bonus.isCollected())) {
            throw new IllegalArgumentException("A spent cell cannot be installed.");
        }
        cell.attachToBoard(access);
        if (previous != null) previous.detachFromBoard(access);
        grid[row][col] = cell;
    }

    // ── reveal overloads (overloading polymorphism) ──────────────────────────

    /**
     * Reveals the cell at {@code (row, col)} and returns the result type.
     * Delegates effects to the cell and handles flood-fill.
     * The GameEngine uses the returned outcome to check the game state.
     *
     * Overloading: this is one of two {@code reveal} signatures.
     */
    public CellRevealOutcome reveal(int row, int col, Player player)
            throws InvalidCoordinateException {

        T cell = requireCell(row, col);

        CellRevealOutcome outcome = cell.revealOnBoard(player, this, access);
        if (outcome == CellRevealOutcome.NORMAL && cell instanceof NormalCell normal && isSafe(cell)
                && normal.getAdjacentDanger() == 0) {
            floodReveal(row, col, player);
        }
        return outcome;
    }

    /**
     * Overloaded: reveal by cell object reference instead of coordinates.
     * Demonstrates <b>method overloading</b>.
     */
    public CellRevealOutcome reveal(T cell, Player player)
            throws InvalidCoordinateException {
        if (cell == null || getCell(cell.getRow(), cell.getCol()) != cell) {
            throw new IllegalArgumentException("Cell is not installed in this board.");
        }
        return reveal(cell.getRow(), cell.getCol(), player);
    }

    // ── flood-fill reveal ────────────────────────────────────────────────────

    private void floodReveal(int startRow, int startCol, Player player) {
        Queue<int[]>  queue   = new LinkedList<>();
        Set<String>   visited = new HashSet<>();

        String startKey = startRow + "," + startCol;
        visited.add(startKey);
        queue.add(new int[]{startRow, startCol});

        while (!queue.isEmpty()) {
            int[] pos = queue.poll();
            int   r   = pos[0];
            int   c   = pos[1];

            for (int[] nb : getNeighbourCoords(r, c)) {
                int    nr  = nb[0];
                int    nc  = nb[1];
                String key = nr + "," + nc;

                if (visited.contains(key)) continue;
                visited.add(key);

                Cell neighbour = grid[nr][nc];
                // Only auto-reveal normal cells (never mines, traps, or bonuses)
                if (neighbour instanceof NormalCell normal && isSafe(normal)
                        && !normal.isRevealed() && !normal.isFlagged()) {
                    normal.revealOnBoard(player, this, access);
                    if (normal.getAdjacentDanger() == 0) {
                        queue.add(new int[]{nr, nc});
                    }
                }
            }
        }
    }

    // ── bonus helper ─────────────────────────────────────────────────────────

    /**
     * Reveals up to {@code count} random unrevealed, unflagged NormalCell cells.
     * Called by BonusCell when REVEAL_SAFE_CELLS is applied.
     *
     * @return the number actually revealed; zero if none are available or count is nonpositive
     */
    public int revealRandomSafeCells(int count, Player player) {
        if (count <= 0) return 0;
        List<NormalCell> candidates = new ArrayList<>();

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] instanceof NormalCell nc
                        && isSafe(nc)
                        && !nc.isRevealed()
                        && !nc.isFlagged()) {
                    candidates.add(nc);
                }
            }
        }

        Collections.shuffle(candidates);
        int revealed = 0;
        for (NormalCell nc : candidates) {
            if (revealed >= count) break;
            if (!nc.isRevealed() && !nc.isFlagged()) {
                nc.revealOnBoard(player, this, access);
                revealed++;
            }
        }
        return revealed;
    }

    // ── flag toggle ──────────────────────────────────────────────────────────

    public boolean toggleFlag(int row, int col) throws InvalidCoordinateException {
        Cell cell = requireCell(row, col);
        if (cell.isRevealed()) return false;
        if (cell.isFlagged()) cell.unflag();
        else cell.flag();
        return true;
    }

    // ── adjacency ────────────────────────────────────────────────────────────

    /**
     * Returns in-bounds neighbours of an in-bounds origin.
     * @throws IllegalArgumentException if the origin is outside the board
     */
    public List<int[]> getNeighbourCoords(int row, int col) {
        if (!isInBounds(row, col)) throw new IllegalArgumentException("Neighbour origin is outside the board.");
        List<int[]> result = new ArrayList<>(8);
        for (int dr = -1; dr <= 1; dr++) {
            for (int dc = -1; dc <= 1; dc++) {
                if (dr == 0 && dc == 0) continue;
                int nr = row + dr;
                int nc = col + dc;
                if (isInBounds(nr, nc)) {
                    result.add(new int[]{nr, nc});
                }
            }
        }
        return result;
    }

    /**
     * Counts neighbouring mines, traps, and other Explodable cells for each NormalCell.
     * Call after placing cells and again after manually changing the layout.
     */
    public void calculateAdjacentCounts() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (!(grid[r][c] instanceof NormalCell normal)) continue;
                int mines = 0, traps = 0, otherDanger = 0;
                for (int[] nb : getNeighbourCoords(r, c)) {
                    Cell nbCell = grid[nb[0]][nb[1]];
                    if (nbCell instanceof MineCell) mines++;
                    else if (nbCell instanceof TrapCell) traps++;
                    else if (nbCell instanceof Explodable) otherDanger++;
                }
                normal.updateClueOnBoard(mines, traps, otherDanger, access);
            }
        }
    }

    // ── win-condition helpers ────────────────────────────────────────────────

    /** Checks the installed cells themselves; there is no mutable progress counter. */
    public boolean isComplete() {
        boolean foundSafe = false;
        for (T[] row : grid) {
            for (T cell : row) {
                if (cell == null) return false;
                if (isSafe(cell)) {
                    if (!cell.isRevealed()) return false;
                    foundSafe = true;
                }
            }
        }
        return foundSafe;
    }

    public int getRevealedSafeCells() { return countSafeCells(true); }
    public int getTotalSafeCells() { return countSafeCells(false); }

    private int countSafeCells(boolean revealedOnly) {
        int count = 0;
        for (T[] row : grid) {
            for (T cell : row) {
                if (isSafe(cell) && (!revealedOnly || cell.isRevealed())) count++;
            }
        }
        return count;
    }

    private static boolean isSafe(Cell cell) {
        return cell != null && !(cell instanceof Explodable);
    }

    // ── game-over reveal ─────────────────────────────────────────────────────

    /**
     * Shows all Explodable cells on game loss without triggering their effects.
     */
    public void revealAllDangerCells() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Cell cell = grid[r][c];
                if (cell instanceof Explodable && !cell.isRevealed()) {
                    cell.showOnBoard(access);
                }
            }
        }
    }

    /** Shows one eligible mine without triggering it or changing the player's lives. */
    public boolean exposeRandomMine(Random random) {
        List<Cell> hidden = new ArrayList<>();
        for (Cell cell : getAllCells()) {
            if (cell instanceof MineCell && !cell.isRevealed() && !cell.isFlagged()) hidden.add(cell);
        }
        if (hidden.isEmpty()) return false;
        hidden.get(random.nextInt(hidden.size())).showOnBoard(access);
        return true;
    }

    // ── utility ──────────────────────────────────────────────────────────────

    public List<Cell> getAllCells() {
        List<Cell> cells = new ArrayList<>(rows * cols);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] != null) cells.add(grid[r][c]);
            }
        }
        return cells;
    }

    public int getFlaggedCount() {
        int count = 0;
        for (Cell cell : getAllCells()) {
            if (cell.isFlagged()) count++;
        }
        return count;
    }

    public int getRows() { return rows; }
    public int getCols() { return cols; }

    // ── validation ───────────────────────────────────────────────────────────

    private T requireCell(int row, int col) throws InvalidCoordinateException {
        T cell = getCell(row, col);
        if (cell == null) throw new IllegalStateException("No cell installed at this position.");
        return cell;
    }

    private void validateCoords(int row, int col) throws InvalidCoordinateException {
        if (!isInBounds(row, col)) {
            throw new InvalidCoordinateException(row, col, rows, cols);
        }
    }

    private boolean isInBounds(int row, int col) {
        return row >= 0 && row < rows && col >= 0 && col < cols;
    }

    // ── inner enum ───────────────────────────────────────────────────────────

    /**
     * The outcome of a single reveal operation, returned to the GameEngine.
     */
    public enum CellRevealOutcome {
        NORMAL, MINE, TRAP, BONUS, ALREADY_REVEALED, FLAGGED, UNKNOWN
    }
}
