# ChessCoach Android work spec

Prepared by Claude · 24 December 2026

## How to run this

Run one task at a time, in number order, and merge each before starting the next, because most tasks touch the same files. Give every agent the Rules section plus its own task.

## Rules for every agent

- Edit only `android/` and `.github/workflows/`. The C++ headers at the repository root are read-only.
- `APP/` means `android/app/src/main/java/com/chesscoach/app/`. The JNI code is in `android/app/src/main/cpp/` (`bridge_core.hpp`, `native_bridge.cpp`).
- A new native call needs changes in `APP/nativebridge/NativeBridge.kt`, `native_bridge.cpp` and `bridge_core.hpp`.
- The repository has no `gradlew`. Build with `gradle assembleDebug` in `android/`.
- Bridge logic can be tested on a desktop from the repository root: `g++ -std=c++17 -I. -Iandroid/app/src/main/cpp test.cpp`.
- “Flagged move” means `cls` is `Inaccuracy`, `Mistake` or `Blunder`.
- New saved data goes in the app’s `filesDir` as JSON. Write a temporary file, then rename it. Rename an unreadable file to `.bad`, show a message and start empty.
- Report what you could not build or test. Never claim an untested behaviour works.

Stockfish auto-restart and a position cache already exist. Do not rebuild them.

## 1. Stable signing and versioning

