# `core/` — Compiled Pure C++17 Chess & Coaching Core

This module builds as the `STATIC` CMake library **`chesscoach_core`**.

- **Public headers**: `core/include/chesscoach/{engine,coaching,learning,session}/*.hpp`
- **Compiled sources**: `core/src/{engine,coaching,learning,session}/*.cpp`
- **CMake target**: `core/CMakeLists.txt` exports `core/include/` as `PUBLIC`.

## Rules
- Zero Android, JNI, JSON, Compose, `std::cout`/`std::cerr`, or terminal ANSI (`ui::`) dependencies.
- Keep headless logic only (for example, `report.hpp` retains `sparkline`, `pgnComment`, and `writeAnnotatedPgn`).
