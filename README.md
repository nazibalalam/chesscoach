# Chess Coach 2.0

A chess coach that **teaches** instead of just printing engine numbers. It uses the bundled **Stockfish `lite-single`** engine (`nn-61e7af4bb97d.nnue`, ~2.3 MB) for evaluation, MultiPV alternatives, threats, and Q&A, paired with a pure C++17 rules & pedagogy library so tactical claims and explanations stay grounded in Stockfish analysis.

* `core/` — Compiled pure C++17 static library (`chesscoach_core`: public headers in `core/include/chesscoach/`, implementations in `core/src/`).
* `app/src/main/cpp/` — Modular JNI bridge linking `chesscoach_core` and serializing snapshots/payloads.
* `app/src/main/java/com/chesscoach/app/` — Kotlin + Jetpack Compose app organized into `nativebridge/` (100% typed DTOs & gateways), `state/` (9 focused domain controllers), `data/` (local stores & backup), and `ui/` (feature-sliced Compose screens).
* `archive/` — Quarantined legacy root headers, old `Makefile`/`tests/`/`tools/`, and superseded `BridgeParser.kt`.

## Build & Verify

Run `compile_applet` (or `./gradlew assembleDebug` locally) to compile `chesscoach_core`, `chesscoach_native` (`arm64-v8a` & `x86_64`), and the Android APK. See `scripts/build_stockfish_arm64.sh` and `NOTICE_GPLv3.txt` for how the bundled Stockfish `lite-single` binary was built.

## Move classifications

Computed from the drop in your win probability against the engine's best line (same idea as Lichess/chess.com):

| Label | Meaning |
|---|---|
| **Brilliant !!** | A *real* sacrifice (at least 3 points given up and not regained along the engine's line, or 2 points when it leads to mate), that is the engine's top choice (within 1.5%), leaves you at least equal, is not a recapture, and is not a trivial mate-in-1. Candidates are **re-verified at greater depth** before being awarded. |
| **Great !** | The only move that holds the balance or the win: the runner-up is at least 20% worse *and* two evaluation bands lower (e.g. winning -> equal). Never for recaptures, mate-in-1 or positions with 2 legal moves. |
| **Best** | The engine's first choice (or equal to it). |
| **Excellent / Good** | Lose less than 2% / 5% win chance. |
| **Book** | A known theory move (position-based, so transpositions are recognised; 1,190+ positions). |
| **Inaccuracy / Mistake / Blunder** | Lose 5-10% / 10-15% / more than 15%. A move that keeps a clearly winning position is capped one step ("still winning, but less cleanly"). Missing a forced mate is at least an inaccuracy. |

## What the coach explains

* **What happened, why it matters, what to do instead** — with the engine's line and the better move's idea.
* **Threats**: what the opponent was threatening before your move, and what they threaten after it.
* **Why a move is brilliant or great**, including the evidence (the sacrificed piece, the mating line, the runner-up's evaluation).
* **Alternatives**: other good moves with their ideas; click to preview any line on the board.
* **Opening theory**: opening name, its ideas and, if you left theory, what the main line played.
* **Coach level** (Settings): *Beginner* uses plain words and definitions and no numbers; *Intermediate* adds concepts and pawn-unit evaluations; *Advanced* is concise and engine-oriented.
* **A thinking prompt** after every mistake — aimed at teaching you to spot the motif yourself.

## Learning and training

* **Learn**: 25 lessons in three levels (beginner → advanced), interactive diagrams, "Play the idea" demonstrations, practice sets, and quizzes.
* **Train**: Stockfish-verified puzzles with adaptive rating, 3-level hints, and solution explanations. **My mistakes** turns errors from reviewed games into drills.
* **Quiz**: concept questions and position-generated tactical/material checks.
* **Ask the Coach**: structured Q&A bubbles grounded in the current position, Stockfish, and your history.
* **Progress**: accuracy trend, puzzle rating, recurring weaknesses, and personalised training focus stored locally with ZIP backup/export.

## Architecture & AI Routing

See **`AGENTS.md`** for the task-to-file routing map, strict layer rules, and per-module READMEs.
