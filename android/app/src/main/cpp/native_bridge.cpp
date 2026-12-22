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
		env->DeleteLocalRef(elem);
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
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeStartEngines(JNIEnv *env, jobject, jstring stockfishPath, jint threads, jint hashMb) {
	return safeCall(env, [&] {
		return core().startEngines(fromJString(env, stockfishPath), threads, hashMb);
	});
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
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeListTabs(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().listTabsJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeCreateTab(JNIEnv *env, jobject, jstring id, jboolean playMode, jint humanColor, jint elo) {
	return safeCall(env, [&] { return core().createTabJson(fromJString(env, id), playMode == JNI_TRUE, humanColor, elo); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeSwitchTab(JNIEnv *env, jobject, jstring id) {
	return safeCall(env, [&] { return core().switchTabJson(fromJString(env, id)); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeCloseTab(JNIEnv *env, jobject, jstring id) {
	return safeCall(env, [&] { return core().closeTabJson(fromJString(env, id)); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeNewGame(JNIEnv *env, jobject, jboolean playMode, jint humanColor, jint elo) {
	return safeCall(env, [&] { return core().newGameJson(playMode == JNI_TRUE, humanColor, elo); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeSetSettings(JNIEnv *env, jobject, jint depth, jint threads, jint hashMb, jint oppMs, jint oppElo, jboolean liveCoaching, jboolean showArrows, jboolean explainTerms) {
	return safeCall(env, [&] {
		return core().setSettingsJson(depth, threads, hashMb, oppMs, oppElo, liveCoaching == JNI_TRUE, showArrows == JNI_TRUE, explainTerms == JNI_TRUE);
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
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeApplyUciMove(JNIEnv *env, jobject, jstring uci, jboolean user) {
	return safeCall(env, [&] { return core().applyUciMoveJson(fromJString(env, uci), user == JNI_TRUE); });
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
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeFlip(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().flipJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeToggleBestArrow(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().toggleBestArrowJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeStartPreview(JNIEnv *env, jobject, jstring kind, jint ply, jint altIndex) {
	return safeCall(env, [&] { return core().startPreviewJson(fromJString(env, kind), ply, altIndex); });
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
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRequestOpponentMove(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().requestOpponentMoveJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeReviewPly(JNIEnv *env, jobject, jint ply) {
	return safeCall(env, [&] { return core().reviewPlyJson(ply); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeRunFullReview(JNIEnv *env, jobject thiz) {
	return safeCall(env, [&] {
		jclass cls = env->GetObjectClass(thiz);
		jmethodID onProg = env->GetMethodID(cls, "onReviewProgress", "(II)V");
		auto cb = [&](int cur, int total) {
			if (onProg) env->CallVoidMethod(thiz, onProg, cur, total);
		};
		std::string res = core().runFullReviewJson(cb);
		env->DeleteLocalRef(cls);
		return res;
	});
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetHint(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().getHintJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeAnalyzePosition(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().analyzePositionJson(); });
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
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeLoadPgn(JNIEnv *env, jobject, jstring pgnText, jint asSide) {
	return safeCall(env, [&] { return core().loadPgnJson(fromJString(env, pgnText), asSide); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeLoadFen(JNIEnv *env, jobject, jstring fen) {
	return safeCall(env, [&] { return core().loadFenJson(fromJString(env, fen)); });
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

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeAskCoach(JNIEnv *env, jobject, jstring question) {
	return safeCall(env, [&] { return core().askCoachJson(fromJString(env, question)); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeGetProgress(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().getProgressJson(); });
}

JNIEXPORT jstring JNICALL
Java_com_chesscoach_app_nativebridge_NativeBridge_nativeSaveProgress(JNIEnv *env, jobject) {
	return safeCall(env, [&] { return core().saveProgressJson(); });
}

} // extern "C"
