# Kotlin Typed Bridge (`nativebridge/`)

Decouples controllers from raw JNI calls and JSON string parsing.

- `NativeBridge.kt` — low-level `external fun` JNI declarations only.
- `TypedBridge.kt` — domain gateways: `EngineBridge`, `GameBridge`, `ReviewBridge`, `AskBridge`, `ImportBridge`, `LearnBridge`, `TrainBridge`, `ProgressBridge`.
- `JsonExt.kt` — `BridgeResult<T>` and internal JSON array/object helpers.
- `GameModels.kt` — board/snapshot/move/variation/import DTOs + `GameParser`.
- `CoachingModels.kt` — review/threat/hint/summary/ask/focus DTOs + `CoachingParser`.
- `LearningModels.kt` — lesson/puzzle/quiz/progress DTOs + `LearningParser`.
- `BridgeParser.kt` — thin compatibility facade forwarding to domain parsers.

Rule: New state code should call `*Bridge` gateways rather than `NativeBridge.native*` directly.