- The owner first creates one keystore and adds the secrets `ANDROID_KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. An agent cannot do this step.
- In the workflow, set a job-level variable `HAS_KEYSTORE: ${{ secrets.ANDROID_KEYSTORE_B64 != '' }}` and condition the restore step on `env.HAS_KEYSTORE == 'true'`.
- The restore step decodes the keystore into `$RUNNER_TEMP` and writes `KEYSTORE_PATH` to `$GITHUB_ENV`.
- In `android/app/build.gradle.kts`, sign debug builds with it when `KEYSTORE_PATH` is set. Set `versionCode` from `GITHUB_RUN_NUMBER`, or 1 locally.
- The workflow’s alignment check looks for `libchesscoach_jni.so`, but the build produces `libchesscoach_native.so`. Fix the name.
- Done when two CI builds in a row install over each other. The currently installed app needs one last uninstall.

## 2. Saved games replace tabs

- Remove the six game tabs. There is one open game and a Games list.
- Save each game to `games/<uuid>.json`: id, title, mode, player colour, start FEN, UCI moves, result, flags and update time.
- Save after every move, undo, load and result. Add bridge calls to export and restore these fields. Do not restore games through PGN, which switches to analysis mode.
- On launch, open the most recently updated game. Reviews are not saved; a reopened game offers Review game.
- Games list: newest first, showing title, date and result. Each row can be deleted after a confirmation.
- Done when force-stopping mid-game and relaunching restores position, colour and mode.

## 3. Stop the app freezing during reviews

- Today every native call shares one thread (`cc-coach`), so a full review blocks navigation, lessons and puzzles.
- Keep `cc-coach` for engine searches only. Add a second single thread for everything else, and check that every bridge method touching session state locks `stateMu_`.
- Call cancel from outside `cc-coach` before starting or opening a game.
- Snapshot code must not call `coachEng_.ready()` or `oppEng_.ready()`, which wait for the current search. Use atomic readiness flags.
- Engine calls take a session ID. Each newly opened game gets a new ID, so late results cannot reach another game.
- Use `MutableStateFlow.update` for state written from several threads.
- Done when, during a full review, stepping through moves, opening a lesson and solving a puzzle all respond, and New game cancels the review.

## 4. Keep the game when exploring

- Today a move made from an earlier position in analysis deletes every later move.
- Instead, leave the original saved and continue in a copy titled `<title> (variation)`. Store the ply where it branched.
- Inside a variation, moving at or after that ply replaces the later moves. Moving before it creates a new variation.
- Done when an 8 half-move game still has 8 after you go back to half-move 2 and play something else.

## 5. The opponent never stays stuck

- Request Stockfish’s move whenever a game against it is unfinished, at its last position, on Stockfish’s turn and has no request running.
- Check this when the engine becomes ready, a game opens and the app resumes.
- On failure, show “Stockfish didn’t reply” with Retry above the board.
- Done when starting as Black immediately after launch produces White’s first move.

## 6. Illegal moves and turn checks

- Every playable board uses one handler in `ChessBoardCanvas`.
- An illegal drag slides back in 150 ms, with a short vibration and a 300 ms red flash on the target.
- An illegal tap gives the same vibration and flash and keeps the piece selected. Tapping another of your pieces selects it instead.
- Highlight a king that is in check.
- In games against Stockfish you can move only your own pieces on your turn. Enforce this for drag and tap, and reject it in the bridge too.
- Add a bridge call that returns legal moves from a FEN plus moves played, and use it in puzzles. An illegal puzzle move never reaches `recordPuzzleResult`.
- A legal but wrong puzzle move shows for 600 ms, slides back and shows “Not quite”. Only the first one records a failure, and nothing more is recorded for that attempt.
- If the board changes during a drag, cancel the drag so no piece stays floating.

## 7. Layout

Bottom navigation: Play, Learn, Train, Progress. Progress becomes a screen instead of a sheet. A gear in every top bar opens Settings.

Play screen, top to bottom:

1. Top bar: the game title (opens Games), New, the menu button and the gear.
2. Status line: whose turn it is, the result, or an engine error with Retry.
3. Board with evaluation bar.
4. Move controls: First, Back, Forward, Last, Undo, Flip.
5. Panel tabs: Coach, Moves, Ask.
6. Panel content, which scrolls.
7. Action bar, fixed above the bottom navigation.

Action bar:

- Unfinished game against Stockfish: Hint, Threats. Best moves is left out on purpose.
- Analysis: Review game, Hint, Best moves (renamed from Analyze), Threats.
- Finished game: Review game, Best moves, Threats.
- Hide Review game once every move is reviewed. Task 17 adds Play from here.

Other moves:

- New sheet: Play as White, Play as Black, Analysis board, Paste PGN, Open PGN file, Set position (FEN).
- Menu: Save PGN, Export annotated PGN, Delete game.
- Remove the Summary tab. Coach shows the game summary at the start position and move feedback elsewhere. When a review finishes, go to the start position. Move feedback has a Summary link.
- Remove the Ask move button. Keep the existing Ask why, Better line, See punishment and Arrows buttons under move feedback, and the line preview controls.
- Remove the coach level toggle from the board screen.
- Progress order: recommended next steps, accuracy chart, recurring weaknesses, totals, recent games.
- Train keeps Puzzles and Quiz. Learn is unchanged.

Later tasks add their own controls. Do not add placeholders.

## 8. Settings

- Sections: Coaching (level, live coaching, arrows, explain terms), Opponent (strength), Analysis, Appearance, About (licences).
- Analysis offers Quick (depth 10), Standard (depth 12, the default) and Deep (depth 16). Keep the engine name and the Restart engine button in this section.
- Remove the depth, hash, threads and think-time sliders. Fix hash at 64 MB, threads at 2 and think time at 450 ms.
- The strength slider applies when released.
- Themes: Slate Dark and Crisp Light. Accent: Emerald only, with no picker. Boards: Forest and the entry listed after it in `Theme.kt`.

## 9. Small fixes

- Keep the screen on while a full review runs.
- Back closes an open sheet first, then an open lesson. From Learn, Train or Progress it then goes to Play.
- End the game as a draw when a position occurs a third time with the same side to move, castling and en passant rights. Status: “Draw by repetition”.
- Add Resign to the menu for unfinished games against Stockfish, with a confirmation. It records the loss, shows “You resigned” and starts a review if at least 4 half-moves were played.

## 10. Receive and share PGN

- Accept shared plain text, and PGN files with MIME type `application/x-chess-pgn` or `application/vnd.chess-pgn`.
- Open the first game as a new analysis game. For invalid input show “That isn’t a PGN” and change nothing.
- Add Share PGN to the menu, sending the PGN as text through the Android share sheet. No network access.

## 11. Coach level suggestion

- When `suggestedLevel` is above the current level, show a card at the top of Progress with Switch and Not now.
- Not now hides it until the suggested level changes. Never switch without a tap.

## 12. Mistake deck

- After a full review, save each mistake puzzle. Identify it by a hash of FEN and solution, because the current `g<number>` IDs repeat across games.
- It is due after 1 day, then 3 days after a success, then 7, then retired. A miss restarts at 1 day.
- Train shows “My mistakes” with the due count. “Practise now” before the due date does not change the schedule. The summary button Retry mistakes as puzzles becomes Practise now and opens that game’s mistakes.
- Deck attempts never change puzzle rating or streak. This replaces the current in-memory retry.

## 13. Guided review

- A button in the game summary takes up to 3 of your flagged moves with the largest `drop`, shown in game order. With no chosen side, include both.
- Show the position before the move and ask “Find a better move”. Accept the moves in that mistake puzzle’s accepted list, or `bestSan` if there is no puzzle.
- After two wrong legal moves, reveal the answer. Then show the existing explanation and Next.

## 14. Backup and restore

- Add a Data section to Settings with Export and Import, using one zip file of progress, settings, games and drills.
- Import replaces current data after a confirmation. An invalid file changes nothing.
- Any later task that stores data adds it here.

## 15. One focus per game

- Take your highest-ranked entry in `weaknesses` among `hung_piece`, `ignored_threat`, `allowed_mate` and `bad_trade`, with a count of at least 2.
- Show it above the board in games against Stockfish. With no qualifying entry, show nothing.
- Add the review’s `theme` to the bridge output. After review show “Kept”, or “Broken N times” with links to your flagged moves of that theme.

## 16. Spot the threat

- After a review, save the position before each of your flagged `ignored_threat` moves.
- In Train, you drag an opponent piece to show the threat. Use `threatsAgainst` in `tactics.hpp`: mate first, otherwise the largest capture gain; ties all count. Skip positions with no result.
- After two misses show an arrow. Use the mistake deck schedule, with no rating change. Hide the entry when there are no positions.

## 17. Play from here

- On any reviewed position, the action bar offers Play from here.
- It creates a new game against Stockfish from that position at the current strength setting. Keep your colour, or take the side to move if you had none. Stockfish moves first if it is its turn.
- The original is unchanged. The new game does not enter progress or the drills.
- Reviews record progress automatically, so for excluded games restore the earlier progress data after the review and save it.

## 18. Opening repair

- Add `leftBook` and `theoryMoves` to the bridge output.
- Offer it for your flagged move where `leftBook` is true and `theoryMoves` is not empty.
- Replay from the start: you repeat your moves, the opponent’s play automatically, and at the departure any listed book move passes.
- Use the mistake deck schedule. Call them “book moves”.

## 19. Safety net

- Off by default; a switch in the New sheet for games against Stockfish.
- After your move and before Stockfish replies, warn if it has mate in one, or a capture gain minus the value of what you just captured is at least 2 points. Confirm the gain’s units in `tactics.hpp`. Ignore fork threats.
- Show “Check what they can take” with Take back and Play it. Do not name the piece.
- Mark the game Assisted. Exclude it from progress and drills as in task 17.

## 20. Confirm move

- A Coaching setting, off by default, for games against Stockfish only.
- The piece waits on its new square until you tap confirm or cancel. For promotion, choose the piece first.
- Safety net checks only after you confirm.

## Not in this spec

Other items in your pasted brief, such as engine timeouts, live analysis and background review, are left out. Depth presets and timings above are proposed values that have not been tested on a phone.
