package minesweeper.ui;

import minesweeper.engine.*;
import minesweeper.engine.GameSettings.Preset;

import static minesweeper.engine.GameSettings.*;
import minesweeper.exceptions.*;

import java.util.Scanner;
import java.util.NoSuchElementException;

/**
 * Console-based user interface.
 *
 * Responsibilities (single responsibility):
 *  - Collect and validate raw user input
 *  - Delegate all game logic to GameEngine
 *  - Render the board and status line to stdout
 *
 * The UI knows nothing about how mines are placed or how flood-fill works —
 * that is purely the engine's concern (modularity / separation of concerns).
 */
public class ConsoleUI {

    // ── ANSI colour codes (gracefully ignored on terminals that don't support them) ──
    private static final String RESET   = "\u001B[0m";
    private static final String RED     = "\u001B[31m";
    private static final String GREEN   = "\u001B[32m";
    private static final String YELLOW  = "\u001B[33m";
    private static final String BLUE    = "\u001B[34m";
    private static final String MAGENTA = "\u001B[35m";
    private static final String CYAN    = "\u001B[36m";
    private static final String BOLD    = "\u001B[1m";

    private static final String[] DIGIT_COLOURS = {
        RESET,   // 0 — unused
        BLUE,    // 1
        GREEN,   // 2
        RED,     // 3
        MAGENTA, // 4
        RED,     // 5
        CYAN,    // 6
        BOLD,    // 7
        RED      // 8
    };

    // ── state ────────────────────────────────────────────────────────────────
    private final Scanner    scanner;
    private       GameEngine engine;

    // ── constructor ──────────────────────────────────────────────────────────

    public ConsoleUI() {
        this.scanner = new Scanner(System.in);
    }

    // ── entry point ───────────────────────────────────────────────────────────

    public void start() {
        printBanner();

        try {
            boolean playAgain;
            do {
                String playerName = promptPlayerName();
                GameSettings settings = promptSettings();

                engine = new GameEngine(settings, playerName);

                playAgain = runGameLoop();
            } while (playAgain);
        } catch (NoSuchElementException endOfInput) {
            System.out.println("\nInput closed. Thanks for playing!");
        }
    }

    // ── setup screens ─────────────────────────────────────────────────────────

    private void printBanner() {
        System.out.println();
        System.out.println(BOLD + "╔══════════════════════════════════════════╗" + RESET);
        System.out.println(BOLD + "║  💣  MINESWEEPER — EXTENDED EDITION  💣  ║" + RESET);
        System.out.println(BOLD + "╚══════════════════════════════════════════╝" + RESET);
        System.out.println();
    }

    private String promptPlayerName() {
        System.out.print("Enter your name: ");
        String name = scanner.nextLine().trim();
        return name.isEmpty() ? "Player" : name;
    }

    private GameSettings promptSettings() {
        while (true) {
            try {
                return readSettings().build();
            } catch (InvalidGameSettingsException e) {
                System.out.println(YELLOW + "⚠ " + e.getMessage() + " — choose settings again." + RESET);
            }
        }
    }

    private GameSettings.Builder readSettings() {
        System.out.println();
        System.out.println(BOLD + "── Difficulty ──────────────────────────────" + RESET);
        Preset[] presets = Preset.values();
        for (int i = 0; i < presets.length; i++) {
            Preset preset = presets[i];
            System.out.printf("  %d. %-14s (%d×%d, %d mines)%n",
                    i + 1, preset.label(), preset.rows(), preset.cols(), preset.mines());
        }
        int custom = presets.length + 1;
        System.out.println("  " + custom + ". Custom");
        int choice = readInt("Choice [1-" + custom + "]: ", 1, custom);
        GameSettings.Builder builder = choice == custom ? configureCustom() : presets[choice - 1].builder();

        System.out.println();
        System.out.println(BOLD + "── Extended Features ───────────────────────" + RESET);

        // Traps
        if (readYesNo("Enable trap cells? [y/n]: ")) {
            int tc = readSetting("Number of traps", 1, MAX_SPECIAL_CELLS);
            builder.trapsEnabled(true).trapCount(tc);
        }

        // Bonuses
        if (readYesNo("Enable bonus cells? [y/n]: ")) {
            int bc = readSetting("Number of bonuses", 1, MAX_SPECIAL_CELLS);
            builder.bonusesEnabled(true).bonusCount(bc);
        }

        // Lives
        if (readYesNo("Enable lives system? [y/n]: ")) {
            int lv = readSetting("Number of lives", 1, SETUP_MAX_LIVES);
            builder.livesEnabled(true).maxLives(lv);
        }

        // Time limit
        if (readYesNo("Enable time limit? [y/n]: ")) {
            int secs = readSetting("Time limit in seconds", MIN_TIME_LIMIT, SETUP_MAX_SECONDS);
            builder.timeLimitEnabled(true).timeLimitSeconds(secs);
        }

        return builder;
    }

