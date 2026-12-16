# 💣 Minesweeper — Extended Edition

A feature-rich Minesweeper game with Swing and console interfaces, built with Java 17 and no external dependencies. It includes safe first-click generation, configurable difficulty, traps, bonuses, lives, undo support, and an optional time limit.

---

## Quick Start

### Windows

```bat
compile.bat
run.bat

REM Optional — run the console interface
run.bat --console
```

### Linux / macOS

```bash
# 1 — compile
bash compile.sh

# 2 — run the Swing interface
bash run.sh

# Optional — run the console interface
bash run.sh --console
```

Or manually:
```bash
javac -encoding UTF-8 -d out -sourcepath src $(find src -name "*.java")
java -cp out minesweeper.Main
```

---

## Tests

Run the dependency-free regression suite with JDK 17 or newer:

```bat
test.bat
```

On Linux / macOS:

```bash
bash test.sh
```

The tests cover cell effects, repeated and flagged reveals, flood-fill safety,
first-click generation, Freeze handling, a custom reward cell, and player move
history (defensive copies, newest-first order, and the twenty-move limit).
They also cover time-limit polling, action rejection after timeout, and console
timeout handling. Custom dangerous cells are tested for neighbour counts,
flood-fill boundaries, and loss-time reveals without triggering their effects.
Force-reveal tests verify flag clearing and correct mine rendering in Swing.
Encapsulation tests check the public engine boundary, immutable cell snapshots,
read-only player/time queries, and rendering through cell views.
Undo tests cover blocked attempts, retrying after unflagging, missing tokens,
winning reveals, and console messages. Random safe-reveal tests verify actual
counts and protect flagged and special cells.
Console input tests cover end-of-input during setup, gameplay, and replay,
including after invalid input. The session exits with an `Input closed` message
instead of a stack trace; the scanner remains responsible only for reading input.
Engine lifecycle tests verify ready-on-construction state and reset after active play, loss, and victory.
Additional cases cover flag feedback, typed debuffs, tile ownership and placement,
settings boundaries, masked snapshots, and seeded gameplay across eight configurations.
A failing test makes the command exit with a nonzero status.
Compiled files stay in `out/`.

### Desktop GUI Tests

Run `gui-test.bat` on Windows or `bash gui-test.sh` on Linux / macOS with a
desktop display. These optional integration tests open real Swing windows and
close them automatically. They are separate from the regular headless suite.
They verify wins through normal clicks, flood fill, bonuses, and Undo; final
score text; OK and window-close dismissal; one dialog per game (including nested
events); reset for a new game; and no victory dialog on loss.
They also check that a 30x30 board fits the usable screen, scrolls to its last
cell, and keeps the status message visible. Bonus-only games are checked for a
visible life count before and after collecting Extra Life and taking mine damage.

---

## Project Structure

```
src/minesweeper/
├── Main.java                        ← entry point
├── interfaces/
│   ├── Revealable.java              ← abstraction: reveal behaviour
│   ├── Flaggable.java               ← abstraction: flag behaviour
│   ├── Explodable.java              ← abstraction: dangerous cells
│   └── Rewardable.java              ← abstraction: rewarding cells
├── model/
│   ├── BonusType.java               ← enum: EXTRA_LIFE | REVEAL_SAFE_CELLS | UNDO_LAST_MOVE
│   ├── Debuff.java                  ← enum: pending trap effects
│   ├── Player.java                  ← lives, score, debuffs, move history
│   ├── Board.java                   ← generic Board<T extends Cell>
│   └── cell/
│       ├── Cell.java                ← abstract base class
│       ├── NormalCell.java          ← shows adjacent danger count
│       ├── MineCell.java            ← implements Explodable
│       ├── TrapCell.java            ← implements Explodable (3 trap effects)
│       └── BonusCell.java           ← implements Rewardable (3 bonus types)
├── engine/
│   ├── CellView.java                ← immutable cell display snapshot
│   ├── GameSettings.java            ← immutable config + Builder pattern
│   ├── GameState.java               ← enum: NOT_STARTED → IN_PROGRESS → WON/LOST
│   ├── GameTimer.java               ← elapsed time + countdown
│   ├── RevealResult.java            ← value object returned by GameEngine
│   └── GameEngine.java              ← core orchestrator (composition)
├── exceptions/
│   ├── CellAlreadyRevealedException ← unchecked
│   ├── InvalidCoordinateException   ← checked
│   ├── GameOverException            ← checked (won/lost flag)
│   └── InvalidGameSettingsException ← checked
└── ui/
    ├── CellButton.java              ← graphical cell rendering
    ├── SetupDialog.java             ← graphical game configuration
    ├── SwingUI.java                 ← Swing event handling and layout
    └── ConsoleUI.java               ← console input, rendering, game loop
```

