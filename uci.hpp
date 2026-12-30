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
	int errfd_ = -1;
	FILE *rf_ = nullptr;
	char *buf_ = nullptr;
	size_t cap_ = 0;
	std::string name_;
	std::string lastPath_;
	std::string stderrTail_;
	std::vector<std::pair<std::string, std::string>> savedOptions_;

	void drainStderr() {
		if (errfd_ < 0) return;
		char tmp[256];
		for (;;) {
			ssize_t n = read(errfd_, tmp, sizeof(tmp));
			if (n <= 0) break;
			stderrTail_.append(tmp, static_cast<size_t>(n));
			if (stderrTail_.size() > 512) {
				stderrTail_.erase(0, stderrTail_.size() - 512);
			}
		}
	}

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
			if (errfd_ >= 0) { close(errfd_); errfd_ = -1; }
			if (rf_) { fclose(rf_); rf_ = nullptr; }
			pid_ = -1;
			return false;
		}
		return true;
	}

	bool start(const std::string &path, std::string &err) {
		stop();
		lastPath_ = path;
		stderrTail_.clear();
		if (access(path.c_str(), X_OK) != 0 && path.find('/') != std::string::npos) {
			err = "cannot execute '" + path + "': " + std::strerror(errno);
			return false;
		}
		signal(SIGPIPE, SIG_IGN);
		int in[2], out[2], errPipe[2], execPipe[2];
		if (pipe(in) || pipe(out)) { err = "pipe failed"; return false; }
		if (pipe(errPipe)) {
			close(in[0]); close(in[1]); close(out[0]); close(out[1]);
			err = "pipe failed";
			return false;
		}
		if (pipe(execPipe)) {
			close(in[0]); close(in[1]); close(out[0]); close(out[1]);
			close(errPipe[0]); close(errPipe[1]);
			err = "pipe failed";
			return false;
		}
		fcntl(execPipe[1], F_SETFD, FD_CLOEXEC);
		const bool useSlash = path.find('/') != std::string::npos;
		const char *cpath = path.c_str();
		pid_ = fork();
		if (pid_ < 0) {
			int fe = errno;
			close(in[0]); close(in[1]); close(out[0]); close(out[1]);
			close(errPipe[0]); close(errPipe[1]);
			close(execPipe[0]); close(execPipe[1]);
			err = std::string("fork failed: ") + std::strerror(fe);
			return false;
		}
		if (pid_ == 0) {
			signal(SIGPIPE, SIG_DFL);
			close(execPipe[0]);
			if (in[0] != STDIN_FILENO) { dup2(in[0], STDIN_FILENO); close(in[0]); }
			if (in[1] != STDIN_FILENO) close(in[1]);
			if (out[1] != STDOUT_FILENO) { dup2(out[1], STDOUT_FILENO); close(out[1]); }
			if (out[0] != STDOUT_FILENO) close(out[0]);
			if (errPipe[1] != STDERR_FILENO) { dup2(errPipe[1], STDERR_FILENO); close(errPipe[1]); }
			if (errPipe[0] != STDERR_FILENO) close(errPipe[0]);
			char *argv[] = {const_cast<char *>(cpath), nullptr};
			if (useSlash) execv(cpath, argv);
			else execvp(cpath, argv);
			int e = errno;
			ssize_t wr = write(execPipe[1], &e, sizeof(e));
			(void)wr;
			close(execPipe[1]);
			_exit(127);
		}
		close(in[0]);
		close(out[1]);
		close(errPipe[1]);
		close(execPipe[1]);
		fcntl(errPipe[0], F_SETFL, O_NONBLOCK);
		wfd_ = in[1];
		errfd_ = errPipe[0];
		rf_ = fdopen(out[0], "r");
		if (!rf_) {
			close(out[0]);
			close(execPipe[0]);
			err = "fdopen failed";
			stop();
			return false;
		}
		send("uci");
		std::string l;
		bool ok = false;
		while (recv(l)) {
			if (l.rfind("id name ", 0) == 0) name_ = l.substr(8);
			if (l == "uciok") { ok = true; break; }
		}
		if (!ok) {
			int execErr = 0;
			ssize_t er = read(execPipe[0], &execErr, sizeof(execErr));
			close(execPipe[0]);
			drainStderr();
			int st = 0;
			bool reaped = false;
			if (pid_ > 0) {
				if (waitpid(pid_, &st, 0) == pid_) reaped = true;
				pid_ = -1;
			}
			while (!stderrTail_.empty() && (stderrTail_.back() == '\n' || stderrTail_.back() == '\r')) {
				stderrTail_.pop_back();
			}
			if (er == static_cast<ssize_t>(sizeof(execErr)) && execErr != 0) {
				err = "failed to execute '" + path + "': " + std::strerror(execErr) +
				      " (errno=" + std::to_string(execErr) + ")";
			} else if (reaped && WIFSIGNALED(st)) {
				err = "'" + path + "' crashed during UCI handshake (signal " +
				      std::to_string(WTERMSIG(st)) + ")";
			} else if (reaped && WIFEXITED(st)) {
				err = "'" + path + "' did not answer the UCI handshake (exit " +
				      std::to_string(WEXITSTATUS(st)) + ")";
			} else {
				err = "'" + path + "' did not answer the UCI handshake";
			}
			if (!stderrTail_.empty()) err += ": " + stderrTail_;
			stop();
			return false;
		}
		close(execPipe[0]);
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
			if (errfd_ >= 0) close(errfd_);
			errfd_ = -1;
			if (rf_) fclose(rf_);
			rf_ = nullptr;
			kill(pid_, SIGTERM);
			int st;
			waitpid(pid_, &st, 0);
			pid_ = -1;
		} else {
			if (wfd_ >= 0) { close(wfd_); wfd_ = -1; }
			if (errfd_ >= 0) { close(errfd_); errfd_ = -1; }
			if (rf_) { fclose(rf_); rf_ = nullptr; }
		}
		free(buf_);
		buf_ = nullptr;
		cap_ = 0;
	}

	void send(const std::string &s) {
		if (wfd_ < 0) return;
		std::string l = s + "\n";
		const char *p = l.data();
		size_t left = l.size();
		while (left > 0) {
			ssize_t r = write(wfd_, p, left);
			if (r > 0) {
				p += r;
				left -= static_cast<size_t>(r);
			} else if (r < 0 && errno == EINTR) {
				continue;
			} else {
				break;
			}
		}
	}
	bool recv(std::string &line) {
		if (!rf_) return false;
		drainStderr();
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
