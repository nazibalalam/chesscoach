// native_bridge.cpp - thin, exception-safe JNI wrapper around ch::bridge::BridgeCore.
#include <jni.h>
#include <string>
#include <vector>

#include "bridge_core.hpp"

namespace {

ch::bridge::BridgeCore &core() {
	static ch::bridge::BridgeCore instance;
	return instance;
}

std::string fromJString(JNIEnv *env, jstring s) {
	if (!s) return "";
	const char *utf = env->GetStringUTFChars(s, nullptr);
	if (!utf) return "";
	std::string out(utf);
	env->ReleaseStringUTFChars(s, utf);
	return out;
}

jstring toJString(JNIEnv *env, const std::string &s) {
	return env->NewStringUTF(s.c_str());
}

template <class Fn>
jstring safeCall(JNIEnv *env, Fn &&fn) {
	try {
		return toJString(env, fn());
	} catch (const std::exception &e) {
		return toJString(env, ch::jutil::errorJson(e.what()));
	} catch (...) {
		return toJString(env, ch::jutil::errorJson("Unexpected native error"));
	}
}

std::vector<std::string> fromStringArray(JNIEnv *env, jobjectArray arr) {
	std::vector<std::string> out;
	if (!arr) return out;
	jsize n = env->GetArrayLength(arr);
	out.reserve(n);
	for (jsize i = 0; i < n; i++) {
		auto elem = static_cast<jstring>(env->GetObjectArrayElement(arr, i));
		out.push_back(fromJString(env, elem));
		if (elem) env->DeleteLocalRef(elem);
	}
	return out;
}

} // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeInit(JNIEnv *env, jobject, jstring filesDir) {
	try { core().init(fromJString(env, filesDir)); } catch (...) {}
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeReloadProgress(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().reloadProgressJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeStartEngines(JNIEnv *env, jobject, jstring stockfishPath) {
	return safeCall(env, [&] { return core().startEngines(fromJString(env, stockfishPath)); });
}

JNIEXPORT void JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeStopEngines(JNIEnv *, jobject) {
	try { core().stopEngines(); } catch (...) {}
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeEngineStatus(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().engineStatusJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeSnapshot(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().snapshotJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeExportGame(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().exportGameJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeNewGame(
    JNIEnv *env, jobject, jstring gameId, jstring title,
    jboolean playMode, jint humanColor, jint elo, jboolean assisted, jboolean excludedFromProgress) {
	return safeCall(env, [&] {
		return core().newGameJson(
		    fromJString(env, gameId), fromJString(env, title),
		    playMode == JNI_TRUE, humanColor, elo,
		    assisted == JNI_TRUE, excludedFromProgress == JNI_TRUE);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeNewGameWithControllers(
    JNIEnv *env, jobject, jstring gameId, jstring title,
    jboolean whiteIsEngine, jboolean blackIsEngine,
    jint whiteElo, jint blackElo,
    jboolean whiteLimitStrength, jboolean blackLimitStrength,
    jboolean assisted, jboolean excludedFromProgress) {
	return safeCall(env, [&] {
		return core().newGameWithControllersJson(
		    fromJString(env, gameId), fromJString(env, title),
		    whiteIsEngine == JNI_TRUE, blackIsEngine == JNI_TRUE,
		    whiteElo, blackElo,
		    whiteLimitStrength == JNI_TRUE, blackLimitStrength == JNI_TRUE,
		    assisted == JNI_TRUE, excludedFromProgress == JNI_TRUE);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeConfigureControllers(
    JNIEnv *env, jobject,
    jboolean whiteIsEngine, jboolean blackIsEngine,
    jint whiteElo, jint blackElo,
    jboolean whiteLimitStrength, jboolean blackLimitStrength) {
	return safeCall(env, [&] {
		return core().configureControllersJson(
		    whiteIsEngine == JNI_TRUE, blackIsEngine == JNI_TRUE,
		    whiteElo, blackElo,
		    whiteLimitStrength == JNI_TRUE, blackLimitStrength == JNI_TRUE);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeStartFromPosition(
    JNIEnv *env, jobject, jstring gameId, jstring title, jstring fen,
    jint humanColor, jint elo, jboolean assisted, jboolean excludedFromProgress) {
	return safeCall(env, [&] {
		return core().startFromPositionJson(
		    fromJString(env, gameId), fromJString(env, title), fromJString(env, fen),
		    humanColor, elo, assisted == JNI_TRUE, excludedFromProgress == JNI_TRUE);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRestoreGame(
    JNIEnv *env, jobject,
    jstring gameId, jstring title, jstring mode, jint humanColor, jint analyseAs,
    jstring startFen, jobjectArray uciMoves, jstring result, jboolean resigned,
    jboolean isVariation, jint branchPly, jboolean assisted, jboolean excludedFromProgress,
    jstring whiteName, jstring blackName, jstring eventName, jint cursorPly) {
	return safeCall(env, [&] {
		return core().restoreGameJson(
		    fromJString(env, gameId), fromJString(env, title), fromJString(env, mode),
		    humanColor, analyseAs, fromJString(env, startFen), fromStringArray(env, uciMoves),
		    fromJString(env, result), resigned == JNI_TRUE, isVariation == JNI_TRUE, branchPly,
		    assisted == JNI_TRUE, excludedFromProgress == JNI_TRUE,
		    fromJString(env, whiteName), fromJString(env, blackName), fromJString(env, eventName),
		    cursorPly);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRestoreGameWithControllers(
    JNIEnv *env, jobject,
    jstring gameId, jstring title, jstring mode, jint humanColor, jint analyseAs,
    jstring startFen, jobjectArray uciMoves, jstring result, jboolean resigned,
    jboolean isVariation, jint branchPly, jboolean assisted, jboolean excludedFromProgress,
    jstring whiteName, jstring blackName, jstring eventName, jint cursorPly,
    jboolean whiteIsEngine, jboolean blackIsEngine,
    jint whiteElo, jint blackElo,
    jboolean whiteLimitStrength, jboolean blackLimitStrength) {
	return safeCall(env, [&] {
		return core().restoreGameJson(
		    fromJString(env, gameId), fromJString(env, title), fromJString(env, mode),
		    humanColor, analyseAs, fromJString(env, startFen), fromStringArray(env, uciMoves),
		    fromJString(env, result), resigned == JNI_TRUE, isVariation == JNI_TRUE, branchPly,
		    assisted == JNI_TRUE, excludedFromProgress == JNI_TRUE,
		    fromJString(env, whiteName), fromJString(env, blackName), fromJString(env, eventName),
		    cursorPly, true,
		    whiteIsEngine == JNI_TRUE, blackIsEngine == JNI_TRUE,
		    whiteElo, blackElo,
		    whiteLimitStrength == JNI_TRUE, blackLimitStrength == JNI_TRUE);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeSetGameMeta(
    JNIEnv *env, jobject, jstring gameId, jstring title, jboolean assisted, jboolean excludedFromProgress) {
	return safeCall(env, [&] {
		return core().setGameMetaJson(
		    fromJString(env, gameId), fromJString(env, title),
		    assisted == JNI_TRUE, excludedFromProgress == JNI_TRUE);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeSetSettings(
    JNIEnv *env, jobject, jint depth, jint oppElo, jboolean liveCoaching, jboolean showArrows, jboolean explainTerms,
    jint multiPv, jint searchTimeMs, jint oppMs, jint threads, jint hashMb, jboolean limitStrength) {
	return safeCall(env, [&] {
		return core().setSettingsJson(
		    depth, oppElo, liveCoaching == JNI_TRUE, showArrows == JNI_TRUE, explainTerms == JNI_TRUE,
		    multiPv, searchTimeMs, oppMs, threads, hashMb, limitStrength == JNI_TRUE);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeSetLevel(JNIEnv *env, jobject, jint level) {
	return safeCall(env, [&] { return core().setLevelJson(level); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeLegalMovesFrom(JNIEnv *env, jobject, jint sq) {
	return safeCall(env, [&] { return core().legalMovesFromJson(sq); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeLegalMovesForFenAndMoves(
    JNIEnv *env, jobject, jstring startFen, jobjectArray uciMoves) {
	return safeCall(env, [&] {
		return core().legalMovesForFenAndMovesJson(fromJString(env, startFen), fromStringArray(env, uciMoves));
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeApplyUciMove(JNIEnv *env, jobject, jstring uci, jboolean user) {
	return safeCall(env, [&] { return core().applyUciMoveJson(fromJString(env, uci), user == JNI_TRUE); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeResign(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().resignJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeUndo(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().undoJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGoTo(JNIEnv *env, jobject, jint ply) {
	return safeCall(env, [&] { return core().goToJson(ply); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeStepBack(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().stepBackJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeStepFwd(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().stepFwdJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGoToNode(JNIEnv *env, jobject, jint nodeId) {
	return safeCall(env, [&] { return core().goToNodeJson(nodeId); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeReturnToGame(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().returnToGameJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeDeleteVariation(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().deleteVariationJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeFlip(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().flipJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeToggleBestArrow(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().toggleBestArrowJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeStartPreview(JNIEnv *env, jobject, jstring kind, jint ply, jint altIndex, jint stepIdx) {
	return safeCall(env, [&] { return core().startPreviewJson(fromJString(env, kind), ply, altIndex, stepIdx); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeStartPreviewLine(JNIEnv *env, jobject, jstring fen, jobjectArray uciMoves, jint stepIdx) {
	return safeCall(env, [&] { return core().startPreviewLineJson(fromJString(env, fen), fromStringArray(env, uciMoves), stepIdx); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeStepPreview(JNIEnv *env, jobject, jint delta) {
	return safeCall(env, [&] { return core().stepPreviewJson(delta); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeEndPreview(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().endPreviewJson(); });
}

JNIEXPORT void JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeCancelActiveWork(JNIEnv *, jobject) {
	try { core().cancelActiveWork(); } catch (...) {}
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeCheckSafetyNet(JNIEnv *env, jobject, jstring prevFen, jstring userUci) {
	return safeCall(env, [&] { return core().checkSafetyNetJson(fromJString(env, prevFen), fromJString(env, userUci)); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetThreatsAgainst(JNIEnv *env, jobject, jstring fen, jint victimColor) {
	return safeCall(env, [&] { return core().getThreatsAgainstJson(fromJString(env, fen), victimColor); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRequestOpponentMove(JNIEnv *env, jobject, jint sessionId) {
	return safeCall(env, [&] { return core().requestOpponentMoveJson(sessionId); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeReviewPly(JNIEnv *env, jobject, jint sessionId, jint ply) {
	return safeCall(env, [&] { return core().reviewPlyJson(sessionId, ply); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRunFullReview(JNIEnv *env, jobject thiz, jint sessionId) {
	return safeCall(env, [&] {
		jclass cls = env->GetObjectClass(thiz);
		jmethodID onProg = env->GetMethodID(cls, "onReviewProgress", "(II)V");
		auto cb = [&](int cur, int total) {
			if (onProg) {
				env->CallVoidMethod(thiz, onProg, cur, total);
				if (env->ExceptionCheck()) env->ExceptionClear();
			}
		};
		std::string res = core().runFullReviewJson(sessionId, cb);
		env->DeleteLocalRef(cls);
		return res;
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetHint(JNIEnv *env, jobject, jint sessionId) {
	return safeCall(env, [&] { return core().getHintJson(sessionId); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeAnalyzePosition(JNIEnv *env, jobject, jint sessionId) {
	return safeCall(env, [&] { return core().analyzePositionJson(sessionId); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetThreats(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().getThreatsJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetSummary(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().getSummaryJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetReviewAt(JNIEnv *env, jobject, jint ply) {
	return safeCall(env, [&] { return core().getReviewAtJson(ply); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeValidateImport(JNIEnv *env, jobject, jstring text) {
	return safeCall(env, [&] { return core().validateImportJson(fromJString(env, text)); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeLoadPgn(JNIEnv *env, jobject, jstring gameId, jstring title, jstring pgnText, jint asSide) {
	return safeCall(env, [&] {
		return core().loadPgnJson(fromJString(env, gameId), fromJString(env, title), fromJString(env, pgnText), asSide);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeLoadFen(JNIEnv *env, jobject, jstring gameId, jstring title, jstring fen) {
	return safeCall(env, [&] {
		return core().loadFenJson(fromJString(env, gameId), fromJString(env, title), fromJString(env, fen));
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeExportPgn(JNIEnv *env, jobject, jboolean annotated) {
	return safeCall(env, [&] { return core().exportPgnJson(annotated == JNI_TRUE); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetLessons(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().getLessonsJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetLessonDetail(JNIEnv *env, jobject, jstring id) {
	return safeCall(env, [&] { return core().getLessonDetailJson(fromJString(env, id)); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeCompleteLesson(JNIEnv *env, jobject, jstring id) {
	return safeCall(env, [&] { return core().completeLessonJson(fromJString(env, id)); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetPuzzleThemes(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().getPuzzleThemesJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativePickPuzzle(JNIEnv *env, jobject, jstring theme, jstring excludeId) {
	return safeCall(env, [&] { return core().pickPuzzleJson(fromJString(env, theme), fromJString(env, excludeId)); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetMistakePuzzles(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().getMistakePuzzlesJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRecordPuzzleResult(JNIEnv *env, jobject, jstring id, jobjectArray themes, jboolean solved, jint rating, jint hintsUsed) {
	return safeCall(env, [&] {
		return core().recordPuzzleResultJson(fromJString(env, id), fromStringArray(env, themes), solved == JNI_TRUE, rating, hintsUsed);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGenerateQuiz(JNIEnv *env, jobject, jstring kind, jint count) {
	return safeCall(env, [&] { return core().generateQuizJson(fromJString(env, kind), count); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRecordQuizResult(JNIEnv *env, jobject, jstring kind, jint score, jint total) {
	return safeCall(env, [&] { return core().recordQuizResultJson(fromJString(env, kind), score, total); });
}

JNIEXPORT jboolean JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeAskNeedsEngine(JNIEnv *env, jobject, jstring question) {
	try {
		return core().askNeedsEngine(fromJString(env, question)) ? JNI_TRUE : JNI_FALSE;
	} catch (...) {
		return JNI_FALSE;
	}
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeAskCoach(JNIEnv *env, jobject, jint sessionId, jstring question) {
	return safeCall(env, [&] { return core().askCoachJson(sessionId, fromJString(env, question)); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetProgress(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().getProgressJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeSaveProgress(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().saveProgressJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRecordCurrentGameProgress(JNIEnv *env, jobject, jint sessionId) {
	return safeCall(env, [&] { return core().recordCurrentGameProgressJson(sessionId); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetOpeningHub(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().getOpeningHubJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeInspectOpeningPosition(
    JNIEnv *env, jobject, jstring fen, jstring familyId, jstring expectedUci) {
	return safeCall(env, [&] {
		return core().inspectOpeningPositionJson(
		    fromJString(env, fen), fromJString(env, familyId), fromJString(env, expectedUci));
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativePickOpeningSparringReply(
    JNIEnv *env, jobject, jstring fen, jstring familyId, jstring preferredUci, jboolean preferSurprise) {
	return safeCall(env, [&] {
		return core().pickOpeningSparringReplyJson(
		    fromJString(env, fen), fromJString(env, familyId), fromJString(env, preferredUci), preferSurprise == JNI_TRUE);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeEvaluateOpeningMove(
    JNIEnv *env, jobject, jstring prevFen, jstring userUci, jstring familyId, jstring expectedUci) {
	return safeCall(env, [&] {
		return core().evaluateOpeningMoveJson(
		    fromJString(env, prevFen), fromJString(env, userUci), fromJString(env, familyId), fromJString(env, expectedUci));
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetOpeningTraps(JNIEnv *env, jobject, jstring familyId) {
	return safeCall(env, [&] { return core().getOpeningTrapsJson(fromJString(env, familyId)); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetOpeningQuizzes(JNIEnv *env, jobject, jstring familyId) {
	return safeCall(env, [&] { return core().getOpeningQuizzesJson(fromJString(env, familyId)); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetOpeningConcepts(JNIEnv *env, jobject, jstring familyId) {
	return safeCall(env, [&] { return core().getOpeningConceptsJson(fromJString(env, familyId)); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRecordOpeningRun(
    JNIEnv *env, jobject, jstring familyId, jint accuracyPct, jint blundersInRun, jboolean cleanRun) {
	return safeCall(env, [&] {
		return core().recordOpeningRunJson(fromJString(env, familyId), accuracyPct, blundersInRun, cleanRun == JNI_TRUE);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRecordOpeningTrap(
    JNIEnv *env, jobject, jstring trapId, jboolean solved) {
	return safeCall(env, [&] {
		return core().recordOpeningTrapJson(fromJString(env, trapId), solved == JNI_TRUE);
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRecordOpeningQuiz(JNIEnv *env, jobject, jboolean correct) {
	return safeCall(env, [&] { return core().recordOpeningQuizJson(correct == JNI_TRUE); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRecordOpeningConcept(JNIEnv *env, jobject, jboolean correct) {
	return safeCall(env, [&] { return core().recordOpeningConceptJson(correct == JNI_TRUE); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeResetOpeningProgress(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().resetOpeningProgressJson(); });
}

JNIEXPORT void JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeCancelOpeningPunish(JNIEnv *, jobject) {
	try { core().cancelOpeningPunish(); } catch (...) {}
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeAnalyzeOpeningPunish(
    JNIEnv *env, jobject, jint requestId, jstring prevFen, jstring playedUci) {
	return safeCall(env, [&] {
		return core().analyzeOpeningPunishJson(requestId, fromJString(env, prevFen), fromJString(env, playedUci));
	});
}

} // extern "C"