---

## Architecture

### Core Design

| Concept | Where | Purpose |
|---|---|---|
| **Encapsulation** | `GameEngine`, `CellView`, `Cell`, `Player`, `Board` | Public engine queries expose immutable values, not live mutable objects. UIs perform gameplay changes through engine actions. |
| **Abstraction** | `Cell` (abstract class) + all four interfaces | Cells share a common reveal contract; interfaces describe capabilities such as exploding, rewarding, and flagging. UIs read `CellView` instead of the implementation. |
| **Inheritance** | `NormalCell`, `MineCell`, `TrapCell`, `BonusCell` all extend `Cell` | Common reveal guards, flag logic, and string conversion live once in the base class. |
| **Polymorphism — Overriding** | `onReveal(Player,Board)`, `getRevealDescription()`, `getRevealedSymbol()`, `getType()` | Each subclass applies its own gameplay effect and supplies its description and display symbol. |
| **Polymorphism — Overloading** | `Board.reveal(int,int,Player)` / `Board.reveal(T,Player)` and `Cell.reveal()` / `Cell.reveal(Player,Board)` | Reveal by coordinates or by cell reference; distinguish effect-free reveals from gameplay reveals. |
| **Polymorphism — Parametric** | `Board<T extends Cell>` | The board is generic — it can hold `Cell` or any subtype, keeping it reusable. |
| **String conversion** | `Cell.toString()` | Provides a text representation of a cell; the UIs use their own styled rendering. |

### Extensibility and Composition

| Concept | Where | Purpose |
|---|---|---|
| **Composition** | `GameEngine`, `Board` | Engine owns `Board`, `Player` and `GameTimer`, and retains caller-supplied immutable `GameSettings` as an association. Each installed cell has a single board owner. |
| **Subtyping / Multityping** | `MineCell extends Cell` and implements `Explodable`; `BonusCell extends Cell` and implements `Rewardable` | A cell can inherit shared cell behavior while also implementing an additional capability. |
| **Extensibility** | `TrapCell.TrapEffect` enum; `BonusType` enum; `Rewardable` / `Explodable` interfaces | Interfaces provide extension points for new cell capabilities; enum-based effects remain simple and explicit to update. |

### Supporting Techniques

| Requirement | Implementation |
|---|---|
| **Custom exceptions** | `GameOverException`, `InvalidCoordinateException`, `CellAlreadyRevealedException`, `InvalidGameSettingsException` — each has a clear, specific meaning. |
| **Modularity** | `interfaces/`, `model/`, `engine/`, `exceptions/`, `ui/` — the UI uses the engine API; the model and its capability interfaces collaborate directly. |
| **Reusability** | `Cell` supports compatible new effects. `Board<T>` supports subtypes within this game; generation needs an edit for new generated kinds. `GameTimer` has no board dependency. |
| **Template Method** | `Cell.revealOnBoard()` is `final` and checks ownership. Its shared algorithm guards and marks the cell before dispatching to `onReveal(Player,Board)`. |
| **Builder pattern** | `GameSettings.Builder` produces valid, immutable settings or throws `InvalidGameSettingsException` before a bad state can exist. |

### Read-only Engine API

