# `ui/play/` — Play & Review Feature UI

Feature-sliced Compose UI driven strictly by `PlayReviewUiState` and `PlayReviewActions`:

- `PlayReviewContract.kt` — immutable UI state + action interface bound directly to domain controllers (`game`, `board`, `engine`, `review`, `ask`, `settings`, `train`).
- `PlayReviewScreen.kt` — adaptive screen shell (`StudioBoardStage`), `BoardToolbar`, and modal host.
- `PlayReviewTopBar.kt` — top bar, mode badge, overflow menu, and `PlayStatusBanners`.
- `PlayReviewBottomBar.kt` — contextual bottom action bubbles and `ActionBubblePill`.
- `CoachReviewPanel.kt` — `CoachPanel` overlay dispatcher (`Hint`, `Top 3`, `Threats`, preview, review, empty).
- `MoveReviewCard.kt` — `MoveReviewContent`, `MoveReviewHeroCard`, and `ExpandableCoachSection`.
- `MoveReviewSections.kt` — expandable sections (`TopMoves`, `BetterLine`, `AnalysisInsight`, `Threats`, `Think`, `Opening`, `Compare`, `Concept`) and `GlossaryTermDialog`.
- `AskPanel.kt` — chat feed and `AskCoachMessageCard`.
- `AskQuestionTray.kt` — categorized bottom question bubble tray.
- `SummaryPanel.kt`, `MovesPanel.kt`, `EvalPvWidgets.kt` — summary card, move tree, eval/PV widgets.
- `NewGameModal.kt`, `SavedGamesModal.kt`, `GameConfirmDialogs.kt`, `MatchModeSheets.kt`, `ExampleGamesDialog.kt` — sheets and dialogs.
