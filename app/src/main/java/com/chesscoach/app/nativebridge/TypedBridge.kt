package com.chesscoach.app.nativebridge

/**
 * 100% typed domain-grouped Kotlin gateway over internal [NativeBridge].
 * Zero JSON types or raw JNI strings escape the `nativebridge` package.
 */
object EngineBridge {
    fun init(filesDir: String) = NativeBridge.nativeInit(filesDir)
    fun start(stockfishPath: String): EngineStartDto = ResponseParser.parseEngineStart(NativeBridge.nativeStartEngines(stockfishPath))
    fun stop() = NativeBridge.nativeStopEngines()
    fun status(): EngineStatusDto? = ResponseParser.parseEngineStatus(NativeBridge.nativeEngineStatus())
    fun cancelActiveWork() = NativeBridge.nativeCancelActiveWork()
}

object GameBridge {
    fun snapshot(): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeSnapshot())
    fun exportGame(): GameExportDto? = ResponseParser.parseGameExport(NativeBridge.nativeExportGame())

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

    fun restoreGame(dto: GameExportDto, cursorPly: Int = -1): SessionSnapshot? {
        val raw = if (dto.hasControllers) {
            NativeBridge.nativeRestoreGameWithControllers(
                dto.id, dto.title, dto.mode, dto.human, dto.analyseAs,
                dto.startFen, dto.uciMoves.toTypedArray(), dto.result, dto.resigned,
                dto.isVariation, dto.branchPly, dto.assisted, dto.excludedFromProgress,
                dto.whiteName, dto.blackName, dto.eventName, cursorPly,
                dto.whiteIsEngine, dto.blackIsEngine,
                dto.whiteElo, dto.blackElo,
                dto.whiteLimitStrength, dto.blackLimitStrength,
            )
        } else {
            NativeBridge.nativeRestoreGame(
                dto.id, dto.title, dto.mode, dto.human, dto.analyseAs,
                dto.startFen, dto.uciMoves.toTypedArray(), dto.result, dto.resigned,
                dto.isVariation, dto.branchPly, dto.assisted, dto.excludedFromProgress,
                dto.whiteName, dto.blackName, dto.eventName, cursorPly,
            )
        }
        return GameParser.parseSnapshot(raw)
    }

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
    fun legalMovesSeq(startFen: String, uciMoves: List<String>): LegalMovesSeqDto =
        GameParser.parseLegalMovesSeq(NativeBridge.nativeLegalMovesForFenAndMoves(startFen, uciMoves.toTypedArray()))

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
    fun startPreviewLine(fen: String, uciMoves: List<String>, stepIdx: Int = 0): SessionSnapshot? =
        GameParser.parseSnapshot(NativeBridge.nativeStartPreviewLine(fen, uciMoves.toTypedArray(), stepIdx))
    fun stepPreview(delta: Int): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeStepPreview(delta))
    fun endPreview(): SessionSnapshot? = GameParser.parseSnapshot(NativeBridge.nativeEndPreview())
}

object ReviewBridge {
    fun setProgressListener(listener: ((Int, Int) -> Unit)?) = NativeBridge.setReviewProgressListener(listener)

    fun checkSafetyNet(prevFen: String, userUci: String): SafetyNetDto =
        ResponseParser.parseSafetyNet(NativeBridge.nativeCheckSafetyNet(prevFen, userUci))

    fun threatsAgainst(fen: String, victimColor: Int): ThreatsAgainstDto? =
        CoachingParser.parseThreatsAgainst(NativeBridge.nativeGetThreatsAgainst(fen, victimColor))

    fun requestOpponentMove(sessionId: Int): BridgeOutcome<SessionSnapshot> =
        ResponseParser.parseSnapshotOutcome(NativeBridge.nativeRequestOpponentMove(sessionId), "Engine didn't reply")

    fun reviewPly(sessionId: Int, ply: Int): SessionSnapshot? =
        GameParser.parseSnapshot(NativeBridge.nativeReviewPly(sessionId, ply))

    fun runFullReview(sessionId: Int): BridgeOutcome<SessionSnapshot> =
        ResponseParser.parseSnapshotOutcome(NativeBridge.nativeRunFullReview(sessionId), "invalid engine response")

    fun getHint(sessionId: Int): BridgeOutcome<HintResponseDto> =
        ResponseParser.parseHint(NativeBridge.nativeGetHint(sessionId))

