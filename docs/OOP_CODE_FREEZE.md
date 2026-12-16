# Minesweeper: final stabilization and code freeze

Scope: the fixes called out in the [independent final review](OOP_FINAL_REVIEW.md), applied to the working tree based on `1b648f8`. The review remains a record of the pre-fix snapshot. Stabilization changed no feature, layout, appearance setting, or winning rule and introduced no dependency or pattern.

## Findings closed and trade-offs accepted

| Review finding | Status | Before → after and verification |
|---|---|---|
| F1: flag feedback; random console fixture | Resolved | A valid first-click win could take the old test to replay before the intended flag command. The revised fixture flags the guaranteed-safe (1,2) before opening (1,1). It confirms ordered feedback, no false flag success on the open square, no replay, and normal quit. The separate hidden-cell fixture asserts placement before removal. Console rules did not change. |
| F2: lifecycle; random active-state fixture | Resolved | A first accepted corner reveal does not always leave a running timer. The fixture now flags the guaranteed-safe (0,1) before opening (0,0), then checks active state, running timer and the still-closed safe neighbour. With no such flag, Beginner seed `12486` still opens 71 safe tiles in a single action. A separate test verifies the terminal win event, state, timer start/stop and scoring exactly once. |
| F3: hidden spent cells | Resolved for stock cells | A detached bonus could be collected and a mine/trap triggered while hidden, then installed as if unused. Placement now rejects spent rewards and triggered `Explodable` cells before releasing the resident. Tests assert resident identity, ownership, flag, progress and continued play. An untriggered hazard opened only for display may still be installed without damage. |
| F3: null configuration and invalid effect arguments | Resolved for stock cells | Null bonus/trap enum values failed late; direct invalid calls could mark effects consumed; a safe-reveal bonus without a board could open before failing. Constructors reject null types. An eligible reveal validates before opening; detached effect paths validate before consumption. Tests check unchanged state and successful retries, including a safe-reveal bonus on a real board. |
| F3: model authority and extension | Accepted boundary, documented | The ownership key gates normal installed opening, clue updates and membership; stock installed capabilities reject direct play. UI consumers receive immutable masks/snapshots. Raw `Board` can provide live cells, and raw flags and trusted protected hooks are not secured by the key. `onReveal` is the supported gameplay override; overriding only a detached capability does not change the stock hook. No subclass rollback or sandbox was added. |
| F3: neighbour origin and manual layout edits | Resolved / explicit contract | An off-board origin used to return incidental in-bounds neighbours. It now fails immediately with `IllegalArgumentException`. Direct get/set/reveal still use their checked coordinate exception. A caller editing a manual layout invokes `calculateAdjacentCounts()` again before using clues or revealing. Tests check both the origin and refreshed clues; generated games already calculate after placement. |
| Life-count overflow | Resolved | An extra life at `Integer.MAX_VALUE` wrapped negative. The counter now saturates at that representable bound, retains life and still grants reward points. The cap is not the starting-life setting. |
| F4, F6, F8 | Remain resolved | The shared nonnegative flag estimate, typed duplicate-preserving debuffs and masked immutable cell views were retained. Existing assertions still pass. |
| F5: remaining concrete responsibilities | Intentionally deferred | The engine still selects stock cell types and supplies neutral result text. Existing composition, concrete generation and partial SRP/OCP/DIP remain an economical fit. No alternative generator is required. |
| F7: coverage and reproducibility | Requested gaps resolved; bounded limitations remain | Added deterministic first-click and raw-model regressions; fixed active fixtures. The generated test now expects damage from each trap's configured effect instead of taking the engine's life delta as its expectation. Layout is seeded; independent safe-reveal shuffle does not guarantee an exact whole-game replay. Existing limited reflection in GUI/console tests and console time checks on input remain. |
| Academic explanations, UML, and drills | Resolved | Steps 3–5 now trace the real bonus path, and step 6 distinguishes the regular reward from the additional victory bonus. Corrected relevant source anchors, restored Q45–46 to the table, aligned the drill keys with deterministic assertions, and separated composition, association and the absence of distinct domain aggregation. |

## Changed files and regression locations

