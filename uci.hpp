// uci.hpp - talk to a UCI engine (Stockfish) through pipes.
#pragma once
#include <fcntl.h>
#include <signal.h>
#include <sys/types.h>
#include <sys/wait.h>
#include <unistd.h>

#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <sstream>
#include <stdexcept>
#include <string>
#include <vector>

namespace ch {

// Score from the point of view of the side to move.
// mate: v>0 -> side to move mates in v, v<0 -> is mated in -v.
// v == -1000 with mate is a sentinel for "already checkmated".
struct Score {
	bool mate = false;
	int v = 0;
	Score neg() const { Score s; s.mate = mate; s.v = -v; return s; }
	int cp() const {
		if (!mate) return v;
		return v > 0 ? 10000 - v : -10000 - v;
	}
};

// Lichess-style win percentage (0..100) for the side the score belongs to.
inline double winPct(const Score &s) {
	if (s.mate) return s.v > 0 ? 100.0 : 0.0;
	double cp = std::max(-1000, std::min(1000, s.v));
	return 50.0 + 50.0 * (2.0 / (1.0 + std::exp(-0.00368208 * cp)) - 1.0);
}

struct Line {
	Score score;
	std::vector<std::string> pv;
	int depth = 0;
};

struct Analysis {
	std::vector<Line> lines; // index = multipv-1
	std::string best;
};

class Engine {
	pid_t pid_ = -1;
	int wfd_ = -1;
	FILE *rf_ = nullptr;
	char *buf_ = nullptr;
	size_t cap_ = 0;
	std::string name_;
	std::string lastPath_;
	std::vector<std::pair<std::string, std::string>> savedOptions_;

  public:
	Engine() = default;
	Engine(const Engine &) = delete;
	Engine &operator=(const Engine &) = delete;
	~Engine() { stop(); }

	const std::string &name() const { return name_; }
	const std::string &path() const { return lastPath_; }

	bool isRunning() {
		if (pid_ <= 0 || wfd_ < 0 || !rf_) return false;
		int st = 0;
		pid_t r = waitpid(pid_, &st, WNOHANG);
		if (r == pid_ || r < 0) {
			if (wfd_ >= 0) { close(wfd_); wfd_ = -1; }
			if (rf_) { fclose(rf_); rf_ = nullptr; }
			pid_ = -1;
			return false;
		}
		return true;
	}

	bool start(const std::string &path, std::string &err) {
		stop();
		lastPath_ = path;
		signal(SIGPIPE, SIG_IGN);
		int in[2], out[2];
		if (pipe(in) || pipe(out)) { err = "pipe failed"; return false; }
		pid_ = fork();
		if (pid_ < 0) {
			close(in[0]); close(in[1]); close(out[0]); close(out[1]);
			err = "fork failed";
			return false;
		}
		if (pid_ == 0) {
			dup2(in[0], 0);
			dup2(out[1], 1);
			int nul = open("/dev/null", O_WRONLY);
			if (nul >= 0) { dup2(nul, 2); close(nul); }
			close(in[0]); close(in[1]); close(out[0]); close(out[1]);
			char *argv[] = {const_cast<char *>(path.c_str()), nullptr};
			if (path.find('/') != std::string::npos) execv(path.c_str(), argv);
			else execvp(path.c_str(), argv);
			_exit(127);
		}
		close(in[0]);
		close(out[1]);
		wfd_ = in[1];
		rf_ = fdopen(out[0], "r");
		if (!rf_) { close(out[0]); err = "fdopen failed"; stop(); return false; }
		send("uci");
		std::string l;
		bool ok = false;
		while (recv(l)) {
			if (l.rfind("id name ", 0) == 0) name_ = l.substr(8);
			if (l == "uciok") { ok = true; break; }
		}
		if (!ok) { err = "'" + path + "' did not answer the UCI handshake"; stop(); return false; }
		try { ready(); } catch (const std::exception &e) { err = e.what(); stop(); return false; }
		return true;
	}

