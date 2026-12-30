// managed_engine.hpp - thread-safe Stockfish UCI holder with auto-restart and depth cache.
#pragma once
#include <algorithm>
#include <map>
#include <memory>
#include <mutex>
#include <stdexcept>
#include <string>

#include "../coaching/coach.hpp"
#include "../engine/uci.hpp"

namespace ch {

// Thread-safe engine holder with automatic restart if Android kills Stockfish.
class ManagedEngine {
	std::mutex mu_;
	std::unique_ptr<Engine> eng_;
	std::string path_;
	int threads_ = 1;
	int hashMb_ = 64;
	std::map<std::string, Analysis> cache_;

  public:
	bool start(const std::string &path, int threads, int hashMb, std::string &err) {
		std::lock_guard<std::mutex> lk(mu_);
		path_ = path;
		threads_ = std::max(1, threads);
		hashMb_ = std::max(16, hashMb);
		eng_ = std::make_unique<Engine>();
		if (!eng_->start(path_, err)) {
			eng_.reset();
			return false;
		}
		eng_->option("Threads", std::to_string(threads_));
		eng_->option("Hash", std::to_string(hashMb_));
		try {
			eng_->ready();
		} catch (const std::exception &e) {
			err = e.what();
			eng_.reset();
			return false;
		}
		cache_.clear();
		return true;
	}

	void stop() {
		std::lock_guard<std::mutex> lk(mu_);
		eng_.reset();
	}

	bool ready() {
		std::lock_guard<std::mutex> lk(mu_);
		return eng_ && eng_->isRunning();
	}

	std::string name() {
		std::lock_guard<std::mutex> lk(mu_);
		return eng_ ? eng_->name() : "";
	}

	void clearCache() {
		std::lock_guard<std::mutex> lk(mu_);
		cache_.clear();
		if (eng_ && eng_->isRunning()) {
			try { eng_->newGame(); } catch (...) {}
		}
	}

	bool configureOpponentElo(int elo, bool limitStrength = true) {
		std::lock_guard<std::mutex> lk(mu_);
		std::string err;
		if (!ensureAliveLocked(err)) return false;
		try {
			if (!limitStrength) {
				eng_->option("UCI_LimitStrength", "false");
				eng_->option("Skill Level", "20");
			} else if (elo >= 1320) {
				eng_->option("Skill Level", "20");
				eng_->option("UCI_LimitStrength", "true");
				eng_->option("UCI_Elo", std::to_string(std::min(3190, elo)));
			} else {
				eng_->option("UCI_LimitStrength", "false");
				eng_->option("Skill Level", std::to_string(std::max(0, std::min(20, (elo - 600) / 40))));
			}
			eng_->newGame();
			return true;
		} catch (const std::exception &) {
			return false;
		}
	}

	Analysis analyseCached(const Position &P, int depth, int mpv = 3, int movetimeMs = 0) {
		std::lock_guard<std::mutex> lk(mu_);
		if (P.legal().empty()) {
			Analysis a;
			Line l;
			if (P.inCheck()) { l.score.mate = true; l.score.v = -1000; }
			a.lines.push_back(l);
			return a;
		}
		std::string key = P.fen() + "#" + std::to_string(depth) + "#" + std::to_string(mpv);
		if (movetimeMs <= 0) {
			auto it = cache_.find(key);
			if (it != cache_.end()) return it->second;
		}
		std::string err;
		if (!ensureAliveLocked(err)) throw std::runtime_error(err.empty() ? "engine not running" : err);
		Analysis a;
		try {
			a = evalPosition(*eng_, P, depth, movetimeMs, mpv);
		} catch (const std::exception &) {
			// Attempt one clean restart & retry if the OS killed Stockfish mid-search.
			if (!restartLocked(err)) throw std::runtime_error(err.empty() ? "engine closed unexpectedly" : err);
			a = evalPosition(*eng_, P, depth, movetimeMs, mpv);
		}
		if (movetimeMs <= 0) {
			if (cache_.size() > 3000) cache_.clear();
			cache_[key] = a;
		}
		return a;
	}

	// Uncached analysis with cleared engine hash (used by depth-4 Tricky obvious-reply check).
	Analysis analyseClearedHash(const Position &P, int depth, int mpv = 1) {
		std::lock_guard<std::mutex> lk(mu_);
		if (P.legal().empty()) {
			Analysis a;
			Line l;
			if (P.inCheck()) { l.score.mate = true; l.score.v = -1000; }
			a.lines.push_back(l);
			return a;
		}
		std::string err;
		if (!ensureAliveLocked(err)) throw std::runtime_error(err.empty() ? "engine not running" : err);
		try {
			eng_->newGame();
			return evalPosition(*eng_, P, depth, 0, mpv);
		} catch (const std::exception &) {
			if (!restartLocked(err)) throw std::runtime_error(err.empty() ? "engine closed unexpectedly" : err);
			eng_->newGame();
			return evalPosition(*eng_, P, depth, 0, mpv);
		}
	}

	bool configureSideStrength(int elo, bool limitStrength) {
		return configureOpponentElo(elo, limitStrength);
	}

  private:
	bool ensureAliveLocked(std::string &err) {
		if (eng_ && eng_->isRunning()) return true;
		if (path_.empty()) { err = "engine path not set"; return false; }
		return restartLocked(err);
	}
	bool restartLocked(std::string &err) {
		if (path_.empty()) { err = "engine path not set"; return false; }
		if (eng_) {
			if (eng_->restart(err)) return true;
		}
		eng_ = std::make_unique<Engine>();
		if (!eng_->start(path_, err)) { eng_.reset(); return false; }
		eng_->option("Threads", std::to_string(threads_));
		eng_->option("Hash", std::to_string(hashMb_));
		try { eng_->ready(); } catch (const std::exception &e) { err = e.what(); eng_.reset(); return false; }
		return true;
	}
};

} // namespace ch