| File | Stabilization change |
|---|---|
| `src/minesweeper/model/Board.java` | `setCell` rejects spent occupants before changing membership; `getNeighbourCoords`, `validateCoords` and `isInBounds` share bounds logic; `calculateAdjacentCounts` documents manual-edit responsibility. |
| `src/minesweeper/model/cell/Cell.java` | `revealWithEffect` calls the `validateRevealBoard` preflight before opening. `onReveal` documents the trusted extension point. The final installed entry point and owner key remain. |
| `src/minesweeper/model/cell/BonusCell.java` | Constructor validates `BonusType`; `validateRevealBoard` requires a board only for REVEAL_SAFE_CELLS; `collect` validates direct/hook inputs before consumption. |
| `src/minesweeper/model/cell/MineCell.java` and `TrapCell.java` | `detonate` and `triggerEffect` validate the player before triggering; the trap constructor validates `TrapEffect`. Direct `explode` remains detached-only. |
| `src/minesweeper/model/Player.java` | `gainLife` saturates at the representable upper bound. |
| `src/minesweeper/engine/GameEngine.java`, `GameSettings.java`, `src/minesweeper/ui/SwingUI.java`, `src/minesweeper/interfaces/Explodable.java`, `Rewardable.java` | Comments only: explain session ownership vs configuration, Builder, UI-engine collaboration and detached capabilities. |
| `tests/minesweeper/engine/EngineLifecycleTests.java` | `ready` fixes the active fixture; `firstClickWin` checks terminal state, elapsed time with an injected clock, score and repeat behavior. |
| `tests/minesweeper/ConsoleInputTests.java` | `main` and `check` use a protected neighbour and ordered transcript expectations; no existing expected case removed. |
| `tests/minesweeper/BoardInvariantTests.java` | Seven cases added in `main`: spent installation; constructor types; missing players; safe-reveal board and retry; maximum lives; invalid neighbour origins; clue refresh and display-only hazard compatibility. |
| `tests/minesweeper/engine/GeneratedBoardTests.java` | `verifyGame` now compares trap damage against the configured effect and retains the final life-accounting check. |
| `README.md`, `docs/OOP_AUDIT.md`, `docs/OOP_IMPROVEMENTS.md`, `docs/OOP_ORAL_EXAM.md`, `docs/OOP_CODE_FREEZE.md` | Corrected contracts, design relationships, teaching trace and verification record. |

## Actual verification

Windows, Microsoft OpenJDK **17.0.20.1**. Clean output directory; compiled all **28 production** and **10 test** Java sources with `javac --release 17 -Xlint:all -encoding UTF-8`, no warnings. The pre-fix checkout plus the added tests failed as expected at the spent installation assertion; the seed-12486 win regression already passed with the existing game rule. The complete Windows functional script passed after the fix. The actual Windows Swing suite passed on the fresh Java 17 classes.

| Suite | Outcome |
|---|---:|
| RevealTests | 36/36 |
| PlayerTests | 8/8 |
| TimeLimitTests | 13/13 |
| EncapsulationTests | 8/8 |
| ConsoleInputTests | 14/14 |
| EngineLifecycleTests | 5/5 |
| BoardInvariantTests | 12/12 |
| GameSettingsTests | 5/5 |
| GeneratedBoardTests | 1/1 group; 192/192 scenarios |
| **Functional total** | **102/102 cases/groups** |
| VictoryDialogTests | **7/7** |

The two formerly unstable cases passed during **30 complete reruns of each of their suites**. The generated group covers eight configurations, eight seeds and three starting positions; the 192 scenarios are included in the one group, not added to 102. Reveal tests exercise all four stock cell types, repeated/flagged reveals and trusted custom cells. Swing tests exercise real Windows dialogs and check restart, wins, loss, lives and large-board layout; no visual redesign, pixel comparison, native Linux/macOS desktop run, manual input certification, or exhaustive random play is claimed.

## Compatibility and oral exam

- Both interfaces, presets, traps, bonuses, extra lives, time limit, Undo token, loss, and victory remain. A win still uses the terminal `GameOverException`; the bonus effect occurs before terminal processing. A regular EXTRA_LIFE gives one life and 10 points; as the last safe tile it also gives the separate 100-point victory bonus.
- Valid detached effects remain usable and do not themselves open the cell. Raw callers must pass a player; REVEAL_SAFE_CELLS also needs a board. Do not reuse a spent effect as a new resident. Recalculate installed clues after changing a manual layout and use in-bounds neighbour origins.
- Explain encapsulation with immutable `CellView` and the engine boundary, not with a claim that every raw model mutation is private. Explain composition as exclusive installed ownership and the session lifecycle, not garbage collection. Explain association with retained settings. Aggregation would require a non-exclusive whole–part relationship; there is no convincing separate domain example here.
- Explain abstract classes, inheritance and runtime overriding with `Cell` and `onReveal`; contrast overload resolution using the two `Board.reveal` signatures. Show the Template Method's validation → opening → effect path and the immutable settings Builder. Point to narrow capability interfaces, `Board<T extends Cell>`, collections, the player entity, access modifiers, shared class constants and per-instance state, and checked exceptions.
- Defend bounded SOLID claims: small interfaces, client-independent clock via `LongSupplier`, substitution for conforming cells; concrete generation and trusted hooks remain. The linear goal scan avoids mutable counter drift on a validated board of at most 900 tiles. No artificial structures needed for the exam.

**Verdict: READY FOR CODE FREEZE.** The reproduced defects are covered and pass, the legitimate first-move victory is preserved, and the remaining limitations are explicit design or verification boundaries rather than open freeze blockers.
