package minesweeper;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import minesweeper.ui.ConsoleUI;

/** Tests the console session's input boundary using real input streams. */
public final class ConsoleInputTests {
    private ConsoleInputTests() {}

    public static void main(String[] args) {
        String setup = "Player\n1\nn\nn\nn\nn\n";
        StringBuilder replay = new StringBuilder("Player\n4\n5\n5\n1\nn\nn\nn\nn\n");
        for (int row = 1; row <= 5; row++) {
            for (int col = 1; col <= 5; col++) replay.append("reveal ").append(row).append(' ').append(col).append('\n');
        }
        List<Case> cases = List.of(
                new Case("EOF at the player name exits cleanly", "", true, "Enter your name"),
                new Case("EOF at difficulty exits cleanly", "Player\n", true, "Choice [1-4]"),
                new Case("EOF after invalid numeric input exits cleanly", "Player\nwrong\n", true, "Invalid input"),
                new Case("EOF at a yes/no prompt exits cleanly", "Player\n1\n", true, "Enable trap cells"),
                new Case("EOF at a feature count exits cleanly", "Player\n1\ny\n", true, "Number of traps"),
                new Case("EOF at custom settings exits cleanly", "Player\n4\n", true, "Rows [5-30]"),
                new Case("EOF during gameplay exits cleanly", setup, true, "Game started!"),
                new Case("EOF after invalid gameplay input exits cleanly", setup + "reveal x y\n", true, "Coordinates must be integers"),
                new Case("EOF at replay exits cleanly", replay.toString(), true, "Play again?"),
                new Case("Quit still exits normally", setup + "quit\n", false, "Thanks for playing!"),
                new Case("Hidden cell can be flagged and unflagged", setup + "flag 1 1\nflag 1 1\nquit\n", false,
                        "Flag placed at (1, 1).", "Flag removed at (1, 1).", "Thanks for playing!"),
                new Case("No success message when flagging an open cell", setup
                        + "flag 1 2\nreveal 1 1\nflag 1 1\nquit\n", false,
                        "Flag placed at (1, 2).", "already revealed; flag unchanged", "Thanks for playing!"),
                new Case("Flag estimate is labelled and cannot go below zero", setup
                        + "flag 1 1\nflag 1 2\nflag 1 3\nflag 1 4\nflag 1 5\nflag 1 6\n"
                        + "flag 1 7\nflag 1 8\nflag 1 9\nflag 2 1\nflag 2 2\nquit\n", false, "Flag estimate: 0"),
                new Case("Invalid setup is not replaced silently", "Player\n4\n5\n5\n16\ny\n1\nn\nn\nn\n"
                        + "2\nn\nn\nn\nn\nquit\n", false, "choose settings again"));
        int failures = 0;
        for (Case test : cases) {
            try {
                check(test);
                System.out.println("PASS: " + test.name());
            } catch (Exception | AssertionError error) {
                failures++;
                System.err.println("FAIL: " + test.name() + " - " + error);
            }
        }
        System.out.println((cases.size() - failures) + "/" + cases.size() + " console input tests passed.");
        if (failures != 0) throw new AssertionError("Console input regressions: " + failures);
    }

    private static void check(Case test) {
        InputStream originalInput = System.in;
        PrintStream originalOutput = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream captured = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(test.input().getBytes(StandardCharsets.UTF_8)));
            System.setOut(captured);
            new ConsoleUI().start();
        } finally {
            System.setIn(originalInput);
            System.setOut(originalOutput);
        }
        String text = output.toString(StandardCharsets.UTF_8);
        int start = 0;
        for (String feedback : test.feedback()) {
            int found = text.indexOf(feedback, start);
            if (found < 0) throw new AssertionError("Missing or out-of-order feedback: " + feedback);
            start = found + feedback.length();
        }
        if (test.name().equals("No success message when flagging an open cell")
                && (text.contains("Flag placed at (1, 1)") || text.contains("Flag removed at (1, 1)")
                || text.contains("Play again?"))) {
            throw new AssertionError("Flagging an open cell must not report success or reach replay");
        }
        if (text.contains("Input closed.") != test.eof()) throw new AssertionError("Unexpected EOF feedback");
        if (text.contains("Flag estimate: -") || text.contains("🚩 Flag toggled")) {
            throw new AssertionError("Console must not report an inconsistent flag state");
        }
    }

    private record Case(String name, String input, boolean eof, String... feedback) {}
}
