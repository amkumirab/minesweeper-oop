# What changed after the OOP audit

Use this guide to explain the design, not to memorize a list of patterns. Start with F3, then demonstrate F1 and F2. The [revised audit](OOP_AUDIT.md) lists the original and updated scores and evidence. The [oral exam guide](OOP_ORAL_EXAM.md) has questions and rehearsal exercises. The [code-freeze report](OOP_CODE_FREEZE.md) records the final follow-up and exact verification.

## F3 in one example: Who may open this tile?

**Before:** Imagine putting a hidden NormalCell into a Board. A caller could keep the reference, flag it, and call the no-argument `reveal()`. The tile was now flagged and revealed; Board still thought zero safe cells had opened. The fields were private, but the *rules between objects* were not protected.

**After:** Installing the tile establishes exclusive membership. The board rejects nulls, out-of-range coordinates, mismatched positions and tiles that belong to another board. An object overload also checks identity: a different object at the same coordinates is not your game's tile. Replacing a tile detaches the old instance; invalid placements leave the previous instance intact. Installed safe tiles cannot be imported already open. A hidden bonus, mine or trap whose detached effect has already been spent cannot be imported as fresh. An exposed but untriggered detached hazard is still allowed.

The ownership key is a small cross-package mechanism. [Board:27](../src/minesweeper/model/Board.java#L27) can be named in a signature, but only Board can construct a key and its instance stays private. Cell checks that it received *its* owner's instance; passing the Board reference alone would not prove the call originated there. Keep this distinction in mind:

| Request | Allowed path | What changes |
|---|---|---|
| Open an installed safe or dangerous tile in a move | [Board:80](../src/minesweeper/model/Board.java#L80) → [Cell:63](../src/minesweeper/model/cell/Cell.java#L63) → [Cell:102](../src/minesweeper/model/cell/Cell.java#L102) | Shared guards and argument validation first, then opening and the subtype's effect. A bonus or a mine still has different behavior at runtime. |
| Show hazards on loss or expose one eligible mine | [Board:267](../src/minesweeper/model/Board.java#L267) / [Board:279](../src/minesweeper/model/Board.java#L279) | Changes display state and clears flags without damage, rewards or extra safe progress. |
| Open a detached display fixture | [Cell:113](../src/minesweeper/model/cell/Cell.java#L113) or no-argument reveal | Effect-free. It cannot leave the object both flagged and revealed. The no-argument operation retains its duplicate-open exception. |

**Why remove counters?** A stored “revealed safe” integer duplicates what the tile states already say. [Board:231](../src/minesweeper/model/Board.java#L231) checks the populated grid, stops at the first closed safe tile, and requires at least one safe tile. A complete game has at most 900 tiles, so a bounded scan is simpler than keeping multiple code paths and replacements synchronized. Explodable marks danger; reward tiles are safe without having to be instances of BonusCell. [NormalCell:47](../src/minesweeper/model/cell/NormalCell.java#L47) also restricts changes to installed number clues. No equivalent rule is hidden only in the UI.

Raw callers can still use live cells to flag or unflag; an already-open cell cannot be flagged. Protected hooks are trusted; override `onReveal` for gameplay and do not invoke the hook directly. The raw Board is still a mutable model and can be configured through `setCell`. A caller constructing a standalone layout should populate it and call `calculateAdjacentCounts()` before play and again after manual layout edits. Neighbour queries require an in-bounds origin. This is a trusted model API; the game does not expose a mutable Board to its UIs. Custom cell writers must respect the interface/outcome semantics. We did not attempt to sandbox arbitrary subclass code.

The Board–Cell link is composition while installed (exclusive logical ownership), not a guarantee of simultaneous garbage collection. Settings are a shared association. Aggregation requires a separate whole–part relationship with non-exclusive ownership; none is convincingly demonstrated here.

## Findings and implementation index

| Finding / status | Before → after and the principle | Methods and evidence |
|---|---|---|
| F1 · Resolved | “Flag toggled” even when nothing changed → return whether the action changed state; console chooses accurate wording. Separates rule from presentation. | [Board:178](../src/minesweeper/model/Board.java#L178), [GameEngine:178](../src/minesweeper/engine/GameEngine.java#L178), [ConsoleUI:247](../src/minesweeper/ui/ConsoleUI.java#L247), [ConsoleInputTests:12](../tests/minesweeper/ConsoleInputTests.java#L12). |
| F2 · Resolved | Two-step construction could leave a null grid and timer → constructor and reset share one private session setup. A complete idle state is still not a generated board. | [GameEngine:43](../src/minesweeper/engine/GameEngine.java#L43), [GameEngine:62](../src/minesweeper/engine/GameEngine.java#L62), [GameEngine:66](../src/minesweeper/engine/GameEngine.java#L66), [EngineLifecycleTests:41](../tests/minesweeper/engine/EngineLifecycleTests.java#L41). |
| F3 · Resolved for stock cells and supported gameplay | Mismatched, aliased or spent cells could disrupt progress → exclusive installation, fresh effects, input validation before mutation and derived counts. | [Board.setCell](../src/minesweeper/model/Board.java#L52), [Cell.revealOnBoard](../src/minesweeper/model/cell/Cell.java#L63), [BonusCell.collect](../src/minesweeper/model/cell/BonusCell.java#L65), [Board.isComplete](../src/minesweeper/model/Board.java#L231), [BoardInvariantTests](../tests/minesweeper/BoardInvariantTests.java#L83). The protected hooks and raw flagging remain trusted rather than locked down. |
| F4 · Resolved | Console could go negative while Swing clamped → both display max(0, configured mines − flags); extra flags remain legal. Neither view calls it an actual mine count. | [GameEngine:350](../src/minesweeper/engine/GameEngine.java#L350), [ConsoleUI:354](../src/minesweeper/ui/ConsoleUI.java#L354), [SwingUI:326](../src/minesweeper/ui/SwingUI.java#L326). Swing preserves its digits and adds a tooltip and accessible name. |
| F5 · Partially resolved | Three repeated placement loops and duplicate setup definitions → one placement pass and one set of preset definitions and validation; console owns its command hint. | [GameEngine:274](../src/minesweeper/engine/GameEngine.java#L274), [GameEngine:228](../src/minesweeper/engine/GameEngine.java#L228), [GameSettings:22](../src/minesweeper/engine/GameSettings.java#L22), [ConsoleUI:103](../src/minesweeper/ui/ConsoleUI.java#L103), [SetupDialog:128](../src/minesweeper/ui/SetupDialog.java#L128). The engine still creates known cell classes and returns UI-neutral messages. No alternate generator or translation layer is needed today. |
| F6 · Resolved | Strings only worked if producer and consumer agreed on spelling → typed pending Debuff values. A list preserves order and duplicates; removing one item returns whether anything was consumed. | [Debuff:4](../src/minesweeper/model/Debuff.java#L4), [Player:74](../src/minesweeper/model/Player.java#L74), [TrapCell:88](../src/minesweeper/model/cell/TrapCell.java#L88), [PlayerTests:43](../tests/minesweeper/PlayerTests.java#L43). |
| F7 · Partially resolved | Time tests wrote private timestamps, and builder/placement boundaries lacked permanent regressions → inject a clock, add tests, make the active fixtures deterministic, add an explicit first-click-win case, and correct the README, oral guide and UML. | [GameTimer:27](../src/minesweeper/engine/GameTimer.java#L27), [GameTimer:49](../src/minesweeper/engine/GameTimer.java#L49), [TimeLimitTests:62](../tests/minesweeper/engine/TimeLimitTests.java#L62), [GameSettingsTests:7](../tests/minesweeper/engine/GameSettingsTests.java#L7), [GeneratedBoardTests:35](../tests/minesweeper/engine/GeneratedBoardTests.java#L35). Some private GUI/console harness reflection remains; public production methods were not added solely to reach window internals. |
| F8 · Resolved | An immutable hidden snapshot still exposed the real type → hidden contents are masked. A later revealed snapshot has the real symbol and clue; old snapshots stay unchanged. | [CellView:16](../src/minesweeper/engine/CellView.java#L16), [EncapsulationTests:85](../tests/minesweeper/EncapsulationTests.java#L85), [EncapsulationTests:134](../tests/minesweeper/EncapsulationTests.java#L134). |

Alongside these entry points, `test.bat` and `test.sh` run the three new test programs; existing test programs were updated to use the typed effects, board-owned exposure and revised public view. The original force-reveal assertions (no damage, flag removal, repeated safety and no safe progress) are retained through the supported board path. The loss test uses a known mine in a dense configuration rather than reading hidden information.

## Behavior and compatibility

- Both interfaces still support standard presets, custom dimensions, traps, bonuses, lives, time limit, safe-reveal token, restart, and the same victory rule. Standard presets are unchanged. Layouts remain random in normal play.
- Both setup screens now offer the shared special-cell budget, with 1–10 lives and 30–600 seconds in the UIs. The Builder's game-rule validation still governs the combined capacity and does not impose those UI convenience maxima on Java callers. Console re-prompts on invalid combinations instead of switching silently to defaults. Swing custom time may be selected in one-second increments.
- Java clients should recompile. `toggleFlag` now returns boolean; callers may still ignore it. Use `getUnflaggedMineEstimate()` instead of `getRemainingMineCount()`. Do not call the removed `setTotalSafeCells`. The board computes totals from installed cells. Place a cell that matches the requested coordinate and open it via Board. For installed normal clues use the board's calculation rather than individual adjacency setters. Supply `Debuff` values rather than strings. Hidden CellView properties now return sentinels.
- A flag count is only a guess. Undo is still a safe reveal, not rollback. No new UI framework, dependency, factory hierarchy or database was added.

- For a direct detached effect, pass a non-null player. A safe-reveal bonus also requires a non-null board. Null bonus/trap types are rejected in constructors; invalid arguments do not open or spend eligible stock cells. Lives saturate at the Java integer limit without imposing the setup UI's starting-life cap.

## What was verified?

| Check | Baseline | After |
|---|---|---|
| Windows Java 17 build | Passed | Passed |
| Functional tests | 77/77 | 102/102 cases/groups |
| Swing desktop tests | 7/7 | 7/7 |
| Generated layout/gameplay group | Not in the baseline test command | 192 seeded games: eight configurations × eight seeds × three first-click positions |
| Focused regressions | New flag-feedback, readiness, conflicting flag/open state and masked-view checks reproduced failures against their prior implementation | Passed with the fixes |

The generated suite checks exact counts, neighbour protection, flag persistence, real trap activation and expected life damage by trap type, safe progress, score, lives, victory and stopped time. Loss/timeout and UI behavior have dedicated suites. Fixed clocks and seeded layouts support repeatability, although independent safe-cell shuffles do not guarantee exact whole-game replay; the tests do not establish that every random layout is logically solvable without guessing. No official rubric or native Linux/macOS desktop run was verified.

## What to practise before presenting

1. Draw **UI → Engine → Board → Cell**. Label the engine's owned session objects and its shared settings. Explain why a tile can exist before installation but cannot be shared by two installed boards.
2. Trace one bonus click through `revealOnBoard`, the common guards and the actual override. Explain why an interface method, an overload and a runtime override are not the same thing.
3. Show a hidden snapshot, then a revealed one. Describe the difference between **immutability** (no write-back) and **information hiding** (no hidden kind or clue).
4. Defend the short board scan and one placement loop. Explain why the concrete generator and enum dispatch are deliberately simple, and where SRP, OCP and DIP still have limits.
5. Run `test.bat` and explain one regression in plain words: what the old version got wrong, what the new assertion observes, and why it is not tied to a private field.
