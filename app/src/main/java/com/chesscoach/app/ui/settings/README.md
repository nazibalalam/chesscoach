# `ui/settings/` — Settings Feature UI

Modular settings screen bound directly to `settings` and `engine` domain controllers via `SettingsContract.kt`:

- `SettingsScreen.kt` — lean scroll host and import backup confirmation dialog.
- `SettingsComponents.kt` — shared `CollapsibleSettingsCard`, `SettingsGroupCard`, `SettingsToggleRow`, `ThemePreviewTile`, `levelLabel`.
- `CoachingSettingsCard.kt` — coaching level, live review, glossary, move confirmation.
- `EngineSettingsCard.kt` — Stockfish strength, move time, MultiPV, depth, threads, hash, restart.
- `AppearanceSettingsCard.kt` — piece sets, theme skins, accents, board palettes.
- `BoardArrowSettingsCard.kt` — arrow layers, auto-hint, arrow opacity.
- `ExperienceSettingsCards.kt` — `MotionSettingsCard`, `SoundSettingsCard`, `DataBackupSettingsCard`, `AboutSettingsCard`.
- `LicensesDialog.kt` — open-source engine and piece attribution.