A new engine is ready for queries and flags immediately. The first accepted
reveal still generates the layout and starts the timer. Both UIs use the same API:

- `getCell(row, col)` returns a new immutable `CellView`, not a live `Cell`.
  Its private final fields contain only primitive values and strings. A saved
  view stays unchanged; query again after an action to display the current state.
  A hidden tile has type `HIDDEN`, an empty symbol and a zero clue sentinel.
- `getPlayerName()`, `getLives()`, `getScore()`, and `isUndoAvailable()` return
  player information without exposing the mutable `Player`.
- `isTimerRunning()`, `getRemainingSeconds()`, `getFormattedElapsed()`, and
  `getFormattedRemaining()` expose time information without exposing `GameTimer`.
- Gameplay changes go through `revealCell()`, `toggleFlag()`, and `useUndo()`.

`getBoard()`, `getPlayer()`, and `getTimer()` have package-private access.
Callers outside `minesweeper.engine` must use the queries above rather than
mutating engine-owned objects. Engine regression tests live in that package so
they can prepare internal scenarios; the public-boundary tests live outside it.
The model remains mutable behind this boundary. Board checks placement and
controls opening installed cells; its progress is derived from the tiles.

Calling `initialise()` starts a fresh session: the engine stops its old
timer and replaces its owned player, board, and timer. The player name and
immutable settings are preserved; score, lives, tokens, debuffs, flags, elapsed
time, and move history return to their initial values.

---

## Game Features

### Standard Minesweeper
- Configurable board size (5×5 to 30×30)
- Beginner / Intermediate / Expert presets
- Flood-fill auto-reveal for empty cells
- Flag system to mark suspected mines
- Safe first click — the layout is generated on the first accepted reveal, before opening the cell

### Extended Features
| Feature | Description |
|---|---|
| 🪤 **Trap cells** | Three effects: _Lose a Life_, _Expose a random mine_, _Freeze your next move_ |
| 🎁 **Bonus cells** | Three rewards: _Extra Life_, _Reveal 3 safe cells_, _Undo token_ |
| ❤ **Lives system** | Multiple lives protect against mine and trap damage. Running out of lives causes a loss; a time limit can also end the game. Both interfaces show the current count when Lives or Bonuses is enabled, including lives earned from bonuses. |
| ⏱ **Time limit** | Countdown timer; losing when it hits zero |
| ↩ **Undo token** | Granted by a bonus; reveals one unflagged normal cell on demand; kept if none is available |
| 🏆 **Victory dialog** | Shows the final score once per game; dismissing it keeps the completed board visible |
| **Large boards** | A scrollable board keeps the header and status visible; the window fits the monitor's usable area |

The Undo token reveals a safe cell; it does not reverse a previous move or restore a lost life.

---

## Commands

```
reveal <row> <col>   — reveal a cell       (aliases: r, open, o)
flag   <row> <col>   — toggle a flag       (alias: f)
undo                 — use undo token
help                 — show commands
quit                 — exit
```

Coordinates are **1-indexed** (top-left = row 1, col 1). Flagging an open cell changes nothing. Both interfaces show a **flag estimate**: configured mines minus flags, floored at zero. It does not verify flags or decide victory. Hover over the Swing counter for its meaning.

Both setup screens use the same board bounds and presets. The Builder checks
that enabled specials fit outside a possible nine-cell first-click zone.
Invalid combinations are reported rather than silently starting a different game.

---

## Requirements

- Java 17 or higher (uses switch expressions and pattern matching for `instanceof`)
- No external libraries — pure Java SE

---

## Design Decisions

