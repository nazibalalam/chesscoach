# `nativebridge/` — 100% Typed Kotlin Bridge

Sole boundary between Kotlin and `chesscoach_native` (JNI + JSON).

- `NativeBridge.kt` — `internal object` declaring raw `external fun` JNI methods.
- `JsonExt.kt` — `BridgeResult<T>`, `BridgeOutcome<T>` (`Ok`/`Cancelled`/`Skipped`/`Err`), and `internal` JSON helpers.
- `BridgeResults.kt` — typed response DTOs and `internal object ResponseParser`.
- `GameModels.kt`, `CoachingModels.kt`, `LearningModels.kt` — immutable DTOs + `internal` parsers.
- `TypedBridge.kt` — public typed gateways (`EngineBridge`, `GameBridge`, `ReviewBridge`, `AskBridge`, `ImportBridge`, `LearnBridge`, `TrainBridge`, `ProgressBridge`).

## Rule
No `org.json` types, raw JSON strings, `NativeBridge`, or `*Parser` symbols may escape this package.
