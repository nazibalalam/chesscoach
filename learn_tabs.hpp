// learn_tabs.hpp - the teaching tabs: Learn (lessons), Train (puzzles), Quiz, Ask the Coach, Progress.
// Each tab is a self-contained widget; the main window gives them engine access and shared state through Services.
#pragma once
#include <random>

#include "ask.hpp"
#include "quiz.hpp"
#include "report.hpp"
#include "widgets.hpp"

struct Services {
	// asynchronous engine analysis (the callback runs on the GUI thread)
	std::function<void(const Position &, int mpv, std::function<void(Analysis)>)> analyse;
	std::function<Position()> currentPosition;
	std::function<const Review *()> selectedReview;
	std::function<Level()> level;
	std::function<void(int)> switchTab;
	std::function<std::vector<Puzzle>()> mistakePuzzles;
	std::function<void(const std::vector<std::string> &)> showArrows; // draw UCI moves on the main board
	std::function<bool()> engineOk;
	Progress *progress = nullptr;
	std::function<void()> save;
	enum Tab { PlayTab = 0, LearnT = 1, TrainT = 2, QuizT = 3, AskT = 4, ProgressT = 5 };
};

static const char *HTML_HEAD = "<html><body style='font-size:14px;'>";
static QString html(const QString &body) { return QString(HTML_HEAD) + body + "</body></html>"; }
static QString cssBox(const QString &color, const QString &inner) { return "<table width='100%' cellspacing='0' cellpadding='7' bgcolor='" + color + "'><tr><td>" + inner + "</td></tr></table>"; }

// =============================================================================== LEARN
class LearnTab : public QWidget {
  public:
	Services sv;
	explicit LearnTab(Services s) : sv(s) {
		auto *root = new QHBoxLayout(this);
		list = new QListWidget;
		list->setMaximumWidth(260);
		list->setWordWrap(true);
		root->addWidget(list);
		auto *mid = new QVBoxLayout;
		board = new BoardWidget;
		board->canMoveColor = [](int) { return true; };
		board->onMove = [this](Move m) { cur = cur.after(m); board->setPosition(cur); board->last = m; demoLabel->setText("Free exploration: you played " + Q(m.uci())); board->update(); };
		mid->addWidget(board, 1);
		demoLabel = new QLabel;
		demoLabel->setWordWrap(true);
		mid->addWidget(demoLabel);
		root->addLayout(mid, 3);
		auto *right = new QVBoxLayout;
		text = new QTextBrowser;
		text->setOpenLinks(false);
		connect(text, &QTextBrowser::anchorClicked, this, [this](const QUrl &u) { QString l = u.toString(); if (l.startsWith("start:")) startAction(); });
		right->addWidget(text, 1);
		auto *nav = new QHBoxLayout;
		prev = new QPushButton("\u25C0 Back");
		next = new QPushButton("Next \u25B6");
		play = new QPushButton("\u25B6 Play the idea");
		reset = new QPushButton("Reset board");
		action = new QPushButton;
		for (auto *b : {prev, next, play, reset, action}) { b->setFocusPolicy(Qt::NoFocus); nav->addWidget(b); }
		right->addLayout(nav);
		pageLabel = new QLabel;
		right->addWidget(pageLabel);
		root->addLayout(right, 3);
		connect(list, &QListWidget::currentRowChanged, this, [this](int r) { if (r >= 0 && !building) openLesson(idOfRow(r)); });
		connect(prev, &QPushButton::clicked, this, [this] { if (page > 0) { page--; showPage(); } });
		connect(next, &QPushButton::clicked, this, [this] { nextPage(); });
		connect(play, &QPushButton::clicked, this, [this] { playIdea(); });
		connect(reset, &QPushButton::clicked, this, [this] { resetBoard(); });
		connect(action, &QPushButton::clicked, this, [this] { startAction(); });
		rebuildList();
		openLesson(sv.progress && sv.progress->level == 0 ? "b1-board" : (sv.progress && sv.progress->level == 1 ? "i1-tactics2" : "a1-initiative"));
	}
	void openLesson(const std::string &id) {
		const Lesson *l = findLesson(id);
		if (!l) return;
		lesson = l;
		page = 0;
		building = true;
		for (int r = 0; r < list->count(); r++) if (idOfRow(r) == id) list->setCurrentRow(r);
		building = false;
		showPage();
	}
	void rebuildList() {
		building = true;
		list->clear();
		rows.clear();
		const char *names[] = {"BEGINNER", "INTERMEDIATE", "ADVANCED"};
		for (int lv = 0; lv < 3; lv++) {
			auto *h = new QListWidgetItem(names[lv]);
			h->setFlags(Qt::NoItemFlags);
			QFont f = h->font();
			f.setBold(true);
			h->setFont(f);
			h->setForeground(QColor("#8aa"));
			list->addItem(h);
			rows.push_back("");
			for (auto &l : allLessons()) {
				if (l.level != lv) continue;
				bool done = sv.progress && sv.progress->lessonsDone.count(l.id);
				list->addItem(QString(done ? "\u2713 " : "   ") + Q(l.title));
				rows.push_back(l.id);
			}
		}
		building = false;
	}

  private:
	QListWidget *list;
	BoardWidget *board;
	QTextBrowser *text;
	QLabel *demoLabel, *pageLabel;
	QPushButton *prev, *next, *play, *reset, *action;
	const Lesson *lesson = nullptr;
	int page = 0;
	size_t demoIdx = 0;
	bool building = false;
	Position cur;
	std::vector<std::string> rows;

