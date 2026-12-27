package com.chesscoach.app.nativebridge

import com.chesscoach.app.engine.KotlinBridgeCore

/**
 * Pure-Kotlin gateway to [KotlinBridgeCore].
 * Preserves the exact API surface used by ChessCoachViewModel so the app runs
 * natively on Android with zero NDK/C++ binary dependency.
 */
object NativeBridge {
    private val core = KotlinBridgeCore()

    fun setReviewProgressListener(listener: ((Int, Int) -> Unit)?) {
        core.setReviewProgressListener(listener)
    }

    fun nativeInit(filesDir: String) = core.init(filesDir)
    fun nativeReloadProgress(): String = core.reloadProgressJson()
    fun nativeStartEngines(stockfishPath: String): String = core.startEngines(stockfishPath)
    fun nativeStopEngines() = core.stopEngines()
    fun nativeEngineStatus(): String = core.engineStatusJson()

    fun nativeSnapshot(): String = core.snapshotJson()
    fun nativeExportGame(): String = core.exportGameJson()
    fun nativeNewGame(
        gameId: String,
        title: String,
        playMode: Boolean,
        humanColor: Int,
        elo: Int,
        assisted: Boolean,
        excludedFromProgress: Boolean
    ): String = core.newGameJson(gameId, title, playMode, humanColor, elo, assisted, excludedFromProgress)

    fun nativeStartFromPosition(
        gameId: String,
        title: String,
        fen: String,
        humanColor: Int,
        elo: Int,
        assisted: Boolean,
        excludedFromProgress: Boolean
    ): String = core.startFromPositionJson(gameId, title, fen, humanColor, elo, assisted, excludedFromProgress)

    fun nativeRestoreGame(
        gameId: String,
        title: String,
        mode: String,
        humanColor: Int,
        analyseAs: Int,
        startFen: String,
        uciMoves: Array<String>,
        result: String,
        resigned: Boolean,
        isVariation: Boolean,
        branchPly: Int,
        assisted: Boolean,
        excludedFromProgress: Boolean,
        whiteName: String,
        blackName: String,
        eventName: String,
        cursorPly: Int
    ): String = core.restoreGameJson(
        gameId, title, mode, humanColor, analyseAs, startFen, uciMoves,
        result, resigned, isVariation, branchPly, assisted, excludedFromProgress,
        whiteName, blackName, eventName, cursorPly
    )

    fun nativeSetGameMeta(
        gameId: String,
        title: String,
        assisted: Boolean,
        excludedFromProgress: Boolean
    ): String = core.setGameMetaJson(gameId, title, assisted, excludedFromProgress)

    fun nativeSetSettings(
        depth: Int,
        oppElo: Int,
        liveCoaching: Boolean,
        showArrows: Boolean,
        explainTerms: Boolean
    ): String = core.setSettingsJson(depth, oppElo, liveCoaching, showArrows, explainTerms)

    fun nativeSetLevel(level: Int): String = core.setLevelJson(level)

    fun nativeLegalMovesFrom(sq: Int): String = core.legalMovesFromJson(sq)
    fun nativeLegalMovesForFenAndMoves(startFen: String, uciMoves: Array<String>): String =
        core.legalMovesForFenAndMovesJson(startFen, uciMoves)

    fun nativeApplyUciMove(uci: String, user: Boolean): String = core.applyUciMoveJson(uci, user)
    fun nativeResign(): String = core.resignJson()
    fun nativeUndo(): String = core.undoJson()
    fun nativeGoTo(ply: Int): String = core.goToJson(ply)
    fun nativeStepBack(): String = core.stepBackJson()
    fun nativeStepFwd(): String = core.stepFwdJson()
    fun nativeFlip(): String = core.flipJson()
    fun nativeToggleBestArrow(): String = core.toggleBestArrowJson()

    fun nativeStartPreview(kind: String, ply: Int, altIndex: Int): String =
        core.startPreviewJson(kind, ply, altIndex)
    fun nativeStepPreview(delta: Int): String = core.stepPreviewJson(delta)
    fun nativeEndPreview(): String = core.endPreviewJson()

    fun nativeCancelActiveWork() = core.cancelActiveWork()
    fun nativeCheckSafetyNet(prevFen: String, userUci: String): String =
        core.checkSafetyNetJson(prevFen, userUci)
    fun nativeGetThreatsAgainst(fen: String, victimColor: Int): String =
        core.getThreatsAgainstJson(fen, victimColor)

    fun nativeRequestOpponentMove(sessionId: Int): String = core.requestOpponentMoveJson(sessionId)
    fun nativeReviewPly(sessionId: Int, ply: Int): String = core.reviewPlyJson(sessionId, ply)
    fun nativeRunFullReview(sessionId: Int): String = core.runFullReviewJson(sessionId)
    fun nativeGetHint(sessionId: Int): String = core.getHintJson(sessionId)
    fun nativeAnalyzePosition(sessionId: Int): String = core.analyzePositionJson(sessionId)
    fun nativeGetThreats(): String = core.getThreatsJson()
    fun nativeGetSummary(): String = core.getSummaryJson()

    fun nativeLoadPgn(gameId: String, title: String, pgnText: String, asSide: Int): String =
        core.loadPgnJson(gameId, title, pgnText, asSide)
    fun nativeLoadFen(gameId: String, title: String, fen: String): String =
        core.loadFenJson(gameId, title, fen)
    fun nativeExportPgn(annotated: Boolean): String = core.exportPgnJson(annotated)

    fun nativeGetLessons(): String = core.getLessonsJson()
    fun nativeGetLessonDetail(id: String): String = core.getLessonDetailJson(id)
    fun nativeCompleteLesson(id: String): String = core.completeLessonJson(id)

    fun nativeGetPuzzleThemes(): String = core.getPuzzleThemesJson()
    fun nativePickPuzzle(theme: String, excludeId: String): String =
        core.pickPuzzleJson(theme, excludeId)
    fun nativeGetMistakePuzzles(): String = core.getMistakePuzzlesJson()
    fun nativeRecordPuzzleResult(
        id: String,
        themes: Array<String>,
        solved: Boolean,
        rating: Int,
        hintsUsed: Int
    ): String = core.recordPuzzleResultJson(id, themes, solved, rating, hintsUsed)

    fun nativeGenerateQuiz(kind: String, count: Int): String = core.generateQuizJson(kind, count)
    fun nativeRecordQuizResult(kind: String, score: Int, total: Int): String =
        core.recordQuizResultJson(kind, score, total)

    fun nativeAskNeedsEngine(question: String): Boolean = core.askNeedsEngine(question)
    fun nativeAskCoach(sessionId: Int, question: String): String =
        core.askCoachJson(sessionId, question)
    fun nativeGetProgress(): String = core.getProgressJson()
    fun nativeSaveProgress(): String = core.saveProgressJson()
}
