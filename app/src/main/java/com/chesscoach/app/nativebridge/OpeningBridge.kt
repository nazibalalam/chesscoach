package com.chesscoach.app.nativebridge

/**
 * 100% typed Kotlin gateway for the pure C++17 Opening Trainer.
 * All JNI calls and JSON parsing remain encapsulated inside `nativebridge`.
 */
object OpeningBridge {
    fun hub(): OpeningHubDto = OpeningParser.parseHub(NativeBridge.nativeGetOpeningHub())

    fun inspectPosition(
        fen: String,
        familyId: String = "",
        expectedUci: String = "",
    ): OpeningPositionDto = OpeningParser.parsePosition(
        NativeBridge.nativeInspectOpeningPosition(fen, familyId, expectedUci),
    )

    fun pickSparringReply(
        fen: String,
        familyId: String = "",
        preferredUci: String = "",
        preferSurprise: Boolean = false,
    ): BookBranchDto? = OpeningParser.parseSparringReply(
        NativeBridge.nativePickOpeningSparringReply(fen, familyId, preferredUci, preferSurprise),
    )

    fun evaluateMove(
        prevFen: String,
        userUci: String,
        familyId: String = "",
        expectedUci: String = "",
    ): OpeningMoveEvalDto = OpeningParser.parseMoveEval(
        NativeBridge.nativeEvaluateOpeningMove(prevFen, userUci, familyId, expectedUci),
    )

    fun traps(familyId: String = ""): List<OpeningTrapDto> =
        OpeningParser.parseTraps(NativeBridge.nativeGetOpeningTraps(familyId))

    fun quizzes(familyId: String = ""): List<OpeningQuizDto> =
        OpeningParser.parseQuizzes(NativeBridge.nativeGetOpeningQuizzes(familyId))

    fun concepts(familyId: String = ""): List<OpeningConceptDto> =
        OpeningParser.parseConcepts(NativeBridge.nativeGetOpeningConcepts(familyId))

    fun recordRun(familyId: String, accuracyPct: Int, blundersInRun: Int, cleanRun: Boolean): ActionAckDto =
        ResponseParser.parseAck(NativeBridge.nativeRecordOpeningRun(familyId, accuracyPct, blundersInRun, cleanRun))

    fun recordTrap(trapId: String, solved: Boolean): ActionAckDto =
        ResponseParser.parseAck(NativeBridge.nativeRecordOpeningTrap(trapId, solved))

    fun recordQuiz(correct: Boolean): ActionAckDto =
        ResponseParser.parseAck(NativeBridge.nativeRecordOpeningQuiz(correct))

    fun recordConcept(correct: Boolean): ActionAckDto =
        ResponseParser.parseAck(NativeBridge.nativeRecordOpeningConcept(correct))

    fun resetProgress(): ActionAckDto =
        ResponseParser.parseAck(NativeBridge.nativeResetOpeningProgress())

    fun cancelPunishAnalysis() = NativeBridge.nativeCancelOpeningPunish()

    fun analyzePunishLine(
        requestId: Int,
        prevFen: String,
        playedUci: String,
    ): BridgeOutcome<OpeningPunishDto> = OpeningParser.parsePunish(
        NativeBridge.nativeAnalyzeOpeningPunish(requestId, prevFen, playedUci),
    )
}