	std::string idOfRow(int r) const { return r >= 0 && r < (int)rows.size() ? rows[r] : ""; }
	const LPage &pg() const { return lesson->pages[page]; }
	void resetBoard() {
		demoIdx = 0;
		std::string fen = pg().fen.empty() ? "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1" : pg().fen;
		cur.setFen(fen);
		board->setPosition(cur);
		board->last = Move{};
		board->arrows.clear();
		board->marks.clear();
		for (auto &a : pg().arrows) board->arrows.push_back({sqFromName(a.substr(0, 2)), sqFromName(a.substr(2, 2)), QColor("#2f9e44")});
		for (auto &m : pg().marks) board->marks.push_back(sqFromName(m));
		demoLabel->setText(pg().demo.empty() ? "Click a piece to see where it can move." : "Press 'Play the idea' to step through the demonstration.");
		board->update();
	}
	void showPage() {
		if (!lesson) return;
		const LPage &p = pg();
		QString h = "<h2>" + Q(lesson->title).toHtmlEscaped() + "</h2><h3>" + Q(p.title).toHtmlEscaped() + "</h3>" + Q(p.body);
		if (p.kind == LPage::Practice) h += cssBox("#2f3d2a", "<b>Practice:</b> " + QString::number(p.count) + " puzzle(s) on <b>" + Q(puzzleThemeLabel(p.theme)) + "</b>. <a href='start:' style='color:#8cc152'>Start practice \u25B6</a>");
		if (p.kind == LPage::Quiz) h += cssBox("#2a3544", "<a href='start:' style='color:#4aa3ff'>Start the quiz \u25B6</a>");
		if (p.kind == LPage::Text && sv.level) {
			// nothing extra: the explanation is already level-neutral
		}
		text->setHtml(html(h));
		pageLabel->setText(QString("Page %1 of %2").arg(page + 1).arg(lesson->pages.size()));
		prev->setEnabled(page > 0);
		bool last = page + 1 == (int)lesson->pages.size();
		next->setText(last ? "Finish lesson \u2713" : "Next \u25B6");
		play->setVisible(p.kind == LPage::Text && !p.demo.empty());
		action->setVisible(p.kind != LPage::Text);
		action->setText(p.kind == LPage::Practice ? "Start practice" : "Start quiz");
		resetBoard();
	}
	void nextPage() {
		if (!lesson) return;
		if (page + 1 < (int)lesson->pages.size()) { page++; showPage(); return; }
		if (sv.progress) { sv.progress->recordLesson(lesson->id); if (sv.save) sv.save(); }
		rebuildList();
		// move on to the next lesson in order
		const auto &all = allLessons();
		for (size_t i = 0; i < all.size(); i++)
			if (all[i].id == lesson->id && i + 1 < all.size()) { openLesson(all[i + 1].id); return; }
		text->setHtml(html("<h2>Curriculum complete!</h2><p>You have finished every lesson. Keep training with puzzles and review your games.</p>"));
	}
	void playIdea() {
		const auto &d = pg().demo;
		if (demoIdx >= d.size()) { resetBoard(); return; }
		Move m;
		if (!findLegal(cur, d[demoIdx], m)) return;
		std::string san = cur.san(m);
		cur = cur.after(m);
		board->setPosition(cur);
		board->last = m;
		board->arrows.clear();
		demoIdx++;
		QString num = QString::number(demoIdx);
		demoLabel->setText("Move " + num + " of " + QString::number(d.size()) + ": <b>" + Q(san) + "</b>" + (demoIdx >= d.size() ? (cur.legal().empty() && cur.inCheck() ? "  \u2014 checkmate!" : "  \u2014 end of the demonstration (press again to restart)") : ""));
		demoLabel->setTextFormat(Qt::RichText);
		board->update();
	}
	void startAction() {
		const LPage &p = pg();
		if (p.kind == LPage::Practice) { if (startPuzzles) startPuzzles(p.theme, p.count); }
		else if (p.kind == LPage::Quiz) { if (startQuiz) startQuiz(p.theme, p.count); }
	}

  public:
	std::function<void(const std::string &, int)> startPuzzles, startQuiz;
};

