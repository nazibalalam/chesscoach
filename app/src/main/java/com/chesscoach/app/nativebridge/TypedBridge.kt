package com.chesscoach.app.nativebridge

import org.json.JSONObject

/**
 * Typed domain-grouped Kotlin gateway over [NativeBridge].
 * Controllers depend on these cohesive interfaces instead of raw JNI JSON strings.
 */
object EngineBridge {
    fun init(filesDir: String) = NativeBridge.nativeInit(filesDir)
    fun start(stockfishPath: String): JSONObject? = safeJsonObject(NativeBridge.nativeStartEngines(stockfishPath))
    fun stop() = NativeBridge.nativeStopEngines()
    fun status(): JSONObject? = safeJsonObject(NativeBridge.nativeEngineStatus())
    fun cancelActiveWork() = NativeBridge.nativeCancelActiveWork()
}

object GameBridge {
    fun snapshot(): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeSnapshot())
    fun exportGameJson(): JSONObject? = safeJsonObject(NativeBridge.nativeExportGame())

    fun newGame(
        gameId: String,
        title: String,
        playMode: Boolean,
        humanColor: Int,
        elo: Int,
        assisted: Boolean,
        excludedFromProgress: Boolean,
    ): SessionSnapshot? = GameParser.parseSnapshot(
        NativeBridge.nativeNewGame(gameId, title, playMode, humanColor, elo, assisted, excludedFromProgress)
    )

    fun newGameWithControllers(
        gameId: String,
        title: String,
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
        assisted: Boolean,
        excludedFromProgress: Boolean,
    ): SessionSnapshot? = GameParser.parseSnapshot(
        NativeBridge.nativeNewGameWithControllers(
            gameId, title, whiteIsEngine, blackIsEngine,
            whiteElo, blackElo, whiteLimitStrength, blackLimitStrength,
            assisted, excludedFromProgress,
        )
    )

    fun configureControllers(
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
    ): SessionSnapshot? = GameParser.parseSnapshot(
        NativeBridge.nativeConfigureControllers(
            whiteIsEngine, blackIsEngine, whiteElo, blackElo, whiteLimitStrength, blackLimitStrength,
        )
    )

    fun startFromPosition(
        gameId: String,
        title: String,
        fen: String,
        humanColor: Int,
        elo: Int,
        assisted: Boolean,
        excludedFromProgress: Boolean,
    ): BridgeResult<SessionSnapshot> {
        val raw = NativeBridge.nativeStartFromPosition(gameId, title, fen, humanColor, elo, assisted, excludedFromProgress)
        val snap = GameParser.parseSnapshot(raw)
        return if (snap != null) BridgeResult.Ok(snap) else BridgeResult.Err(jsonErrorMessage(raw, "Invalid position"))
    }

    fun setGameMeta(
        gameId: String,
        title: String,
        assisted: Boolean,
        excludedFromProgress: Boolean,
    ): SessionSnapshot? = GameParser.parseSnapshot(
        NativeBridge.nativeSetGameMeta(gameId, title, assisted, excludedFromProgress)
    )

    fun setSettings(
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
        limitStrength: Boolean,
    ): SessionSnapshot? = GameParser.parseSnapshot(
        NativeBridge.nativeSetSettings(
            depth, oppElo, liveCoaching, showArrows, explainTerms,
            multiPv, searchTimeMs, oppMs, threads, hashMb, limitStrength,
        )
    )

    fun setLevel(level: Int): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeSetLevel(level))
    fun legalMovesFrom(sq: Int): List<LegalMoveDto> = GameParser.parseLegalMoves(NativeBridge.nativeLegalMovesFrom(sq))
    fun legalMovesSeq(startFen: String, uciMoves: Array<String>): LegalMovesSeqDto =
        GameParser.parseLegalMovesSeq(NativeBridge.nativeLegalMovesForFenAndMoves(startFen, uciMoves))

    fun applyUciMove(uci: String, user: Boolean): BridgeResult<SessionSnapshot> {
        val raw = NativeBridge.nativeApplyUciMove(uci, user)
        val snap = GameParser.parseSnapshot(raw)
        return if (snap != null) BridgeResult.Ok(snap) else BridgeResult.Err(jsonErrorMessage(raw, "Illegal move"))
    }

    fun resign(): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeResign())
    fun undo(): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeUndo())
    fun goTo(ply: Int): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeGoTo(ply))
    fun stepBack(): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeStepBack())
    fun stepFwd(): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeStepFwd())
    fun goToNode(nodeId: Int): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeGoToNode(nodeId))
    fun returnToGame(): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeReturnToGame())
    fun deleteVariation(): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeDeleteVariation())
    fun flip(): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeFlip())
    fun toggleBestArrow(): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeToggleBestArrow())

    fun startPreview(kind: String, ply: Int, altIndex: Int, stepIdx: Int = 0): SessionSnapshot? =
        GameParser.parseSnapshot(NativeBridge.nativeStartPreview(kind, ply, altIndex, stepIdx))
    fun startPreviewLine(fen: String, uciMoves: Array<String>, stepIdx: Int = 0): SessionSnapshot? =
        GameParser.parseSnapshot(NativeBridge.nativeStartPreviewLine(fen, uciMoves, stepIdx))
    fun stepPreview(delta: Int): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeStepPreview(delta))
    fun endPreview(): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeEndPreview())
}