    private GameSettings.Builder configureCustom() {
        int rows = readSetting("Rows", MIN_SIZE, MAX_SIZE);
        int cols = readSetting("Columns", MIN_SIZE, MAX_SIZE);
        int mines = readSetting("Mines", 1, rows * cols - FIRST_CLICK_RESERVE);
        return new GameSettings.Builder().rows(rows).cols(cols).mineCount(mines);
    }

    private int readSetting(String label, int min, int max) {
        return readInt("  " + label + " [" + min + "-" + max + "]: ", min, max);
    }

    // ── main game loop ────────────────────────────────────────────────────────

    private boolean runGameLoop() {
        System.out.println();
        System.out.println(GREEN + "🎮 Game started!  Good luck!" + RESET);
        printHelp();
        System.out.println();

        printBoard();

        while (true) {
            printStatusBar();
            System.out.print(BOLD + "\n> " + RESET);
            String raw = scanner.nextLine().trim();

            if (checkTimeLimit()) return offerReplay();
            if (raw.isEmpty()) continue;

            String lower = raw.toLowerCase();

            if (lower.equals("q") || lower.equals("quit") || lower.equals("exit")) {
                System.out.println("Thanks for playing! 👋");
                return false;
            }
            if (lower.equals("help") || lower.equals("h") || lower.equals("?")) {
                printHelp();
                continue;
            }
            if (lower.equals("undo")) {
                if (handleUndo()) return offerReplay();
                continue;
            }

            String[] parts = lower.split("\\s+");
            if (parts.length < 3) {
                System.out.println(YELLOW + "⚠ Usage:  reveal <row> <col>  |  flag <row> <col>" + RESET);
                continue;
            }

            String cmd = parts[0];
            try {
                // Convert from 1-indexed display to 0-indexed internal
                int row = Integer.parseInt(parts[1]) - 1;
                int col = Integer.parseInt(parts[2]) - 1;

                switch (cmd) {
                    case "reveal", "r", "open", "o" -> {
                        if (handleReveal(row, col)) return offerReplay();
                    }
                    case "flag", "f" -> {
                        if (handleFlag(row, col)) return offerReplay();
                    }
                    default -> System.out.println(YELLOW + "⚠ Unknown command '" + cmd
                            + "'. Type 'help' for instructions." + RESET);
                }
            } catch (NumberFormatException e) {
                System.out.println(YELLOW + "⚠ Coordinates must be integers." + RESET);
            }
        }
    }

    // ── action handlers ───────────────────────────────────────────────────────

    private boolean checkTimeLimit() {
        try {
            engine.checkTimeLimit();
        } catch (GameOverException e) {
            printGameOver(e);
            return true;
        }
        return false;
    }

    private boolean handleReveal(int row, int col) {
        try {
            RevealResult result = engine.revealCell(row, col);
            printResultMessage(result);
            printBoard();
        } catch (GameOverException e) {
            printGameOver(e);
            return true;
        } catch (InvalidCoordinateException e) {
            System.out.println(YELLOW + "⚠ " + e.getMessage() + RESET);
        } catch (CellAlreadyRevealedException e) {
            System.out.println(YELLOW + "⚠ " + e.getMessage() + RESET);
        }
        return false;
    }