// =============================================================================== TRAIN
class TrainTab : public QWidget {
  public:
	Services sv;
	explicit TrainTab(Services s) : sv(s), rng(std::random_device{}()) {
		auto *root = new QHBoxLayout(this);
		board = new BoardWidget;
		root->addWidget(board, 3);
		board->canMoveColor = [this](int c) { return active && !pending && !sess.solved && c == sess.userColor(); };
		board->onMove = [this](Move m) { onUserMove(m); };
		auto *right = new QVBoxLayout;
		auto *top = new QHBoxLayout;
		themeBox = new QComboBox;
		themeBox->addItem("Any theme", "any");
		for (auto &t : puzzleThemesAvailable()) themeBox->addItem(Q(puzzleThemeLabel(t)), Q(t));
		top->addWidget(new QLabel("Theme:"));
		top->addWidget(themeBox);
		ratingLabel = new QLabel;
		top->addStretch(1);
		top->addWidget(ratingLabel);
		right->addLayout(top);
		text = new QTextBrowser;
		right->addWidget(text, 1);
		auto *btns = new QHBoxLayout;
		hintBtn = new QPushButton("\U0001F4A1 Hint");
		solBtn = new QPushButton("Show solution");
		nextBtn = new QPushButton("Next puzzle \u25B6");
		mistakeBtn = new QPushButton("My mistakes");
		mistakeBtn->setToolTip("Retry positions from your own reviewed games where you went wrong");
		for (auto *b : {hintBtn, solBtn, nextBtn, mistakeBtn}) { b->setFocusPolicy(Qt::NoFocus); btns->addWidget(b); }
		right->addLayout(btns);
		root->addLayout(right, 2);
		connect(hintBtn, &QPushButton::clicked, this, [this] { giveHint(); });
		connect(solBtn, &QPushButton::clicked, this, [this] { showSolution(); });
		connect(nextBtn, &QPushButton::clicked, this, [this] { nextPuzzle(); });
		connect(mistakeBtn, &QPushButton::clicked, this, [this] { startMistakes(); });
		connect(themeBox, &QComboBox::activated, this, [this](int) { target = 0; nextPuzzle(); });
		updateRating();
		text->setHtml(html("<h2>Puzzle trainer</h2><p>Solve tactical puzzles chosen for your rating. Choose a theme above, or press <b>Next puzzle</b>.</p>" +
		                   cssBox("#2f3d2a", "<b>Before you move:</b> what is the opponent threatening? What are all my checks, captures and threats?") + "<p>Stuck? Use <b>Hint</b> (three levels). After each puzzle the coach explains the idea.</p>"));
		setBtns(false);
	}
	void startTheme(const std::string &theme, int count) {
		int idx = themeBox->findData(Q(theme));
		themeBox->setCurrentIndex(idx >= 0 ? idx : 0);
		target = count;
		done = 0;
		queue.clear();
		nextPuzzle();
	}
	void startMistakes() {
		queue = sv.mistakePuzzles ? sv.mistakePuzzles() : std::vector<Puzzle>{};
		qi = 0;
		if (queue.empty()) {
			text->setHtml(html("<h2>My mistakes</h2><p>No mistakes to retry yet. Review a game first (Play &amp; Review tab, <b>Review game</b>), and the coach will turn your mistakes into puzzles.</p>"));
			return;
		}
		target = (int)queue.size();
		done = 0;
		begin(queue[qi++]);
	}

	// test hooks: drive the same handler a mouse move would
	void selfTestWrong() { for (auto &m : sess.pos.legal()) if (m.uci() != sess.p.sol[sess.step]) { onUserMove(m); return; } }
	void selfTestSolve() { Move m; if (findLegal(sess.pos, sess.p.sol[sess.step], m)) onUserMove(m); }
	bool selfTestSolved() const { return sess.solved; }

  private:
	BoardWidget *board;
	QTextBrowser *text;
	QComboBox *themeBox;
	QLabel *ratingLabel;
	QPushButton *hintBtn, *solBtn, *nextBtn, *mistakeBtn;
	PuzzleSession sess;
	std::mt19937 rng;
	std::vector<Puzzle> queue;
	size_t qi = 0;
	bool active = false, pending = false, recorded = false;
	int target = 0, done = 0, gen = 0;
	QString feedback, hintText;

