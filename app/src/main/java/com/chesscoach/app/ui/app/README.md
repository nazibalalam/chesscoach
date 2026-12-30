# `ui/app/` — App Shell & Intent Helpers

Extracted from `MainActivity.kt` so the activity stays focused on edge-to-edge theming and lifecycle:

- `AppShell.kt` — route transitions, direct controller bindings, snackbar host, and global modal dialogs.
- `ImportDialogs.kt` — `ChooseSideImportDialog`, `PastePgnDialog`, `SetFenDialog`.
- `ShareIntentHandler.kt` — `ACTION_SEND` / `ACTION_VIEW` URI and text extraction.