	bool restart(std::string &err) {
		if (lastPath_.empty()) { err = "no engine path configured"; return false; }
		auto opts = savedOptions_;
		if (!start(lastPath_, err)) return false;
		for (const auto &kv : opts) option(kv.first, kv.second);
		try { ready(); } catch (const std::exception &e) { err = e.what(); stop(); return false; }
		return true;
	}

	void stop() {
		if (pid_ > 0) {
			send("quit");
			if (wfd_ >= 0) close(wfd_);
			wfd_ = -1;
			if (rf_) fclose(rf_);
			rf_ = nullptr;
			kill(pid_, SIGTERM);
			int st;
			waitpid(pid_, &st, 0);
			pid_ = -1;
		} else {
			if (wfd_ >= 0) { close(wfd_); wfd_ = -1; }
			if (rf_) { fclose(rf_); rf_ = nullptr; }
		}
		free(buf_);
		buf_ = nullptr;
		cap_ = 0;
	}

	void send(const std::string &s) {
		if (wfd_ < 0) return;
		std::string l = s + "\n";
		ssize_t r = write(wfd_, l.c_str(), l.size());
		(void)r;
	}
	bool recv(std::string &line) {
		if (!rf_) return false;
		ssize_t n = getline(&buf_, &cap_, rf_);
		if (n < 0) return false;
		while (n > 0 && (buf_[n - 1] == '\n' || buf_[n - 1] == '\r')) n--;
		line.assign(buf_, n);
		return true;
	}
	void option(const std::string &n, const std::string &v) {
		if (n != "MultiPV") {
			bool found = false;
			for (auto &kv : savedOptions_) {
				if (kv.first == n) { kv.second = v; found = true; break; }
			}
			if (!found) savedOptions_.emplace_back(n, v);
		}
		send("setoption name " + n + " value " + v);
	}
	void ready() {
		send("isready");
		std::string l;
		while (recv(l)) if (l == "readyok") return;
		throw std::runtime_error("engine closed unexpectedly");
	}
	void newGame() { send("ucinewgame"); ready(); }

	// depth or movetime(ms); movetime wins if > 0
	Analysis analyse(const std::string &fen, int depth, int movetime, int mpv = 1) {
		option("MultiPV", std::to_string(mpv));
		send("position fen " + fen);
		send(movetime > 0 ? "go movetime " + std::to_string(movetime) : "go depth " + std::to_string(depth));
		Analysis a;
		std::string l;
		while (recv(l)) {
			if (l.rfind("bestmove", 0) == 0) {
				std::istringstream is(l);
				std::string t, m;
				is >> t >> m;
				a.best = (m == "(none)" || m == "0000") ? "" : m;
				return a;
			}
			if (l.rfind("info", 0) != 0) continue;
			std::istringstream is(l);
			std::string t;
			is >> t;
			int depth_ = 0, mp = 1;
			Score sc;
			bool hasScore = false, bound = false;
			std::vector<std::string> pv;
			while (is >> t) {
				if (t == "depth") is >> depth_;
				else if (t == "multipv") is >> mp;
				else if (t == "score") {
					std::string k;
					int v = 0;
					is >> k >> v;
					sc.mate = (k == "mate");
					sc.v = v;
					hasScore = true;
				} else if (t == "lowerbound" || t == "upperbound") bound = true;
				else if (t == "pv") {
					std::string m;
					while (is >> m) pv.push_back(m);
				} else if (t == "string") break;
			}
			if (!hasScore || pv.empty() || bound || mp < 1 || mp > 32) continue;
			if ((int)a.lines.size() < mp) a.lines.resize(mp);
			a.lines[mp - 1].score = sc;
			a.lines[mp - 1].pv = pv;
			a.lines[mp - 1].depth = depth_;
		}
		throw std::runtime_error("engine closed unexpectedly");
	}
};

} // namespace ch