	void setBtns(bool a) { hintBtn->setEnabled(a); solBtn->setEnabled(a); }
	void updateRating() {
		auto *p = sv.progress;
		if (p) ratingLabel->setText(QString("Rating <b>%1</b> &nbsp; Streak <b>%2</b> (best %3)").arg(p->puzzleRating).arg(p->streak).arg(p->bestStreak));
	}
	void nextPuzzle() {
		if (!queue.empty() && qi < queue.size()) { begin(queue[qi++]); return; }
		queue.clear();
		std::set<std::string> solved;
		std::map<std::string, int> fails;
		if (sv.progress) for (auto &kv : sv.progress->puzzles) { if (kv.second.solved) solved.insert(kv.first); fails[kv.first] = kv.second.fails; }
		std::string theme = S(themeBox->currentData().toString());
		const Puzzle *p = pickPuzzle(theme, sv.progress ? sv.progress->puzzleRating : 1000, solved, fails, rng);
		if (!p) { text->setHtml(html("<p>No puzzles for that theme.</p>")); return; }
		begin(*p);
	}
	void begin(const Puzzle &p) {
		sess.begin(p);
		gen++;
		active = true;
		pending = false;
		recorded = false;
		feedback.clear();
		hintText.clear();
		board->flipped = sess.userColor() == BLACK;
		board->setPosition(sess.pos);
		board->last = Move{};
		board->arrows.clear();
		board->marks.clear();
		board->badgeSq = -1;
		setBtns(true);
		render();
	}
	void render() {
		const Puzzle &p = sess.p;
		QString tags;
		for (auto &t : p.themes) if (t != "mistake" || p.fromGame) tags += "<span style='color:#8aa'>[" + Q(puzzleThemeLabel(t)) + "]</span> ";
		QString h = "<h2>" + Q(p.fromGame ? p.title : std::string(sess.userColor() == WHITE ? "White" : "Black") + " to move").toHtmlEscaped() + "</h2>";
		if (!p.fromGame) h += "<p>" + (sess.solved ? tags : QString("<span style='color:#8aa'>Theme hidden until solved</span>")) + " &nbsp; difficulty " + QString::number(p.rating) + "</p>";
		else h += "<p>" + Q(p.note).toHtmlEscaped() + "</p>";
		if (target > 0) h += "<p style='color:#8aa'>Puzzle " + QString::number(std::min(done + (sess.solved ? 0 : 1), target)) + " of " + QString::number(target) + "</p>";
		if (!sess.solved) {
			h += "<p>Find the best move";
			if (sess.userMovesTotal() > 1) h += " (the solution has " + QString::number(sess.userMovesTotal()) + " moves for you; you have made " + QString::number(sess.userMovesDone()) + ")";
			h += ".</p>";
		}
		if (!feedback.isEmpty()) h += feedback;
		if (!hintText.isEmpty()) h += cssBox("#2a3544", "\U0001F4A1 " + hintText);
		if (sess.solved) {
			h += cssBox("#2f3d2a", sess.revealed ? "<b>Solution</b>" : (sess.wrongs ? "<b>Solved</b> (with some wrong tries)" : "<b>\u2714 Solved!</b>"));
			if (sess.p.fromGame) {
				h += "<p>The key idea: ask what the opponent threatens and look for forcing moves first.</p>";
				if (!sess.p.themes.empty() && sess.p.themes[0] != "mistake") { auto t = themeInfo(sess.p.themes[0]); if (t) h += "<p><b>Lesson:</b> " + Q(t->lessonText).toHtmlEscaped() + "</p>"; }
			}
			h += "<ul>";
			for (auto &l : explainSolution(sess.p)) h += "<li>" + Q(l).toHtmlEscaped() + "</li>";
			h += "</ul>";
			for (auto &t : sess.p.themes) if (t != "mistake" && t != "tactic" && t != "mate" && t != "endgame") { h += "<p><b>" + Q(puzzleThemeLabel(t)) + ":</b> " + Q(puzzleThemeHint(t)).toHtmlEscaped() + "</p>"; break; }
		}
		text->setHtml(html(h));
		updateRating();
	}
	void finish(bool clean) {
		if (recorded) return;
		recorded = true;
		active = false;
		setBtns(false);
		if (sv.progress) {
			sv.progress->recordPuzzle(sess.p.id, sess.p.themes, clean, sess.p.rating, sess.hints);
			if (sv.save) sv.save();
		}
		done++;
		if (target > 0 && done >= target) feedback += "<p><b>Practice set complete (" + QString::number(target) + ").</b></p>";
	}
	void onUserMove(Move m) {
		if (!active || pending) return;
		Position before = sess.pos;
		auto r = sess.submit(m);
		board->marks.clear();
		if (r == PuzzleSession::Wrong) {
			feedback = "<p style='color:#e0443a'><b>\u2718 Not that one.</b> " + Q(before.san(m)).toHtmlEscaped() + " is not the winning idea. Think about checks, captures and threats - or press Hint.</p>";
			board->setPosition(before);
			render();
		} else if (r == PuzzleSession::NeedCheck) {
			if (!sv.analyse || !sv.engineOk || !sv.engineOk()) {
				sess.wrongs++;
				feedback = "<p style='color:#e0443a'><b>\u2718 Not the expected move.</b> Try again.</p>";
				board->setPosition(before);
				render();
				return;
			}
			pending = true;
			feedback = "<p><i>Checking your move with the engine\u2026</i></p>";
			board->setPosition(before.after(m));
			board->last = m;
			render();
			int g = gen;
			sv.analyse(before, 1, [this, g, before, m](Analysis b) {
				if (g != gen) return;
				sv.analyse(before.after(m), 1, [this, g, before, m, b](Analysis a) {
					if (g != gen) return;
					pending = false;
					double wb = b.lines.empty() ? 50 : winPct(b.lines[0].score);
					double wp = a.lines.empty() ? 50 : winPct(a.lines[0].score.neg());
					if (before.after(m).legal().empty()) wp = before.after(m).inCheck() ? 100 : 50;
					if (wb - wp <= 4) {
						sess.accept(m);
						feedback = "<p style='color:#6cbf3c'><b>\u2714 Good move!</b> The engine agrees (" + Q(before.san(m)).toHtmlEscaped() + " keeps your advantage).</p>";
						if (sess.p.fromGame) feedback += "<p>The engine's own choice was <b>" + Q(before.san(findM(before, sess.p.sol[0]))).toHtmlEscaped() + "</b>.</p>";
						after(before, m);
					} else {
						sess.wrongs++;
						feedback = "<p style='color:#e0443a'><b>\u2718 " + Q(before.san(m)).toHtmlEscaped() + " is not enough</b> - it drops your winning chances from " + QString::number((int)wb) + "% to " + QString::number((int)wp) + "%. Try again.</p>";
						board->setPosition(before);
						render();
					}
				});
			});
		} else {
			feedback = "<p style='color:#6cbf3c'><b>\u2714 Correct!</b></p>";
			after(before, m);
		}
	}
	static Move findM(const Position &p, const std::string &u) { Move m; findLegal(p, u, m); return m; }
	void after(const Position &before, Move m) {
		// show the user's move, then the opponent's reply a moment later
		board->setPosition(before.after(m));
		board->last = m;
		int g = gen;
		bool reply = sess.hasReply;
		Move rm = sess.lastReply;
		Position finalPos = sess.pos;
		if (sess.solved) finish(sess.wrongs == 0 && !sess.revealed);
		render();
		if (reply) QTimer::singleShot(450, this, [this, g, finalPos, rm] { if (g != gen) return; board->setPosition(finalPos); board->last = rm; });
		else board->setPosition(sess.pos);
	}
	void giveHint() {
		if (!active) return;
		hintText = Q(sess.hint()).toHtmlEscaped();
		board->marks.clear();
		board->arrows.clear();
		if (sess.hints == 2) { auto s = sess.hintSquare(); if (!s.empty()) board->marks.push_back(sqFromName(s)); }
		if (sess.hints >= 3 && sess.step < sess.p.sol.size()) {
			Move m;
			if (findLegal(sess.pos, sess.p.sol[sess.step], m)) board->arrows.push_back({m.from, m.to, QColor("#2f9e44")});
		}
		board->update();
		render();
	}
	void showSolution() {
		if (!active) return;
		sess.revealed = true;
		Position p = sess.pos;
		for (size_t i = sess.step; i < sess.p.sol.size(); i++) { Move m; if (!findLegal(p, sess.p.sol[i], m)) break; p = p.after(m); }
		board->arrows.clear();
		Move m;
		if (sess.step < sess.p.sol.size() && findLegal(sess.pos, sess.p.sol[sess.step], m)) board->arrows.push_back({m.from, m.to, QColor("#2f9e44")});
		sess.solved = true;
		finish(false);
		feedback.clear();
		render();
		board->update();
	}
};

