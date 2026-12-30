# Shared Board & UI Components (`ui/components/`)

- `ChessBoardCanvas.kt` — interactive board rendering, drag/tap gestures, selection & checks.
- `BoardTransition.kt` — FEN parsing, square coordinate helpers, single-move animation detection.
- `BoardPreviews.kt` — `MiniBoardPreview`, `MiniPieceSetPreview`, `drawBoardArrow`, `PromotionPickerDialog`.
- `ArrowLayers.kt` — arrow vector overlays (suggestion, threat, mistake, hint).
- `BoardEffects.kt` — board visual feedback effects.
- `PieceSetRegistry.kt` — selectable piece sets.
- `EvalWidgets.kt` — eval bar & score badge widgets.
- `RichText.kt`, `UiComponents.kt`, `BoardUtils.kt` — shared formatting & utility composables.
