package com.chesscoach.app.nativebridge

/**
 * Thin JNI gateway to libchesscoach_native.so.
 * All engine-backed calls MUST be invoked off the main thread on dedicated
 * coach/opponent coroutine dispatchers.
 */
object NativeBridge {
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
    external fun nativeStartEngines(stockfishPath: String, threads: Int, hashMb: Int): String
    external fun nativeStopEngines()
    external fun nativeEngineStatus(): String

    external fun nativeSnapshot(): String
    external fun nativeListTabs(): String
    external fun nativeCreateTab(id: String, playMode: Boolean, humanColor: Int, elo: Int): String
    external fun nativeSwitchTab(id: String): String
    external fun nativeCloseTab(id: String): String
    external fun nativeNewGame(playMode: Boolean, humanColor: Int, elo: Int): String
    external fun nativeSetSettings(
        depth: Int,
        threads: Int,
        hashMb: Int,
        oppMs: Int,
        oppElo: Int,
        liveCoaching: Boolean,
        showArrows: Boolean,
        explainTerms: Boolean
    ): String
    external fun nativeSetLevel(level: Int): String

    external fun nativeLegalMovesFrom(sq: Int): String
    external fun nativeApplyUciMove(uci: String, user: Boolean): String
    external fun nativeUndo(): String
    external fun nativeGoTo(ply: Int): String
    external fun nativeStepBack(): String
    external fun nativeStepFwd(): String
    external fun nativeFlip(): String
    external fun nativeToggleBestArrow(): String

    external fun nativeStartPreview(kind: String, ply: Int, altIndex: Int): String
    external fun nativeStepPreview(delta: Int): String
    external fun nativeEndPreview(): String

    external fun nativeCancelActiveWork()
    external fun nativeRequestOpponentMove(): String
    external fun nativeReviewPly(ply: Int): String
    external fun nativeRunFullReview(): String
    external fun nativeGetHint(): String
    external fun nativeAnalyzePosition(): String
    external fun nativeGetThreats(): String
    external fun nativeGetSummary(): String

    external fun nativeLoadPgn(pgnText: String, asSide: Int): String
    external fun nativeLoadFen(fen: String): String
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

    external fun nativeAskCoach(question: String): String
    external fun nativeGetProgress(): String
    external fun nativeSaveProgress(): String
}
