package com.chesscoach.app.nativebridge

import org.json.JSONObject

/** Thin facade forwarding to domain parsers ([GameParser], [CoachingParser], [LearningParser]). */
object BridgeParser {
    fun parseReview(o: JSONObject?): ReviewDto? = CoachingParser.parseReview(o)
    fun parseImportValidation(json: String): ImportValidationDto = GameParser.parseImportValidation(json)
    fun parseSnapshot(json: String): SessionSnapshot? = GameParser.parseSnapshot(json)
    fun parseVariationBranch(json: String): VariationBranchDto? = GameParser.parseVariationBranch(json)
    fun parseLegalMoves(json: String): List<LegalMoveDto> = GameParser.parseLegalMoves(json)
    fun parseLegalMovesSeq(json: String): LegalMovesSeqDto = GameParser.parseLegalMovesSeq(json)
    fun parseThreatsAgainst(json: String): ThreatsAgainstDto? = CoachingParser.parseThreatsAgainst(json)
    fun parseSummary(json: String): GameSummaryDto = CoachingParser.parseSummary(json)
    fun parseLessons(json: String): List<LessonSummaryDto> = LearningParser.parseLessons(json)
    fun parseLessonDetail(json: String): LessonDetailDto? = LearningParser.parseLessonDetail(json)
    fun parsePuzzle(o: JSONObject): PuzzleDto = LearningParser.parsePuzzle(o)
    fun parsePuzzleThemes(json: String): Pair<Int, List<PuzzleThemeDto>> = LearningParser.parsePuzzleThemes(json)
    fun parseQuiz(json: String): List<QuizQuestionDto> = LearningParser.parseQuiz(json)
    fun parseAskAnswer(json: String): AskAnswerDto = CoachingParser.parseAskAnswer(json)
    fun parseProgress(json: String): ProgressDto = LearningParser.parseProgress(json)
}