// =============================================================================== QUIZ
class QuizTab : public QWidget {
  public:
	Services sv;
	explicit QuizTab(Services s) : sv(s), rng(std::random_device{}()) {
		auto *root = new QHBoxLayout(this);
		board = new BoardWidget;
		board->canMoveColor = [](int) { return false; };
		root->addWidget(board, 3);
		auto *right = new QVBoxLayout;
		auto *top = new QHBoxLayout;
		kind = new QComboBox;
		kind->addItem("Mixed", "mixed");
		kind->addItem("Chess concepts", "concepts");
		kind->addItem("Positions & tactics", "tactics");
		start = new QPushButton("Start a 10-question quiz");
		top->addWidget(new QLabel("Quiz:"));
		top->addWidget(kind);
		top->addWidget(start);
		top->addStretch(1);
		right->addLayout(top);
		text = new QTextBrowser;
		right->addWidget(text, 1);
		optBox = new QVBoxLayout;
		for (int i = 0; i < 4; i++) {
			auto *b = new QPushButton;
			b->setFocusPolicy(Qt::NoFocus);
			b->setMinimumHeight(34);
			b->setStyleSheet("text-align:left; padding:6px;");
			opts.push_back(b);
			optBox->addWidget(b);
			connect(b, &QPushButton::clicked, this, [this, i] { answer(i); });
		}
		right->addLayout(optBox);
		nextBtn = new QPushButton("Next question \u25B6");
		nextBtn->setFocusPolicy(Qt::NoFocus);
		right->addWidget(nextBtn);
		root->addLayout(right, 2);
		connect(start, &QPushButton::clicked, this, [this] { begin(S(kind->currentData().toString()), 10); });
		connect(nextBtn, &QPushButton::clicked, this, [this] { advance(); });
		idle();
	}
	void begin(const std::string &k, int count) {
		int lvl = sv.progress ? sv.progress->level : 0;
		int idx = kind->findData(Q(k == "positions" ? "tactics" : k));
		if (idx >= 0) kind->setCurrentIndex(idx);
		qs = makeQuiz(k == "positions" ? "tactics" : k, count, lvl, rng);
		i = 0;
		score = 0;
		kindName = k;
		if (qs.empty()) { idle(); return; }
		show();
	}

  private:
	BoardWidget *board;
	QTextBrowser *text;
	QComboBox *kind;
	QPushButton *start, *nextBtn;
	QVBoxLayout *optBox;
	std::vector<QPushButton *> opts;
	std::vector<QuizQ> qs;
	size_t i = 0;
	int score = 0;
	bool answered = false;
	std::string kindName;
	std::mt19937 rng;

	void idle() {
		for (auto *b : opts) b->setVisible(false);
		nextBtn->setVisible(false);
		Position p;
		board->setPosition(p);
		text->setHtml(html("<h2>Quiz</h2><p>Test what you know. Questions mix chess concepts with positions generated from verified tactics (best move, which tactic, free pieces, material count). Each answer comes with an explanation.</p>" + cssBox("#2a3544", "Pick a quiz type and press <b>Start</b>.")));
	}
	void show() {
		const QuizQ &q = qs[i];
		answered = false;
		Position p;
		if (!q.fen.empty()) p.setFen(q.fen);
		board->flipped = !q.fen.empty() && p.stm == BLACK;
		board->setPosition(p);
		board->arrows.clear();
		board->last = Move{};
		QString h = "<h3>Question " + QString::number(i + 1) + " of " + QString::number(qs.size()) + " &nbsp; <span style='color:#8aa'>" + Q(q.topic) + "</span></h3><p style='font-size:16px'><b>" + Q(q.prompt).toHtmlEscaped() + "</b></p>";
		text->setHtml(html(h));
		for (size_t k = 0; k < opts.size(); k++) {
			opts[k]->setVisible(k < q.options.size());
			if (k < q.options.size()) { opts[k]->setText(Q(q.options[k])); opts[k]->setEnabled(true); opts[k]->setStyleSheet("text-align:left; padding:6px;"); }
		}
		nextBtn->setVisible(false);
	}
	void answer(int k) {
		if (answered || i >= qs.size()) return;
		answered = true;
		const QuizQ &q = qs[i];
		bool ok = k == q.correct;
		if (ok) score++;
		for (size_t j = 0; j < opts.size() && j < q.options.size(); j++) {
			opts[j]->setEnabled(false);
			if ((int)j == q.correct) opts[j]->setStyleSheet("text-align:left; padding:6px; background:#2f6f3a; color:white;");
			else if ((int)j == k) opts[j]->setStyleSheet("text-align:left; padding:6px; background:#8a2f2f; color:white;");
		}
		QString h = text->toHtml();
		(void)h;
		QString body = "<h3>Question " + QString::number(i + 1) + " of " + QString::number(qs.size()) + "</h3><p style='font-size:16px'><b>" + Q(q.prompt).toHtmlEscaped() + "</b></p>" +
		               (ok ? "<p style='color:#6cbf3c'><b>\u2714 Correct!</b></p>" : "<p style='color:#e0443a'><b>\u2718 Not quite.</b> The answer is: <b>" + Q(q.options[q.correct]).toHtmlEscaped() + "</b></p>") +
		               "<p>" + Q(q.explain).toHtmlEscaped() + "</p>";
		if (!q.lesson.empty() && !ok) { auto *l = findLesson(q.lesson); if (l) body += "<p style='color:#8aa'>Review: lesson \"" + Q(l->title).toHtmlEscaped() + "\" in the Learn tab.</p>"; }
		text->setHtml(html(body));
		nextBtn->setText(i + 1 < qs.size() ? "Next question \u25B6" : "See result");
		nextBtn->setVisible(true);
	}
	void advance() {
		if (i + 1 < qs.size()) { i++; show(); return; }
		if (sv.progress) { sv.progress->recordQuiz(kindName, score, (int)qs.size()); if (sv.save) sv.save(); }
		for (auto *b : opts) b->setVisible(false);
		nextBtn->setVisible(false);
		int pct = (int)std::lround(100.0 * score / qs.size());
		QString msg = pct >= 80 ? "Excellent! You know this material." : pct >= 50 ? "Good effort. Review the explanations above and try again." : "Keep studying - open the Learn tab and try again afterwards.";
		text->setHtml(html("<h2>Quiz complete</h2><p style='font-size:18px'>Score: <b>" + QString::number(score) + " / " + QString::number(qs.size()) + "</b> (" + QString::number(pct) + "%)</p><p>" + msg + "</p>"));
		i = qs.size();
	}
};