object ReviewBridge {
    fun setProgressListener(listener: ((Int, Int) -> Unit)?) = NativeBridge.setReviewProgressListener(listener)
    fun checkSafetyNet(prevFen: String, userUci: String): JSONObject? =
        safeJsonObject(NativeBridge.nativeCheckSafetyNet(prevFen, userUci))
    fun threatsAgainst(fen: String, victimColor: Int): ThreatsAgainstDto? =
        CoachingParser.parseThreatsAgainst(NativeBridge.nativeGetThreatsAgainst(fen, victimColor))
    fun requestOpponentMove(sessionId: Int): JSONObject? = safeJsonObject(NativeBridge.nativeRequestOpponentMove(sessionId))
    fun reviewPly(sessionId: Int, ply: Int): JSONObject? = safeJsonObject(NativeBridge.nativeReviewPly(sessionId, ply))
    fun runFullReview(sessionId: Int): JSONObject? = safeJsonObject(NativeBridge.nativeRunFullReview(sessionId))
    fun getHint(sessionId: Int): JSONObject? = safeJsonObject(NativeBridge.nativeGetHint(sessionId))
    fun analyzePosition(sessionId: Int): JSONObject? = safeJsonObject(NativeBridge.nativeAnalyzePosition(sessionId))
    fun getThreats(): JSONObject? = safeJsonObject(NativeBridge.nativeGetThreats())
    fun getSummary(): GameSummaryDto = CoachingParser.parseSummary(NativeBridge.nativeGetSummary())
}

object AskBridge {
    fun needsEngine(question: String): Boolean = NativeBridge.nativeAskNeedsEngine(question)
    fun ask(sessionId: Int, question: String): AskAnswerDto =
        CoachingParser.parseAskAnswer(NativeBridge.nativeAskCoach(sessionId, question))
}

object ImportBridge {
    fun validate(text: String): ImportValidationDto = GameParser.parseImportValidation(NativeBridge.nativeValidateImport(text))
    fun loadPgn(gameId: String, title: String, pgnText: String, asSide: Int): BridgeResult<SessionSnapshot> {
        val raw = NativeBridge.nativeLoadPgn(gameId, title, pgnText, asSide)
        val snap = GameParser.parseSnapshot(raw)
        return if (snap != null) BridgeResult.Ok(snap) else BridgeResult.Err(jsonErrorMessage(raw, "Could not load PGN"))
    }
    fun loadFen(gameId: String, title: String, fen: String): BridgeResult<SessionSnapshot> {
        val raw = NativeBridge.nativeLoadFen(gameId, title, fen)
        val snap = GameParser.parseSnapshot(raw)
        return if (snap != null) BridgeResult.Ok(snap) else BridgeResult.Err(jsonErrorMessage(raw, "Invalid FEN"))
    }
    fun exportPgn(annotated: Boolean): JSONObject? = safeJsonObject(NativeBridge.nativeExportPgn(annotated))
}

object LearnBridge {
    fun lessons(): List<LessonSummaryDto> = LearningParser.parseLessons(NativeBridge.nativeGetLessons())
    fun lessonDetail(id: String): LessonDetailDto? = LearningParser.parseLessonDetail(NativeBridge.nativeGetLessonDetail(id))
    fun completeLesson(id: String): JSONObject? = safeJsonObject(NativeBridge.nativeCompleteLesson(id))
}

object TrainBridge {
    fun puzzleThemes(): Pair<Int, List<PuzzleThemeDto>> = LearningParser.parsePuzzleThemes(NativeBridge.nativeGetPuzzleThemes())
    fun pickPuzzle(theme: String, excludeId: String): JSONObject? = safeJsonObject(NativeBridge.nativePickPuzzle(theme, excludeId))
    fun mistakePuzzles(): JSONObject? = safeJsonObject(NativeBridge.nativeGetMistakePuzzles())
    fun recordPuzzleResult(
        id: String,
        themes: Array<String>,
        solved: Boolean,
        rating: Int,
        hintsUsed: Int,
    ): JSONObject? = safeJsonObject(NativeBridge.nativeRecordPuzzleResult(id, themes, solved, rating, hintsUsed))
    fun generateQuiz(kind: String, count: Int): List<QuizQuestionDto> =
        LearningParser.parseQuiz(NativeBridge.nativeGenerateQuiz(kind, count))
    fun recordQuizResult(kind: String, score: Int, total: Int): JSONObject? =
        safeJsonObject(NativeBridge.nativeRecordQuizResult(kind, score, total))
}

object ProgressBridge {
    fun reload(): JSONObject? = safeJsonObject(NativeBridge.nativeReloadProgress())
    fun get(): ProgressDto = LearningParser.parseProgress(NativeBridge.nativeGetProgress())
    fun save(): JSONObject? = safeJsonObject(NativeBridge.nativeSaveProgress())
}
