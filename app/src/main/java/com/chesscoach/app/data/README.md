# Local Storage (`data/`)

- `SettingsStore.kt` — DataStore preferences (`CoachSettings`, normalization, defaults).
- `GameStore.kt` — saved game JSON files CRUD & recovery of unreadable files.
- `DrillDeckStore.kt` — spaced-repetition mistake/threat/opening drill decks.
- `BackupManager.kt` — ZIP export/restore across settings, games, and drills.
- `ExampleGames.kt` — bundled example PGN games for quick exploration.

Rule: Keep storage format changes backward-compatible so existing user backups continue loading.