// =============================================================================== ASK THE COACH
class AskTab : public QWidget {
  public:
	Services sv;
	std::function<void(const std::string &)> openLesson;
	std::function<void(const std::string &)> openPuzzles;
	explicit AskTab(Services s) : sv(s) {
		auto *root = new QVBoxLayout(this);
		log = new QTextBrowser;
		log->setOpenLinks(false);
		connect(log, &QTextBrowser::anchorClicked, this, [this](const QUrl &u) { link(u.toString()); });
		root->addWidget(log, 1);
		auto *quick = new QHBoxLayout;
		for (auto q : {"What should I play?", "What is my opponent threatening?", "Why was my last move bad?", "Who is better?", "What's the plan?", "Is anything hanging?", "What should I work on?"}) {
			auto *b = new QPushButton(q);
			b->setFocusPolicy(Qt::NoFocus);
			connect(b, &QPushButton::clicked, this, [this, q] { submit(q); });
			quick->addWidget(b);
		}
		root->addLayout(quick);
		auto *row = new QHBoxLayout;
		input = new QLineEdit;
		input->setPlaceholderText("Ask the coach anything about the position on the board, a move, or chess in general\u2026");
		auto *go = new QPushButton("Ask");
		row->addWidget(input, 1);
		row->addWidget(go);
		root->addLayout(row);
		connect(go, &QPushButton::clicked, this, [this] { submit(S(input->text())); });
		connect(input, &QLineEdit::returnPressed, this, [this] { submit(S(input->text())); });
		append("", Q(helpHtml()));
	}
	void ask(const std::string &q) { submit(q); }

