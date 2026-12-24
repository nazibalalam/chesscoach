# Chess Coach 2.0

A chess coach that **teaches** instead of just printing engine numbers. It uses Stockfish for analysis and your own
rules engine for explanations, and every claim it makes (a piece "hangs", a move "sacrifices", a threat exists) is
verified by static exchange evaluation or by replaying the engine's line - nothing is guessed.

* `android/` - Native Kotlin + Jetpack Compose Android app wrapping the shared C++17 core (`*.hpp`) via CMake/NDK/JNI and bundled `libstockfish.so`
* `*.hpp` (repo root) - Shared C++17 chess rules, tactics, opening book, coaching explanations, lessons, puzzles, quizzes, and session engine

The desktop Qt6 GUI, CLI, and separate React web preview (`src/`) have been removed. `android/` remains a separate Gradle subproject referencing the root C++17 headers directly so Android builds and shared core tests stay cleanly isolated.

## Build & Verify

See [`android/README.md`](android/README.md) for Android Studio, local NDK/Stockfish build instructions, and GitHub Actions APK builds (`.github/workflows/build-android.yml`).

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

## Files

`board.hpp` rules, SAN/PGN, SEE - `uci.hpp` engine - `tactics.hpp` threats, motifs, sacrifice detection - `book.hpp` openings -
`knowledge.hpp` glossary & themes - `coach.hpp` classification & explanations - `puzzles*.hpp`, `quiz.hpp`, `lessons.hpp`,
`progress.hpp`, `ask.hpp`, `report.hpp`, `session.hpp` teaching content & session logic - `android/` native Android app & JNI bridge -
`tools/` puzzle mining and verification - `tests/` core C++ test suite.

## Honest limits

The coach is as good as the engine depth you give it (Settings -> depth; 15+ recommended, Brilliant/Great are re-checked 4 plies deeper).
Static threat detection ignores pins on recapturing pieces, so a few "threat" notes are conservative suggestions rather than proof;
claims about lost material always come from the engine's line. Opening theory covers mainstream lines only; a move outside the book is not necessarily bad.
