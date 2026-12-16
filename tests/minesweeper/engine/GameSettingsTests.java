package minesweeper.engine;

import minesweeper.exceptions.InvalidGameSettingsException;

/** Boundaries shared by all setup interfaces. */
public final class GameSettingsTests {
    public static void main(String[] args) throws Exception {
        GameSettings maximum = new GameSettings.Builder().rows(5).cols(5).mineCount(12)
                .trapsEnabled(true).trapCount(2).bonusesEnabled(true).bonusCount(2).build();
        check(maximum.getMineCount() + maximum.getTrapCount() + maximum.getBonusCount() == 16);
        rejects(new GameSettings.Builder().rows(5).cols(5).mineCount(16).trapsEnabled(true).trapCount(1));
        System.out.println("PASS: A 5x5 board accepts 16 specials but rejects 17");

        rejects(new GameSettings.Builder().mineCount(Integer.MAX_VALUE).trapsEnabled(true).trapCount(Integer.MAX_VALUE));
        System.out.println("PASS: Extreme inputs cannot overflow the special-cell budget");

        GameSettings disabled = new GameSettings.Builder().rows(5).cols(5).mineCount(16)
                .trapCount(Integer.MAX_VALUE).bonusCount(Integer.MAX_VALUE).maxLives(-1).timeLimitSeconds(-1).build();
        check(!disabled.isTrapsEnabled() && !disabled.isBonusesEnabled()
                && !disabled.isLivesEnabled() && !disabled.isTimeLimitEnabled());
        System.out.println("PASS: Disabled option values do not count against the rules");

        rejects(new GameSettings.Builder().rows(4));
        rejects(new GameSettings.Builder().cols(31));
        rejects(new GameSettings.Builder().livesEnabled(true).maxLives(0));
        rejects(new GameSettings.Builder().timeLimitEnabled(true).timeLimitSeconds(29));
        check(new GameSettings.Builder().rows(30).cols(30).mineCount(891)
                .timeLimitEnabled(true).timeLimitSeconds(30).build().getRows() == 30);
        System.out.println("PASS: Dimension, initial life and timer bounds are enforced");

        GameSettings.Builder builder = GameSettings.Preset.EXPERT.builder();
        GameSettings preset = builder.build();
        builder.rows(20);
        check(preset.getRows() == 16 && preset.getCols() == 30 && preset.getMineCount() == 99);
        check(GameSettings.expert().getRows() == 16 && GameSettings.intermediate().getMineCount() == 40
                && GameSettings.beginner().getMineCount() == 10);
        System.out.println("PASS: Presets share definitions and built settings are snapshots");
        System.out.println("5/5 settings tests passed.");
    }

    private static void rejects(GameSettings.Builder builder) throws Exception {
        try { builder.build(); }
        catch (InvalidGameSettingsException expected) { return; }
        throw new AssertionError("Invalid settings were accepted");
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Unexpected settings result");
    }
}