    private boolean handleFlag(int row, int col) {
        try {
            if (engine.toggleFlag(row, col)) {
                String action = engine.getCell(row, col).isFlagged() ? "Flag placed" : "Flag removed";
                System.out.println("🚩 " + action + " at (" + (row + 1) + ", " + (col + 1) + ").");
            } else {
                System.out.println("Cell is already revealed; flag unchanged.");
            }
            printBoard();
        } catch (GameOverException e) {
            printGameOver(e);
            return true;
        } catch (InvalidCoordinateException e) {
            System.out.println(YELLOW + "⚠ " + e.getMessage() + RESET);
        }
        return false;
    }

    private boolean handleUndo() {
        try {
            boolean used = engine.useUndo();
            if (used) {
                System.out.println(CYAN + "↩ Undo used! A safe cell has been revealed for you." + RESET);
                printBoard();
            } else {
                String reason = engine.isUndoAvailable()
                        ? "No unflagged safe cell available. Your undo token is kept."
                        : "No undo token available. Collect a 🎁 Bonus to get one.";
                System.out.println(YELLOW + "⚠ " + reason + RESET);
            }
        } catch (GameOverException e) {
            printGameOver(e);
            return true;
        }
        return false;
    }

    private void printGameOver(GameOverException result) {
        printBoard();
        if (result.isWon()) {
            System.out.println(GREEN + BOLD + "\n🏆  " + result.getMessage() + RESET);
            printWinSummary();
        } else {
            System.out.println(RED + BOLD + "\n💥  " + result.getMessage() + RESET);
            printLossSummary();
        }
    }

    // ── board rendering ───────────────────────────────────────────────────────

    private void printBoard() {
        int rows = engine.getSettings().getRows();
        int cols = engine.getSettings().getCols();

        System.out.println();

        // Column header
        System.out.print("     ");
        for (int c = 0; c < cols; c++) {
            System.out.printf("%3d", c + 1);
        }
        System.out.println();

        // Top border
        System.out.print("    +");
        System.out.print("---".repeat(cols));
        System.out.println("+");

        // Rows
        for (int r = 0; r < rows; r++) {
            System.out.printf("%3d |", r + 1);
            for (int c = 0; c < cols; c++) {
                try {
                    CellView cell = engine.getCell(r, c);
                    System.out.print(" " + styledCell(cell) + " ");
                } catch (InvalidCoordinateException e) {
                    System.out.print(" ? ");
                }
            }
            System.out.println("|");
        }

        // Bottom border
        System.out.print("    +");
        System.out.print("---".repeat(cols));
        System.out.println("+");
    }

    private String styledCell(CellView cell) {
        if (cell == null) return "·";   // safety: cell not yet initialised
        if (cell.isFlagged() && !cell.isRevealed()) return YELLOW + "F" + RESET;
        if (!cell.isRevealed())                      return "·";

        return switch (cell.getType()) {
            case "MINE", "TRAP" -> RED + cell.getRevealedSymbol() + RESET;
            case "BONUS" -> GREEN + cell.getRevealedSymbol() + RESET;
            case "NORMAL" -> {
                int d = cell.getAdjacentDanger();
                String colour = (d >= 1 && d <= 8) ? DIGIT_COLOURS[d] : RESET;
                yield d == 0 ? " " : colour + d + RESET;
            }
            default -> cell.getRevealedSymbol();
        };
    }

    // ── status bar ────────────────────────────────────────────────────────────

    private void printStatusBar() {
        GameSettings settings = engine.getSettings();

        StringBuilder sb = new StringBuilder();
        sb.append(BOLD).append("── ").append(engine.getPlayerName()).append(RESET);
        sb.append("  |  💣 Flag estimate: ").append(engine.getUnflaggedMineEstimate());
        sb.append("  |  Score: ").append(engine.getScore());

        if (settings.isLivesEnabled() || settings.isBonusesEnabled()) {
            sb.append("  |  ❤ ").append(engine.getLives());
        }
        if (engine.isTimerRunning()) {
            if (settings.isTimeLimitEnabled()) {
                long rem = engine.getRemainingSeconds();
                String colour = rem <= 30 ? RED : (rem <= 60 ? YELLOW : GREEN);
                sb.append("  |  ⏱ ").append(colour).append(engine.getFormattedRemaining()).append(RESET);
            } else {
                sb.append("  |  ⏱ ").append(engine.getFormattedElapsed());
            }
        }
        if (engine.isUndoAvailable()) sb.append("  |  ↩ UNDO READY");

        System.out.println(sb);
    }

