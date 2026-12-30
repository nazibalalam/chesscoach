# Concrete C++17 Core (`core/`)

Pure, platform-agnostic chess, engine, coaching, curriculum, and session logic.

## Submodules
- `engine/` — `board.hpp` (rules/SAN/SEE), `uci.hpp` (Stockfish pipe), `book.hpp` (opening book), `import.hpp` (PGN/FEN parser).
- `coaching/` — `tactics_*.hpp` (motifs/threats/sacrifices), `knowledge.hpp`, `teach.hpp`, `coach_*.hpp` (classification/explanations/review pipeline).
- `learning/` — `lessons.hpp`, `puzzles*.hpp`, `quiz.hpp`, `progress.hpp`, `report.hpp`, `ask_*.hpp` (intent parser + static & engine Q&A).
- `session/` — `tree.hpp` (variation tree), `session_types.hpp`, `managed_engine.hpp` (auto-restart + cache), `session_state.hpp`, `session_coaching.hpp`, umbrella `session.hpp`.

## Rules
- **NO** Android headers, JNI types, JSON serialization, or UI code here.
- Root-level `*.hpp` files are thin forwarding headers kept for `Makefile`, `tests/`, and `tools/` compatibility.
