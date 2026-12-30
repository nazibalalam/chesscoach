# `app/src/main/cpp/bridge/` — C++ Bridge Adapters

Domain adapters that translate calls between the thin JNI dispatch layer (`../native_bridge.cpp`) and the pure C++17 static library `chesscoach_core`.

- All JSON serialization lives here and in `../json_util.hpp`.
- `core/` must never include anything from this directory.
- Mirror any response schema changes in `app/src/main/java/com/chesscoach/app/nativebridge/`.
