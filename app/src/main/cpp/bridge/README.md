# C++ Native Bridge (`app/src/main/cpp/bridge/`)

Adapts the pure `core/` C++17 API to JSON strings consumed by the Kotlin JNI layer.

- `bridge_snapshot.hpp` — `serializeSnapshot`, `serializeReview`, `serializePvSteps`, `GameMeta`.
- `bridge_core_base.hpp` — `BridgeCore` state, mutexes, session cancellation guard, engine lifecycle, method declarations.
- `bridge_game.hpp` — game creation, controllers, moves, undo/resign, tree nav, previews, cancel.
- `bridge_review.hpp` — safety net, threats, opponent move, reviewPly, runFullReview, hints, position analysis, summary.
- `bridge_import.hpp` — PGN/FEN validate/load/export.
- `bridge_learn_train.hpp` — lessons, puzzles, mistake puzzles, quiz.
- `bridge_ask.hpp` — Ask the Coach grounded Q&A (`askCoachJson`, `askNeedsEngine`).
- `bridge_progress.hpp` — progress stats & save.

`../native_bridge.cpp` is strictly an exception-safe JNI symbol table delegating to `BridgeCore`.