  private:
	QTextBrowser *log;
	QLineEdit *input;
	QString transcript;
	void append(const QString &who, const QString &body) {
		if (!who.isEmpty()) transcript += "<table width='100%' cellspacing='0' cellpadding='6' bgcolor='#2a3544'><tr><td><b>You:</b> " + who.toHtmlEscaped() + "</td></tr></table>";
		else transcript += "";
		if (!body.isEmpty()) transcript += "<table width='100%' cellspacing='0' cellpadding='6' bgcolor='#33312e'><tr><td><b style='color:#8cc152'>Coach</b><br>" + body + "</td></tr></table><p></p>";
		log->setHtml(html(transcript));
		log->verticalScrollBar()->setValue(log->verticalScrollBar()->maximum());
	}
	void link(const QString &l) {
		if (l.startsWith("lesson:") && openLesson) openLesson(S(l.mid(7)));
		else if (l.startsWith("puzzles:") && openPuzzles) openPuzzles(S(l.mid(8)));
	}
	QString withAction(const AskAnswer &a) {
		QString h = Q(a.html);
		if (a.action == "lesson") h += "<p><a href='lesson:" + Q(a.arg) + "' style='color:#4aa3ff'>\u25B6 Open the lesson</a></p>";
		if (a.action == "puzzles") h += "<p><a href='puzzles:" + Q(a.arg) + "' style='color:#4aa3ff'>\u25B6 Start these puzzles</a></p>";
		return h;
	}
	void reply(const AskAnswer &a) {
		append("", withAction(a));
		if (sv.showArrows) sv.showArrows(a.arrows);
	}
	void submit(const std::string &text) {
		if (text.empty()) return;
		input->clear();
		append(Q(text), "");
		Position P = sv.currentPosition ? sv.currentPosition() : Position();
		Level lvl = sv.level ? sv.level() : Level::Intermediate;
		AskParse q = parseQuestion(text, P);
		AskCtx ctx;
		ctx.pos = P;
		ctx.lvl = lvl;
		ctx.progress = sv.progress;
		if (sv.progress) for (auto &g : sv.progress->games) if (!g.opening.empty()) ctx.lastOpening = g.opening;
		if (q.intent == Intent::Unknown) { AskAnswer a; a.html = unknownHtml(); reply(a); return; }
		if (!q.needsEngine()) { reply(answerStatic(q, ctx)); return; }
		if (!sv.engineOk || !sv.engineOk() || !sv.analyse) { AskAnswer a; a.html = "<p>The engine (Stockfish) is not running, so I can only answer questions that don't need analysis. Check <b>Engine \u2192 Settings</b>.</p>"; reply(a); return; }
		if (P.legal().empty()) { AskAnswer a; a.html = "<p>The game is over in this position - there are no moves to analyse. Ask me about the game or what to work on.</p>"; reply(a); return; }
		append("", "<i>Thinking\u2026</i>");
		auto done = [this](AskAnswer a) { // replace the "Thinking" bubble
			int k = transcript.lastIndexOf("<table width='100%' cellspacing='0' cellpadding='6' bgcolor='#33312e'>");
			if (k >= 0) transcript = transcript.left(k);
			reply(a);
		};
		switch (q.intent) {
		case Intent::BestMove: sv.analyse(P, 3, [=](Analysis a) { done(answerBest(P, a, lvl)); }); break;
		case Intent::Evaluate: sv.analyse(P, 3, [=](Analysis a) { done(answerEvaluate(P, a, lvl)); }); break;
		case Intent::Plan: sv.analyse(P, 3, [=](Analysis a) { done(answerPlan(P, a, lvl)); }); break;
		case Intent::Alternatives: {
			const Review *sr = sv.selectedReview ? sv.selectedReview() : nullptr;
			if (sr && !sr->alts.empty()) {
				AskAnswer a;
				a.html = "<b>Alternatives to " + moveLabel(*sr) + "</b><ul>";
				for (auto &al : sr->alts) a.html += "<li><b>" + al.san + "</b>" + (al.idea.empty() ? "" : " - " + al.idea) + " &nbsp;<span style='color:#888'>" + al.line + "</span></li>";
				a.html += "</ul>";
				if (!sr->best.null()) a.arrows.push_back(sr->best.uci());
				done(a);
			} else sv.analyse(P, 3, [=](Analysis an) {
				AskAnswer a;
				a.html = "<b>Candidate moves here</b><ul>";
				for (auto &l : an.lines) { Move m; if (!l.pv.empty() && findLegal(P, l.pv[0], m)) { auto d = firstN(describeMove(P, m), 2); a.html += "<li><b>" + P.san(m) + "</b> (" + fmtEval(whitePov(l.score, P.stm)) + ")" + (d.empty() ? "" : " - it " + joinAnd(d)) + " &nbsp;<span style='color:#888'>" + pvLine(P, l.pv, 6) + "</span></li>"; if (a.arrows.size() < 3) a.arrows.push_back(m.uci()); } }
				a.html += "</ul>";
				done(a);
			});
			break;
		}
		case Intent::Candidate: {
			Move m = q.move;
			sv.analyse(P, 3, [=](Analysis b) { sv.analyse(P.after(m), 3, [=](Analysis a) {
				Review r = reviewMove(P, m, b, a, Voice::youV(lvl));
				AskAnswer ans;
				ans.html = reviewHtml(r, lvl);
				if (!r.best.null() && !r.isBest) ans.arrows.push_back(r.best.uci());
				done(ans);
			}); });
			break;
		}
		case Intent::WhyMove: {
			const Review *sr = sv.selectedReview ? sv.selectedReview() : nullptr;
			if (q.hasMove) {
				Move m = q.move;
				sv.analyse(P, 3, [=](Analysis b) { sv.analyse(P.after(m), 3, [=](Analysis a) {
					Review r = reviewMove(P, m, b, a, Voice::youV(lvl));
					AskAnswer ans;
					ans.html = reviewHtml(r, lvl);
					if (!r.best.null() && !r.isBest) ans.arrows.push_back(r.best.uci());
					done(ans);
				}); });
			} else if (sr) {
				AskAnswer ans;
				ans.html = reviewHtml(*sr, lvl);
				if (!sr->best.null() && !sr->isBest) ans.arrows.push_back(sr->best.uci());
				done(ans);
			} else {
				AskAnswer ans;
				ans.html = "<p>Select a move in the game first (click it in the move list, or step through with the arrow keys), or name the move - for example <i>Why is Nf3 good?</i> - and I will explain it. Moves are explained from the current position.</p>";
				done(ans);
			}
			break;
		}
		default: { AskAnswer a; a.html = unknownHtml(); done(a); }
		}
	}
};

// =============================================================================== PROGRESS
class AccuracyChart : public QWidget {
  public:
	std::vector<double> v;
	AccuracyChart() { setMinimumHeight(130); setMaximumHeight(170); }
	void paintEvent(QPaintEvent *) override {
		QPainter p(this);
		p.setRenderHint(QPainter::Antialiasing);
		p.fillRect(rect(), QColor("#262421"));
		p.setPen(QColor("#555"));
		for (int g : {50, 75, 100}) { qreal y = height() - 18 - (height() - 30) * g / 100.0; p.drawLine(QPointF(30, y), QPointF(width() - 6, y)); p.setPen(QColor("#888")); p.drawText(QRectF(0, y - 8, 28, 16), Qt::AlignRight, QString::number(g)); p.setPen(QColor("#555")); }
		p.setPen(QColor("#888"));
		if (v.size() < 2) { p.drawText(rect(), Qt::AlignCenter, v.empty() ? "Accuracy per reviewed game appears here" : "Review one more game to see the trend"); return; }
		QPolygonF poly;
		for (size_t i = 0; i < v.size(); i++) poly << QPointF(36 + (width() - 50) * (double)i / (v.size() - 1), height() - 18 - (height() - 30) * v[i] / 100.0);
		p.setPen(QPen(QColor("#4aa3ff"), 2));
		p.drawPolyline(poly);
		p.setBrush(QColor("#4aa3ff"));
		for (auto &pt : poly) p.drawEllipse(pt, 3, 3);
	}
};

