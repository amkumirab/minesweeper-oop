# Minesweeper: object-oriented design audit

**Verdict.** The four cell types and shared reveal algorithm remain useful and demonstrable. The follow-up fixes the confirmed flag-feedback and initialization defects, makes Board the authority for opening installed cells, and queries victory directly from safe tile state. Keep the design small: a new effect can use the existing hook, but new generated types still require edits to placement.

Reviewed on Windows with Java 17. Baseline: `1b648f8`; the “after” assessment describes the working-tree implementation. For the final stabilization and measured results, see [the code-freeze report](OOP_CODE_FREEZE.md). See [the oral guide](OOP_ORAL_EXAM.md) for practice and [the implementation report](OOP_IMPROVEMENTS.md) for the before/after walkthrough, changed-method index and compatibility notes.

## Scope and academic criteria

The application uses Java SE and Swing, no external runtime or test dependencies. The repository includes Windows and shell scripts, a README, 28 production Java files and 10 test programs. The entry point, console and Swing routes share one rules engine. The tests are Java programs with explicit assertions; counts are cases or groups, not a measured coverage percentage.

The original archive's README describes learning goals, not an official grading scheme. The available *OOP Topics -overthinking*, pp. 1–5, 9–10, 13–19 and *oop-revise*, “INFORMATION HIDING” and “Messaging,” support practising visibility, abstract data types, exceptions, relationships, polymorphism and SOLID. They do not require a database, interface constants or a fixed limit on loops. Java has primitives and no C++-style deterministic destructor.

## A move, end to end