    // ── result & summary ──────────────────────────────────────────────────────

    private void printResultMessage(RevealResult result) {
        String msg = result.getMessage();
        switch (result.getOutcome()) {
            case MINE    -> System.out.println(RED    + "  " + msg + RESET);
            case TRAP    -> System.out.println(RED    + "  " + msg + RESET);
            case BONUS   -> System.out.println(GREEN  + "  " + msg + RESET);
            case FROZEN  -> System.out.println(CYAN   + "  " + msg + RESET);
            case FLAGGED -> System.out.println(YELLOW + "  " + msg + " (use 'flag "
                    + (result.getRow() + 1) + " " + (result.getCol() + 1) + "')." + RESET);
            default      -> {}   // normal reveals are silent
        }
    }

    private void printWinSummary() {
        System.out.println();
        System.out.println("  Final score : " + engine.getScore());
        System.out.println("  Time taken  : " + engine.getFormattedElapsed());
        if (engine.getSettings().isLivesEnabled() || engine.getSettings().isBonusesEnabled())
            System.out.println("  Lives left  : " + engine.getLives());
    }

    private void printLossSummary() {
        System.out.println();
        System.out.println("  Score so far : " + engine.getScore());
        System.out.println("  Survived for : " + engine.getFormattedElapsed());
    }

    private boolean offerReplay() {
        System.out.println();
        boolean replay = readYesNo("Play again? [y/n]: ");
        if (!replay) {
            System.out.println("Thanks for playing! 👋");
        }
        return replay;
    }

    // ── help screen ──────────────────────────────────────────────────────────

    private void printHelp() {
        System.out.println();
        System.out.println(BOLD + "── Commands ────────────────────────────────" + RESET);
        System.out.println("  reveal <row> <col>   Reveal a cell   (aliases: r, open, o)");
        System.out.println("  flag   <row> <col>   Toggle flag     (alias:  f)");
        System.out.println("  undo                 Use undo token  (if available)");
        System.out.println("  help                 Show this help  (aliases: h, ?)");
        System.out.println("  quit                 Exit the game   (alias:  q)");
        System.out.println();
        System.out.println(BOLD + "── Board Symbols ───────────────────────────" + RESET);
        System.out.println("  ·   Hidden cell");
        System.out.println("  F   Flagged cell (protected from accidental reveal)");
        System.out.println("  1-8 Number of adjacent mines + traps");
        System.out.println("  (space) Empty — no dangerous neighbours");
        System.out.println("  *   Mine  (revealed after game ends)");
        System.out.println("  T   Trap  (revealed after game ends)");
        System.out.println("  B   Bonus cell collected");
        System.out.println();
        System.out.println(BOLD + "── Tips ─────────────────────────────────────" + RESET);
        System.out.println("  • Coordinates are 1-indexed (top-left is row 1, col 1).");
        System.out.println("  • Flag all suspected mines before revealing adjacent cells.");
        System.out.println("  • Bonus cells grant: extra life | safe reveal | undo token.");
        System.out.println("  • Trap effects: lose life | expose a mine | freeze next move.");
    }

    // ── input helpers ─────────────────────────────────────────────────────────

    /**
     * Reads an integer in [min, max] from stdin, re-prompting on bad input.
     */
    private int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            try {
                int v = Integer.parseInt(scanner.nextLine().trim());
                if (v >= min && v <= max) return v;
                System.out.println(YELLOW + "  Please enter a number between "
                        + min + " and " + max + "." + RESET);
            } catch (NumberFormatException e) {
                System.out.println(YELLOW + "  Invalid input — please enter a number." + RESET);
            }
        }
    }

    private boolean readYesNo(String prompt) {
        while (true) {
            System.out.print(prompt);
            String ans = scanner.nextLine().trim().toLowerCase();
            if (ans.equals("y") || ans.equals("yes")) return true;
            if (ans.equals("n") || ans.equals("no"))  return false;
            System.out.println(YELLOW + "  Please enter 'y' or 'n'." + RESET);
        }
    }
}