    fun analyzePosition(sessionId: Int, fallbackFen: String = ""): BridgeOutcome<PosAnalysisResponseDto> =
        ResponseParser.parsePosAnalysis(NativeBridge.nativeAnalyzePosition(sessionId), fallbackFen)

    fun getThreats(): BridgeOutcome<ThreatsResponseDto> =
        ResponseParser.parseThreats(NativeBridge.nativeGetThreats())

    fun getSummary(): GameSummaryDto = CoachingParser.parseSummary(NativeBridge.nativeGetSummary())

    fun getReviewAt(ply: Int): ReviewDto? {
        val raw = NativeBridge.nativeGetReviewAt(ply)
        if (raw.isBlank() || raw == "null") return null
        return CoachingParser.parseReview(safeJsonObject(raw))
    }
}

object AskBridge {
    fun needsEngine(question: String): Boolean = NativeBridge.nativeAskNeedsEngine(question)
    fun ask(sessionId: Int, question: String): BridgeOutcome<AskResponseDto> =
        ResponseParser.parseAsk(NativeBridge.nativeAskCoach(sessionId, question))
}

object ImportBridge {
    fun validate(text: String): ImportValidationDto = GameParser.parseImportValidation(NativeBridge.nativeValidateImport(text))
    fun loadPgn(gameId: String, title: String, pgnText: String, asSide: Int): BridgeResult<SessionSnapshot> {
        val raw = NativeBridge.nativeLoadPgn(gameId, title, pgnText, asSide)
        val snap = GameParser.parseSnapshot(raw)
        return if (snap != null) BridgeResult.Ok(snap) else BridgeResult.Err(jsonErrorMessage(raw, "That isn't a PGN"))
    }
    fun loadFen(gameId: String, title: String, fen: String): BridgeResult<SessionSnapshot> {
        val raw = NativeBridge.nativeLoadFen(gameId, title, fen)
        val snap = GameParser.parseSnapshot(raw)
        return if (snap != null) BridgeResult.Ok(snap) else BridgeResult.Err(jsonErrorMessage(raw, "Invalid FEN"))
    }
    fun exportPgn(annotated: Boolean): BridgeResult<String> =
        ResponseParser.parseExportPgn(NativeBridge.nativeExportPgn(annotated))
}

object LearnBridge {
    fun lessons(): List<LessonSummaryDto> = LearningParser.parseLessons(NativeBridge.nativeGetLessons())
    fun lessonDetail(id: String): LessonDetailDto? = LearningParser.parseLessonDetail(NativeBridge.nativeGetLessonDetail(id))
    fun completeLesson(id: String): ActionAckDto = ResponseParser.parseAck(NativeBridge.nativeCompleteLesson(id))
}

object TrainBridge {
    fun puzzleThemes(): Pair<Int, List<PuzzleThemeDto>> = LearningParser.parsePuzzleThemes(NativeBridge.nativeGetPuzzleThemes())
    fun pickPuzzle(theme: String, excludeId: String): BridgeResult<PuzzleDto> =
        ResponseParser.parsePickPuzzle(NativeBridge.nativePickPuzzle(theme, excludeId))
    fun mistakePuzzles(): List<PuzzleDto> = ResponseParser.parseMistakePuzzles(NativeBridge.nativeGetMistakePuzzles())
    fun recordPuzzleResult(
        id: String,
        themes: List<String>,
        solved: Boolean,
        rating: Int,
        hintsUsed: Int,
    ): ActionAckDto = ResponseParser.parseAck(
        NativeBridge.nativeRecordPuzzleResult(id, themes.toTypedArray(), solved, rating, hintsUsed)
    )
    fun generateQuiz(kind: String, count: Int): List<QuizQuestionDto> =
        LearningParser.parseQuiz(NativeBridge.nativeGenerateQuiz(kind, count))
    fun recordQuizResult(kind: String, score: Int, total: Int): ActionAckDto =
        ResponseParser.parseAck(NativeBridge.nativeRecordQuizResult(kind, score, total))
}

object ProgressBridge {
    fun reload(): ActionAckDto = ResponseParser.parseAck(NativeBridge.nativeReloadProgress())
    fun get(): ProgressDto = LearningParser.parseProgress(NativeBridge.nativeGetProgress())
    fun save(): ActionAckDto = ResponseParser.parseAck(NativeBridge.nativeSaveProgress())
    fun recordCurrentGame(sessionId: Int): ActionAckDto =
        ResponseParser.parseAck(NativeBridge.nativeRecordCurrentGameProgress(sessionId))
}