class ProgressTab : public QWidget {
  public:
	Services sv;
	std::function<void(const std::string &)> openLesson, openPuzzles;
	explicit ProgressTab(Services s) : sv(s) {
		auto *root = new QVBoxLayout(this);
		chart = new AccuracyChart;
		root->addWidget(chart);
		text = new QTextBrowser;
		text->setOpenLinks(false);
		connect(text, &QTextBrowser::anchorClicked, this, [this](const QUrl &u) {
			QString l = u.toString();
			if (l.startsWith("lesson:") && openLesson) openLesson(S(l.mid(7)));
			else if (l.startsWith("puzzles:") && openPuzzles) openPuzzles(S(l.mid(8)));
		});
		root->addWidget(text, 1);
		refresh();
	}
	void refresh() {
		auto *p = sv.progress;
		if (!p) return;
		chart->v.clear();
		for (auto &g : p->games) if (g.accuracy > 0 && g.userColor >= 0) chart->v.push_back(g.accuracy);
		if (chart->v.size() > 30) chart->v.erase(chart->v.begin(), chart->v.end() - 30);
		chart->update();
		QString h = "<h2>Your progress</h2>";
		int solved = 0, attempts = 0;
		for (auto &kv : p->puzzles) { solved += kv.second.solved > 0; attempts += kv.second.attempts; }
		int qs = 0, qt = 0;
		for (auto &q : p->quizzes) { qs += q.score; qt += q.total; }
		double a5 = p->avgAccuracy(5), a0 = p->avgAccuracy(5, 5);
		h += "<table cellpadding='6' cellspacing='0' bgcolor='#33312e' width='100%'><tr>";
		auto card = [&](const QString &t, const QString &v) { h += "<td align='center'><span style='color:#8aa'>" + t + "</span><br><b style='font-size:20px'>" + v + "</b></td>"; };
		card("Games reviewed", QString::number(p->games.size()));
		card("Accuracy (last 5)", a5 >= 0 ? QString::number(a5, 'f', 0) + "%" : "-");
		card("Puzzle rating", QString::number(p->puzzleRating));
		card("Puzzles solved", QString::number(solved));
		card("Lessons", QString::number(p->lessonsDone.size()) + "/" + QString::number(allLessons().size()));
		card("Quiz average", qt ? QString::number(100 * qs / qt) + "%" : "-");
		h += "</tr></table>";
		if (a5 >= 0 && a0 >= 0) h += QString("<p>Trend: last 5 games %1%, the 5 before %2% - %3.</p>").arg((int)a5).arg((int)a0).arg(a5 > a0 + 1 ? "<span style='color:#6cbf3c'>improving</span>" : a5 < a0 - 1 ? "<span style='color:#e6b800'>slipping a little</span>" : "steady");
		int sug = p->suggestedLevel();
		if (p->games.size() >= 3 && sug != p->level) h += QString("<p>Your recent accuracy suggests the <b>%1</b> level for explanations (change it in the toolbar).</p>").arg(levelName((Level)sug));
		auto ws = p->weaknesses();
		h += "<h3>Recurring weaknesses</h3>";
		if (ws.empty()) h += "<p>No recurring patterns yet. Review a few games and they will show up here.</p>";
		else {
			double mx = ws[0].weight;
			h += "<table width='100%' cellpadding='3'>";
			for (size_t i = 0; i < ws.size() && i < 6; i++) {
				auto *ti = themeInfo(ws[i].theme);
				int n = std::max(1, (int)std::lround(30 * ws[i].weight / mx));
				h += "<tr><td width='30%'>" + Q(ti ? ti->title : ws[i].theme) + "</td><td><span style='color:#c0603a'>" + QString(n, QChar(0x2588)) + "</span></td><td width='40' align='right'>" + QString::number(ws[i].count) + "\u00D7</td></tr>";
			}
			h += "</table>";
		}
		h += "<h3>Recommended training</h3><ul>";
		for (auto &r : p->recommendations()) {
			QString link;
			if (r.action == "lesson") link = " <a href='lesson:" + Q(r.arg) + "' style='color:#4aa3ff'>Open lesson \u25B6</a>";
			if (r.action == "puzzles") link = " <a href='puzzles:" + Q(r.arg) + "' style='color:#4aa3ff'>Start puzzles \u25B6</a>";
			h += "<li><b>" + Q(r.title).toHtmlEscaped() + "</b> - " + Q(r.detail).toHtmlEscaped() + link + "</li>";
		}
		h += "</ul>";
		if (!p->games.empty()) {
			h += "<h3>Recent games</h3><table width='100%' cellpadding='3'><tr style='color:#8aa'><td>Game</td><td>Opening</td><td>Accuracy</td><td>Mistakes</td><td>Blunders</td><td></td></tr>";
			size_t from = p->games.size() > 8 ? p->games.size() - 8 : 0;
			for (size_t i = p->games.size(); i > from; i--) {
				auto &g = p->games[i - 1];
				h += "<tr><td>" + Q(g.white + " - " + g.black).toHtmlEscaped() + "</td><td>" + Q(g.opening).toHtmlEscaped() + "</td><td>" + QString::number(g.accuracy, 'f', 0) + "%</td><td>" + QString::number(g.counts[7]) + "</td><td>" + QString::number(g.counts[8]) + "</td><td style='color:#888'>" + (g.userColor < 0 ? "analysed only" : "your game") + "</td></tr>";
			}
			h += "</table>";
		}
		text->setHtml(html(h));
	}

  private:
	AccuracyChart *chart;
	QTextBrowser *text;
};