1. [Main:18](../src/minesweeper/Main.java#L18) selects the console or starts Swing on the event-dispatch thread. [GameEngine:43](../src/minesweeper/engine/GameEngine.java#L43) creates a ready-to-query hidden board and an idle timer. `initialise()` is a reset.
2. [GameEngine:98](../src/minesweeper/engine/GameEngine.java#L98) checks terminal status, timeout and target validity. [GameEngine:274](../src/minesweeper/engine/GameEngine.java#L274) protects the first accepted cell and its in-bounds neighbours. The shuffled eligible positions are used for specials only; other normal placeholders stay in place, and existing flags survive.
3. [Board:80](../src/minesweeper/model/Board.java#L80) finds the installed cell. [Cell:63](../src/minesweeper/model/cell/Cell.java#L63) checks who owns it. [Cell:68](../src/minesweeper/model/cell/Cell.java#L68) guards the transition and calls `onReveal`; Java chooses the actual effect at runtime. Flood fill opens eligible ordinary cells only.
4. [Board:231](../src/minesweeper/model/Board.java#L231) asks whether every safe cell is open. [GameEngine:256](../src/minesweeper/engine/GameEngine.java#L256) stops the timer and records WON or LOST. Victory gives 100 points; loss exposes hazards without detonating them. [SwingUI:264](../src/minesweeper/ui/SwingUI.java#L264) presents the one-time victory dialog. Flags neither prove where mines are nor decide victory.

## Class map for a paper or Markdown diagram

Read from the two UIs through the engine into the board and cell family. This is a domain-level drawing, not an inventory of all widgets or enums.

```mermaid
classDiagram
    class Cell {
        <<abstract>>
        +revealOnBoard(player, board, access)
        #onReveal(player, board)
    }
    class Revealable {
        <<interface>>
    }
    class Flaggable {
        <<interface>>
    }
    class Explodable {
        <<interface>>
    }
    class Rewardable {
        <<interface>>
    }
    ConsoleUI --> GameEngine : issues actions
    SwingUI --> GameEngine : issues actions
    GameEngine *-- Board : owns session grid
    GameEngine *-- Player : owns session participant
    GameEngine *-- GameTimer : owns session clock
    GameEngine --> GameSettings : retains shared configuration
    Board "0..1" *-- "0..*" Cell : owns while installed
    GameEngine ..> CellView : creates masked snapshots
    Revealable <|.. Cell
    Flaggable <|.. Cell
    Cell <|-- NormalCell
    Cell <|-- MineCell
    Cell <|-- TrapCell
    Cell <|-- BonusCell
    Explodable <|.. MineCell
    Explodable <|.. TrapCell
    Rewardable <|.. BonusCell
```

Text key: filled diamond means logical ownership; a solid triangle means extends; a dashed triangle means implements. A plain arrow is a retained association and a dotted arrow a creation/use dependency. Multiplicities on the Board–Cell link describe installed membership; a generated game's board has exactly rows × columns residents. The Board–Cell edge describes installed ownership, not Java garbage collection: [Board:52](../src/minesweeper/model/Board.java#L52) accepts a detached object, but a second board may not attach it until the first releases it on replacement. A cell can still exist independently before or after attachment. In contrast, an immutable settings object may be retained concurrently by several engines. The source relationships and diagram syntax were inspected; no rendered GitHub preview is asserted.

## Concept-by-concept assessment

| Concept | Status after | Evidence, justification and oral prompt |
|---|---|---|
| Classes and objects | Correctly implemented | [MineCell:18](../src/minesweeper/model/cell/MineCell.java#L18) defines a type; [GameEngine:304](../src/minesweeper/engine/GameEngine.java#L304) makes separate objects. Why does one explosion not mark all mines triggered? |
| Constructors and initialization | Correctly implemented | [MineCell:23](../src/minesweeper/model/cell/MineCell.java#L23) initializes the base part via `super`; [GameEngine:43](../src/minesweeper/engine/GameEngine.java#L43) starts a complete idle session. Why can a new engine already answer queries? |
| Encapsulation and information hiding | Correctly implemented for the game boundary | [GameEngine:332](../src/minesweeper/engine/GameEngine.java#L332) provides masked values instead of a live cell. [Board:52](../src/minesweeper/model/Board.java#L52) and [Cell:91](../src/minesweeper/model/cell/Cell.java#L91) govern placement and opening. Raw model clients can still hold live references, flag them, and write trusted subclass hooks. Which invariant is stronger than fields being private? |
| Access modifiers | Correctly implemented | Private cell state, a protected effect hook [Cell:102](../src/minesweeper/model/cell/Cell.java#L102), package-private engine model queries and public engine actions distinguish audiences. Why can't a UI call `getBoard()`? |
| Abstraction and abstract classes | Correctly implemented | [Cell:22](../src/minesweeper/model/cell/Cell.java#L22) defines positions, state and a common algorithm but leaves its effect abstract. Why does an abstract type still need a constructor? |
| Inheritance | Correctly implemented | [TrapCell:21](../src/minesweeper/model/cell/TrapCell.java#L21) reuses real state and behavior. Why is a trap a Cell but an engine not a Board? |
| Interfaces | Correctly implemented | [Flaggable:7](../src/minesweeper/interfaces/Flaggable.java#L7) supplies flags; [Revealable:7](../src/minesweeper/interfaces/Revealable.java#L7) is detached, effect-free opening; [Explodable:9](../src/minesweeper/interfaces/Explodable.java#L9) is a hazard contract; [Rewardable:11](../src/minesweeper/interfaces/Rewardable.java#L11) declares rewards. Which interface does Board use to classify hazards? |
| Overloading / compile-time polymorphism | Correctly implemented | [Board:80](../src/minesweeper/model/Board.java#L80) and [Board:97](../src/minesweeper/model/Board.java#L97) use different signatures. The object overload verifies identity. Which overload is selected by the compiler? |
| Overriding / dynamic dispatch | Correctly implemented | [Cell:74](../src/minesweeper/model/cell/Cell.java#L74) invokes the effect override, e.g. [BonusCell:45](../src/minesweeper/model/cell/BonusCell.java#L45). The shared guards are not overridden. Which method is dynamically chosen? |
| Association | Demonstrated | The engine retains supplied immutable settings; more than one engine can share them. The UIs issue actions through an engine. |
| Composition | Demonstrated | The engine creates/replaces its session board, player and timer. [Board.setCell](../src/minesweeper/model/Board.java#L52) gives Board exclusive logical ownership of its installed cells, not control over Java object destruction. |
| Aggregation | No convincing separate domain example | Aggregation is a weaker whole–part relationship with independently existing, non-exclusively owned parts. A shared configuration reference alone does not establish that relationship. No hollow diamond is needed. |
| Static versus instance | Correctly implemented | [Player:17](../src/minesweeper/model/Player.java#L17) is one shared limit; every player's deque is separate. [GameSettings:167](../src/minesweeper/engine/GameSettings.java#L167) needs no settings receiver. What goes wrong with static player history? |
| final / immutability | Correctly implemented | [Cell:63](../src/minesweeper/model/cell/Cell.java#L63) cannot be overridden; [CellView:7](../src/minesweeper/engine/CellView.java#L7) and [GameSettings:13](../src/minesweeper/engine/GameSettings.java#L13) contain immutable stored values. Why isn't a final `List<Debuff>` immutable? |
| Generics / collections | Correctly implemented | [Board:18](../src/minesweeper/model/Board.java#L18) restricts element types. Its private array cast is localized. [Board:107](../src/minesweeper/model/Board.java#L107) uses a queue and visited set; [Player:79](../src/minesweeper/model/Player.java#L79) uses a deque. Why is Board of MineCell not a Board of Cell? |
| Exceptions | Correctly implemented | [InvalidCoordinateException:7](../src/minesweeper/exceptions/InvalidCoordinateException.java#L7), [InvalidGameSettingsException:7](../src/minesweeper/exceptions/InvalidGameSettingsException.java#L7) and [GameOverException:8](../src/minesweeper/exceptions/GameOverException.java#L8) are checked; [CellAlreadyRevealedException:7](../src/minesweeper/exceptions/CellAlreadyRevealedException.java#L7) is unchecked. What does a winning action throw instead of returning normal feedback? |
| Domain entity | Correctly implemented | [Player:29](../src/minesweeper/model/Player.java#L29) defines one session participant whose score and lives can change. Why isn't a snapshot of a tile an entity in the same sense? |
| SRP | Partially implemented | [Board:279](../src/minesweeper/model/Board.java#L279) owns effect-free exposure; [GameEngine:274](../src/minesweeper/engine/GameEngine.java#L274) still creates layouts as well as orchestrating turns. What concrete second generator would justify splitting it? |
| OCP | Partially implemented | [RevealTests:249](../tests/minesweeper/engine/RevealTests.java#L249) exercises an unknown class via the ordinary hook. Generation and bonus enum dispatch still know their current cases. Where can you add a behavior with no Board edit? |
| LSP | Correctly implemented for tested subtypes | [RevealTests:260](../tests/minesweeper/engine/RevealTests.java#L260) and [RevealTests:318](../tests/minesweeper/engine/RevealTests.java#L318) test a new danger in existing rules. A custom subtype must still honor its capability and outcome semantics. What misleading outcome could compile but break the contract? |
| ISP | Correctly implemented | Exploding and granting rewards are separate roles. [NormalCell:14](../src/minesweeper/model/cell/NormalCell.java#L14) needs neither no-op method. Why not put both in Cell? |
| DIP | Partially implemented | Board uses Explodable; [GameTimer:27](../src/minesweeper/engine/GameTimer.java#L27) uses a time supplier, with deterministic tests. Engine still constructs its concrete cells and both UIs depend on a real engine. Why is clock injection useful but a factory for every cell not necessary? |
| Separation, coupling and cohesion | Partially implemented | [ConsoleUI:381](../src/minesweeper/ui/ConsoleUI.java#L381) owns its command syntax; [GameSettings:22](../src/minesweeper/engine/GameSettings.java#L22) centralizes the settings. Effects still call Player/Board; the engine still produces short UI-neutral messages. Why is the console hint not a game rule? |
| Template Method | Correctly implemented | [Cell:68](../src/minesweeper/model/cell/Cell.java#L68) fixes guard and validate → mark → dispatch to the subtype hook. Stock detached capabilities validate their own direct inputs. The supported gameplay extension is `onReveal`, not overriding only the detached capability. Why not override the entire operation? |
| Builder and named factories | Correctly implemented | [GameSettings:126](../src/minesweeper/engine/GameSettings.java#L126) validates and copies settings. [GameSettings:22](../src/minesweeper/engine/GameSettings.java#L22) centralizes data; named factories remain shortcuts. Can changing a builder mutate a built object? |

**Simplicity check.** A loop over neighbouring cells is geometry, not a failure of polymorphism. A loop over the shuffled placement positions is simpler than three near-identical placement loops plus a full refill. The State and Command patterns, ORM, generic factory registry and extra dependency-injection layers were intentionally not introduced.

## Original findings, after implementation

| Finding | Original severity | Status | Evidence |
|---|---|---|---|
| F1 · False flag feedback | Low | Resolved | [Board:178](../src/minesweeper/model/Board.java#L178) returns change/no change; [ConsoleUI:247](../src/minesweeper/ui/ConsoleUI.java#L247) reports placed, removed or unchanged. Expiry and terminal behavior remain tested. |
| F2 · Pre-init null state | Medium | Resolved | [GameEngine:66](../src/minesweeper/engine/GameEngine.java#L66) is used by construction and reset; first-click generation remains lazy. [EngineLifecycleTests:41](../tests/minesweeper/engine/EngineLifecycleTests.java#L41) covers fresh query, flags and timer. |
| F3 · Board and cell invariants | Medium | Resolved for stock cells and supported gameplay | [Board.setCell](../src/minesweeper/model/Board.java#L52) rejects spent effects before replacing a resident. [Cell.revealOnBoard](../src/minesweeper/model/cell/Cell.java#L63) authorizes opening, then the common algorithm validates inputs. Direct built-in effects and constructors also validate inputs. [BoardInvariantTests](../tests/minesweeper/BoardInvariantTests.java#L83) exercises these paths. Raw flagging and trusted hooks are not covered by the key. |
| F4 · Inconsistent flag estimate | Low | Resolved | [GameEngine:350](../src/minesweeper/engine/GameEngine.java#L350) clamps once. Both UIs distinguish the estimate from a mine count; Swing keeps its numeric display and adds a tooltip. |
| F5 · Duplication and responsibility | Low | Partially resolved | One placement pass, shared preset data and limits, and console-specific syntax moved out of the engine. Concrete factories and neutral result messages remain; two presentations still necessarily collect input differently. |
| F6 · String debuffs | Low | Resolved | [Debuff:4](../src/minesweeper/model/Debuff.java#L4) and [Player:74](../src/minesweeper/model/Player.java#L74) consume one occurrence from a typed list; order and duplicates are preserved. |
| F7 · Missing checks and brittle fixtures | Low | Partially resolved | Placement, settings, seeded gameplay and first-click victory regressions are added. The active-session fixtures keep a guaranteed-safe neighbour closed. Timeout no longer changes a private timestamp. Some GUI/console fixtures still use reflection, intentionally avoiding test-only public APIs. README and UML are corrected. |
| F8 · Hidden content in views | Optional | Resolved | [CellView:16](../src/minesweeper/engine/CellView.java#L16) masks the kind, symbol and clue of an unrevealed tile, flagged or not. This is ordinary API information hiding, not a process-security boundary. |

## Functional verification and scores

Baseline: Windows build passed, 77/77 functional and 7/7 real Swing tests. Final: Windows build passed, 102/102 functional cases/groups and 7/7 Swing cases. The generated-board group ran 192 games across eight configurations and corner, edge and centre starts. Unit and integration cases cover fatal mine loss, timer expiry, flags, restart, flood, bonus collection, Undo and all three trap effects. The [implementation report](OOP_IMPROVEMENTS.md) separates baseline failures, current regression coverage and remaining limitations.

No official course rubric, exhaustive layouts, code coverage percentage, native Linux/macOS run, or universal GUI compatibility was verified.

| Original dimension | Before | After | Evidence for the after score |
|---|---:|---:|---|
| OOP concept coverage | 94 | 95 | Same core pillars and meaningful generics; now a typed pending effect and real timing abstraction. |
| OOP implementation correctness | 85 | 93 | Board authority and derived progress remove inconsistency; custom effect implementations still carry semantic obligations. |
| Software architecture | 84 | 89 | Shared setup and safer ownership; generation still belongs to the concrete engine. |
| Readability and maintainability | 85 | 89 | One placement path and typed effects; the private-key bridge needs explanation. |
| Functional correctness | 91 | 95 | Incorrect feedback fixed, correct lifecycle and broader generated coverage; not exhaustive. |
| Testing quality | 87 | 93 | Reproducible seeds, a fake monotonic clock and clean boundary cases; some white-box fixtures remain. |
| Academic suitability | 91 | 94 | Better real examples of invariants, ownership and testable time; official project requirements not available. |
| Oral examination defensibility | 89 | 93 | The student can trace one click and explain why protected hooks, guarded ownership and detached views differ. |

The table preserves the initial audit's before/after judgments as historical ratings, not a new freeze score. For reassessed pre-freeze ratings see [the independent review](OOP_FINAL_REVIEW.md); for closure see [the code-freeze report](OOP_CODE_FREEZE.md). These judgments use the original audit's criteria: 90–100 strong direct evidence with bounded caveats; 80–89 works well with material limitations. They are not numerical Java quality measurements or a forecast of an individual grade.
