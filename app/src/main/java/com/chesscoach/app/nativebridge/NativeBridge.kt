package com.chesscoach.app.nativebridge

/**
 * Thin JNI gateway to libchesscoach_native.so (backed by bundled Stockfish via UCI).
 * Engine-backed calls run on dedicated coach/opponent dispatchers;
 * all state/UI/navigation/lesson/puzzle calls run on the non-blocking state dispatcher.
 */
internal object NativeBridge {
    init {
        System.loadLibrary("chesscoach_native")
    }

    @Volatile
    private var reviewProgressListener: ((Int, Int) -> Unit)? = null

    fun setReviewProgressListener(listener: ((Int, Int) -> Unit)?) {
        reviewProgressListener = listener
    }

    @Suppress("unused") // Called from C++ JNI during nativeRunFullReview
    private fun onReviewProgress(current: Int, total: Int) {
        reviewProgressListener?.invoke(current, total)
    }

    external fun nativeInit(filesDir: String)
    external fun nativeReloadProgress(): String
    external fun nativeStartEngines(stockfishPath: String): String
    external fun nativeStopEngines()
    external fun nativeEngineStatus(): String

    external fun nativeSnapshot(): String
    external fun nativeExportGame(): String
    external fun nativeNewGame(
        gameId: String,
        title: String,
        playMode: Boolean,
        humanColor: Int,
        elo: Int,
        assisted: Boolean,
        excludedFromProgress: Boolean
    ): String
    external fun nativeNewGameWithControllers(
        gameId: String,
        title: String,
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
        assisted: Boolean,
        excludedFromProgress: Boolean
    ): String
    external fun nativeConfigureControllers(
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean
    ): String
    external fun nativeStartFromPosition(
        gameId: String,
        title: String,
        fen: String,
        humanColor: Int,
        elo: Int,
        assisted: Boolean,
        excludedFromProgress: Boolean
    ): String
    external fun nativeRestoreGame(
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
    ): String
    external fun nativeRestoreGameWithControllers(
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
        cursorPly: Int,
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean
    ): String
    external fun nativeSetGameMeta(
        gameId: String,
        title: String,
        assisted: Boolean,
        excludedFromProgress: Boolean
    ): String
    external fun nativeSetSettings(
        depth: Int,
        oppElo: Int,
        liveCoaching: Boolean,
        showArrows: Boolean,
        explainTerms: Boolean,
        multiPv: Int,
        searchTimeMs: Int,
        oppMs: Int,
        threads: Int,
        hashMb: Int,
        limitStrength: Boolean
    ): String
    external fun nativeSetLevel(level: Int): String

    external fun nativeLegalMovesFrom(sq: Int): String
    external fun nativeLegalMovesForFenAndMoves(startFen: String, uciMoves: Array<String>): String
    external fun nativeApplyUciMove(uci: String, user: Boolean): String
    external fun nativeResign(): String
    external fun nativeUndo(): String
    external fun nativeGoTo(ply: Int): String
    external fun nativeStepBack(): String
    external fun nativeStepFwd(): String
    external fun nativeGoToNode(nodeId: Int): String
    external fun nativeReturnToGame(): String
    external fun nativeDeleteVariation(): String
    external fun nativeFlip(): String
    external fun nativeToggleBestArrow(): String

    external fun nativeStartPreview(kind: String, ply: Int, altIndex: Int, stepIdx: Int = 0): String
    external fun nativeStartPreviewLine(fen: String, uciMoves: Array<String>, stepIdx: Int = 0): String
    external fun nativeStepPreview(delta: Int): String
    external fun nativeEndPreview(): String

    external fun nativeCancelActiveWork()
    external fun nativeCheckSafetyNet(prevFen: String, userUci: String): String
    external fun nativeGetThreatsAgainst(fen: String, victimColor: Int): String

    external fun nativeRequestOpponentMove(sessionId: Int): String
    external fun nativeReviewPly(sessionId: Int, ply: Int): String
    external fun nativeRunFullReview(sessionId: Int): String
    external fun nativeGetHint(sessionId: Int): String
    external fun nativeAnalyzePosition(sessionId: Int): String
    external fun nativeGetThreats(): String
    external fun nativeGetSummary(): String
    external fun nativeGetReviewAt(ply: Int): String

    external fun nativeValidateImport(text: String): String
    external fun nativeLoadPgn(gameId: String, title: String, pgnText: String, asSide: Int): String
    external fun nativeLoadFen(gameId: String, title: String, fen: String): String
    external fun nativeExportPgn(annotated: Boolean): String

    external fun nativeGetLessons(): String
    external fun nativeGetLessonDetail(id: String): String
    external fun nativeCompleteLesson(id: String): String

    external fun nativeGetPuzzleThemes(): String
    external fun nativePickPuzzle(theme: String, excludeId: String): String
    external fun nativeGetMistakePuzzles(): String
    external fun nativeRecordPuzzleResult(
        id: String,
        themes: Array<String>,
        solved: Boolean,
        rating: Int,
        hintsUsed: Int
    ): String

    external fun nativeGenerateQuiz(kind: String, count: Int): String
    external fun nativeRecordQuizResult(kind: String, score: Int, total: Int): String

    external fun nativeAskNeedsEngine(question: String): Boolean
    external fun nativeAskCoach(sessionId: Int, question: String): String
    external fun nativeGetProgress(): String
    external fun nativeSaveProgress(): String
    external fun nativeRecordCurrentGameProgress(sessionId: Int): String

    external fun nativeGetOpeningHub(): String
    external fun nativeInspectOpeningPosition(fen: String, familyId: String, expectedUci: String): String
    external fun nativePickOpeningSparringReply(fen: String, familyId: String, preferredUci: String, preferSurprise: Boolean): String
    external fun nativeEvaluateOpeningMove(prevFen: String, userUci: String, familyId: String, expectedUci: String): String
    external fun nativeGetOpeningTraps(familyId: String): String
    external fun nativeGetOpeningQuizzes(familyId: String): String
    external fun nativeGetOpeningConcepts(familyId: String): String
    external fun nativeRecordOpeningRun(familyId: String, accuracyPct: Int, blundersInRun: Int, cleanRun: Boolean): String
    external fun nativeRecordOpeningTrap(trapId: String, solved: Boolean): String
    external fun nativeRecordOpeningQuiz(correct: Boolean): String
    external fun nativeRecordOpeningConcept(correct: Boolean): String
    external fun nativeResetOpeningProgress(): String
    external fun nativeCancelOpeningPunish()
    external fun nativeAnalyzeOpeningPunish(requestId: Int, prevFen: String, playedUci: String): String
}
