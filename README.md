# Chess Coach 2.0

A chess coach that **teaches** instead of just printing engine numbers. It uses the bundled **Stockfish `lite-single`** engine (`nn-61e7af4bb97d.nnue`, ~2.3 MB) for evaluation, MultiPV alternatives, threats, and Q&A, paired with a C++17 rules & pedagogy layer so tactical claims and explanations stay grounded in Stockfish analysis.

* `app/` - Native Kotlin + Jetpack Compose Android app wrapping the shared C++17 core (`*.hpp`) via CMake/NDK/JNI and bundled `app/src/main/jniLibs/arm64-v8a/libstockfish.so`
* `*.hpp` (repo root) - Shared C++17 chess rules, tactics, opening book, coaching explanations, lessons, puzzles, quizzes, and session engine

## Build & Verify

Build the Android APK via Gradle (`./gradlew assembleDebug`) or GitHub Actions (`.github/workflows/build-android.yml`). See `scripts/build_stockfish_arm64.sh` and `NOTICE_GPLv3.txt` for how the bundled `arm64-v8a` Stockfish `lite-single` binary was built.

To run the shared C++17 core test suite without an Android SDK:

```sh
make test                 # rules/perft, content, parser, session (+ review tests if Stockfish is installed)
```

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

* **What happened, why it matters, what to do instead** - with the engine's line and the better move's idea.
* **Threats**: what the opponent was threatening before your move, and what they threaten after it.
* **Why a move is brilliant or great**, including the evidence (the sacrificed piece, the mating line, the runner-up's evaluation).
* **Alternatives**: other good moves with their ideas; click to preview any line on the board.
* **Opening theory**: opening name, its ideas and, if you left theory, what the main line played.
* **Coach level** (toolbar): *Beginner* uses plain words and definitions and no numbers; *Intermediate* adds concepts and pawn-unit evaluations; *Advanced* is concise and engine-oriented.
* **A thinking prompt** after every mistake ("What can my opponent capture after this move?") - the aim is to teach you to find it yourself.

## Learning and training

* **Learn**: 25 lessons in three levels (beginner -> advanced), 111 pages. Diagrams you can click to explore, "Play the idea" demonstrations, practice sets and quizzes.
* **Train**: 186 puzzles *mined and verified with Stockfish* (unique solutions), adaptive rating, 3-level hints, solution explanations. **My mistakes** turns the errors from your reviewed game into puzzles.
* **Quiz**: concept questions and questions generated from positions (best move, which tactic, free piece, material count).
* **Ask the Coach**: ask in plain English - *Why was my last move bad? What should I play? What is my opponent threatening? Is Nf3 good? What's the plan? Who is better? What is a fork? Teach me about pins. What should I work on?* Answers come from the actual position, the engine and your history.
* **Progress**: accuracy trend, puzzle rating, recurring weaknesses (from *your own* games only) and a personalised training plan with one-click links to the matching lessons and puzzles. Stored in app storage on Android (with JSON export/backup).

When you open a PGN, the app asks which side you played; games you only analyse are never counted as your weaknesses.

## Architecture & AI Routing

See **`AGENTS.md`** for the task-to-file routing map, strict layer rules, and per-module guides:

* `core/` — Concrete, UI-agnostic C++17 core (`engine/`, `coaching/`, `learning/`, `session/`). Root `*.hpp` files remain as compatibility forwarding headers for `Makefile`, `tests/`, and `tools/`.
* `app/src/main/cpp/bridge/` & `nativebridge/` — Modular C++ domain adapters, thin JNI dispatch, typed Kotlin `*Bridge` gateways, and domain-split DTOs/parsers.
* `app/src/main/java/com/chesscoach/app/state/` — Coordinator (`ChessCoachViewModel.kt`) + 7 focused domain controllers over a shared 3-lane `EngineRuntime`.
* `app/src/main/java/com/chesscoach/app/ui/` — Feature-sliced Jetpack Compose screens, panels, sheets, board canvas layers, and locked Studio theme/metrics contracts.
* `scripts/` Stockfish build script — `tools/` puzzle mining and verification — `tests/` core C++ test suite.

## Honest limits

The coach is as good as the Stockfish depth/time settings you configure (Settings -> Stockfish Engine; Brilliant/Great moves are re-checked deeper).
Opening theory covers mainstream lines only; a move outside the book is not necessarily bad.