1. **Installed cells open through their owner.** The board uses a private ownership key. Detached effect-free operations clear a flag, but cannot open an installed cell. Placement rejects nulls, coordinate mismatches, shared tiles, spent effects and already-open safe tiles. The trusted raw model can still flag live cells and requires callers to recalculate clues after manual layout edits.
2. **`GameSettings` is immutable** — built via a `Builder` that validates all invariants before the object exists. Impossible to create an invalid settings object.
3. **Cell effects use dynamic dispatch.** Board calls the installed cell's final board entry point; the shared algorithm checks state and required inputs, opens the tile, and dispatches to `onReveal`. This is the supported gameplay hook; the public explosion and reward capabilities are for detached cells. Board derives victory from the actual open safe tiles (`Explodable` marks hazards), not from a caller-supplied total or a reveal counter.
4. **Board generation is deferred** to the first click — guaranteeing that the clicked cell and its in-bounds neighbours are ordinary tiles. If the first reveal opens every safe tile, it wins and stops the timer.
5. **`GameOverException` is a checked exception** — callers must catch or declare it. The supplied UIs catch it to present both wins and losses.
6. **Freeze applies to valid reveals** — out-of-bounds, flagged, and already-revealed targets leave the pending Freeze effect untouched. A valid attempt consumes one typed Freeze effect and skips the direct reveal; the message reports whether an unflagged normal cell was actually revealed instead. If none is available, the target stays hidden and can be tried again.
7. **Move history stays encapsulated** — `Player.peekLastMove()` returns a defensive copy, so changing the returned coordinates cannot change the player's stored move. The history keeps the newest twenty moves; `Deque.removeLast()` removes the oldest directly without rebuilding the collection or using an extra loop.
8. **The engine owns time-limit enforcement** — `GameEngine.checkTimeLimit()` ends an expired active game without performing a move. Reveal, flag, and undo actions check it before changing gameplay state. The timer uses monotonic elapsed time. Swing polls it on timer ticks; the console checks it after reading each input line, including help and blank input. The console waits for input rather than running a background thread. Unstarted and finished games are unchanged by polling.
9. **`Explodable` identifies dangerous cells** — the board includes custom implementations in neighbour danger totals and reveals them on loss without calling `explode()`. Mine and trap counts retain their existing meanings; other dangerous cells contribute separately to the total. UI-specific styling uses the type names carried by `CellView`.
10. **Effect-free exposure clears the flag** — Board can expose hazards on loss without applying gameplay effects; the standalone `Cell.forceReveal()` is only for detached cells. Clearing the flag in the model keeps text and Swing rendering consistent, including dangerous cells exposed on loss.
11. **The engine owns mutable game state** — public queries return scalar values or detached `CellView` objects. Neither UI receives the live board, player, timer, or cells. The view stores the cell's polymorphic symbol; each UI keeps its own styling, with the symbol as the fallback for custom cell types.
12. **Undo consumes a token only after a successful reveal** — `Board.revealRandomSafeCells(count, player)` returns the number actually revealed, up to the requested count. Flagged, revealed, and special cells are excluded; a nonpositive count returns zero. `GameEngine.useUndo()` returns false without consuming the token when no eligible cell is available. On success, it consumes the token before checking for a win. Both UIs distinguish a blocked reveal from a missing token. The board reports the operation's result; the engine owns the token policy.
13. **Victory feedback belongs to the UI** — `GameEngine` keeps the existing win condition and game-ending event. Swing refreshes the completed board and stops its timer before showing a modal `JOptionPane` with the final score. A private per-game flag is set before opening the dialog, because modal dialogs process nested events; this prevents duplicate congratulations. Starting a new game resets that flag. Dismissing the dialog does not restart the game.

`toggleFlag(int, int)` can throw `GameOverException` when time expires, in addition
to `InvalidCoordinateException` for invalid coordinates. Both interfaces handle
that game-ending event. Its boolean return reports whether a flag changed. In an expired game, timeout takes precedence over
coordinate validation, so invalid input cannot postpone the loss.

## Study notes

- [OOP audit and class diagram](docs/OOP_AUDIT.md)
- [Oral exam questions and exercises](docs/OOP_ORAL_EXAM.md)
- [Before-and-after implementation report](docs/OOP_IMPROVEMENTS.md)
- [Final stabilization and code-freeze report](docs/OOP_CODE_FREEZE.md)
