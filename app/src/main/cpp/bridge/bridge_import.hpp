// bridge_import.hpp - BridgeCore PGN/FEN import validation, loading, and export.
#pragma once
#include "bridge_core_base.hpp"

namespace ch::bridge {

// ---- PGN / FEN
inline std::string BridgeCore::validateImportJson(const std::string &text) {
	Import imp = parseImport(text);
	std::string kind = "none";
	if (imp.kind == Import::Fen) kind = "fen";
	else if (imp.kind == Import::Pgn) kind = "pgn";
	return J::Obj()
	    .kv("ok", true)
	    .kv("valid", imp.kind != Import::None)
	    .kv("kind", kind)
	    .kv("summary", imp.summary)
	    .kv("error", imp.error)
	    .done();
}

inline std::string BridgeCore::loadPgnJson(const std::string &gameId, const std::string &title, const std::string &text, int asSide) {
	std::string err;
	std::lock_guard<std::mutex> lk(stateMu_);
	auto tmp = std::make_unique<Session>();
	applyDefaultsToLocked(*tmp);
	if (!tmp->loadPgnText(text, asSide, err)) return J::errorJson(err);
	session_ = std::move(tmp);
	meta_.gameId = gameId.empty() ? "game-pgn" : gameId;
	std::string w = session_->tags.count("White") ? session_->tags["White"] : "";
	std::string b = session_->tags.count("Black") ? session_->tags["Black"] : "";
	std::string derived = (!w.empty() && !b.empty() && w != "?" && b != "?") ? (w + " vs " + b) : "Imported PGN";
	meta_.gameTitle = title.empty() ? derived : title;
	meta_.isVariation = false;
	meta_.branchPly = -1;
	meta_.assisted = false;
	meta_.excludedFromProgress = false;
	meta_.resigned = false;
	checkTerminalStateLocked();
	bumpSessionLocked();
	return snapshotLocked();
}

inline std::string BridgeCore::loadFenJson(const std::string &gameId, const std::string &title, const std::string &fen) {
	std::string err;
	std::lock_guard<std::mutex> lk(stateMu_);
	auto tmp = std::make_unique<Session>();
	applyDefaultsToLocked(*tmp);
	if (!tmp->loadFenText(fen, err)) return J::errorJson(err);
	session_ = std::move(tmp);
	meta_.gameId = gameId.empty() ? "game-fen" : gameId;
	meta_.gameTitle = title.empty() ? "Custom position" : title;
	meta_.isVariation = false;
	meta_.branchPly = -1;
	meta_.assisted = false;
	meta_.excludedFromProgress = false;
	meta_.resigned = false;
	checkTerminalStateLocked();
	bumpSessionLocked();
	return snapshotLocked();
}

inline std::string BridgeCore::exportPgnJson(bool annotated) {
	std::lock_guard<std::mutex> lk(stateMu_);
	if (!annotated) return J::Obj().kv("ok", true).kv("pgn", session_->exportPgnString()).done();
	std::string err;
	std::string pgn = session_->exportAnnotatedPgnString(err);
	if (!err.empty()) return J::errorJson(err);
	return J::Obj().kv("ok", true).kv("pgn", pgn).done();
}


} // namespace ch::bridge
