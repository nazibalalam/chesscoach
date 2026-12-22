// chesscoach-gui - Qt6 graphical chess coach powered by Stockfish.
// No Q_OBJECT anywhere on purpose: builds with plain g++ + pkg-config, no moc step.
#include <QtWidgets>
#include <atomic>
#include <functional>
#include <map>
#include <memory>
#include <optional>

#include "widgets.hpp"
#include "learn_tabs.hpp"

// ============================================================ engine worker
struct Worker : QObject {
	std::unique_ptr<Engine> eng;
	std::map<std::string, Analysis> cache;
};

static bool launchEngine(Engine &e, const QString &path, int threads, int hash, std::string &err) {
	std::vector<std::string> cand;
	if (!path.isEmpty()) cand.push_back(S(path));
	if (const char *s = getenv("STOCKFISH")) cand.push_back(s);
	cand.push_back("stockfish");
	cand.push_back("/usr/bin/stockfish");
	cand.push_back("/usr/games/stockfish");
	cand.push_back("./stockfish");
	if (const char *h = getenv("HOME")) {
		cand.push_back(std::string(h) + "/Stockfish/src/stockfish");
		cand.push_back(std::string(h) + "/stockfish/src/stockfish");
	}
	for (auto &c : cand) {
		std::string le;
		if (e.start(c, le)) {
			e.option("Threads", std::to_string(threads));
			e.option("Hash", std::to_string(hash));
			e.ready();
			return true;
		}
		err = le;
	}
	return false;
}

// ============================================================= main window
class MainWindow : public QMainWindow {
  public:
	enum Mode { Play, Free };

	explicit MainWindow(const QString &enginePathOverride) {
		QSettings st("chesscoach", "chesscoach");
		enginePath = enginePathOverride.isEmpty() ? st.value("engine").toString() : enginePathOverride;
		depth = st.value("depth", 15).toInt();
		threads = st.value("threads", 2).toInt();
		hashMb = st.value("hash", 128).toInt();
		oppMs = st.value("oppms", 500).toInt();
		prog.load(Progress::defaultPath());
		level = (Level)std::max(0, std::min(2, prog.level));
		buildUi();
		coachW = new Worker; oppW = new Worker;
		coachW->moveToThread(&coachT);
		oppW->moveToThread(&oppT);
		coachT.start();
		oppT.start();
		startEngines();
		resize(1240, 800);
		newGame(Free, WHITE);
		showWelcome();
	}
	~MainWindow() override {
		genA = -1;
		coachT.quit(); oppT.quit();
		coachT.wait(); oppT.wait();
		delete coachW; delete oppW;
	}

	// ---- scripted entry points (used by --selftest and --pgn)
	void loadPgnText(const QString &text, int asSide = -1) {
		Game g;
		std::string err;
		if (!parsePgn(S(text), g, err)) { QMessageBox::warning(this, "PGN", "Could not read the PGN: " + Q(err)); return; }
		if (g.moves.empty()) { QMessageBox::warning(this, "PGN", "No moves found."); return; }
		resetState(Free, WHITE, g.start);
		analyseAs = asSide;
		tags = g.tags;
		result = g.result;
		for (auto &m : g.moves) pushMove(m);
		cursor = 0;
		refresh();
		runFullReview();
	}
	bool engineReady() const { return coachOk && oppOk; }
	bool busy() const { return reviewing || engineThinking; }
	void selfPlay(const std::string &san) { Move m; if (pos.back().parseSan(san, m)) applyMove(m, true); }
	size_t moveCount() const { return moves.size(); }
	bool hasReviewAt(size_t i) const { return i < has.size() && has[i]; }
	void gotoPly(int c) { goTo(c); }
	int firstBadMove() const {
		for (size_t i = 0; i < reviews.size(); i++) if (has[i] && reviews[i].drop >= 10) return (int)i + 1;
		return (int)moves.size();
	}
	void forceNewGame(int humanColor) { newGame(Play, humanColor); }
	void doAnalyzePosition() { analyzePosition(); }
	// test hooks for the headless tour (--selftest tabs)
	QTabWidget *tabWidget() { return tabs; }
	LearnTab *learn() { return learnT; }
	TrainTab *train() { return trainT; }
	QuizTab *quiz() { return quizT; }
	AskTab *askTab() { return askT; }
	ProgressTab *progressTab() { return progT; }
	void setLevelForTest(int l) { setLevel((Level)l); }

  protected:
	void closeEvent(QCloseEvent *e) override { genA = -1; prog.save(); QMainWindow::closeEvent(e); }
	void keyPressEvent(QKeyEvent *e) override {
		if (e->key() == Qt::Key_Left) stepBack();
		else if (e->key() == Qt::Key_Right) stepFwd();
		else if (e->key() == Qt::Key_Home) goTo(0);
		else if (e->key() == Qt::Key_End) goTo((int)moves.size());
		else if (e->key() == Qt::Key_F) { flipBoard(); }
		else QMainWindow::keyPressEvent(e);
	}

  private:
	// ------------------------------------------------------------- settings
	QString enginePath;
	int depth = 15, threads = 2, hashMb = 128, oppMs = 500;
	Level level = Level::Beginner;
	int analyseAs = -1; // which side the player played in a loaded game (-1: neither)
	Progress prog;
	Services sv;
	QTabWidget *tabs = nullptr;
	QComboBox *levelBox = nullptr;
	LearnTab *learnT = nullptr;
	TrainTab *trainT = nullptr;
	QuizTab *quizT = nullptr;
	AskTab *askT = nullptr;
	ProgressTab *progT = nullptr;

	// ------------------------------------------------------------- game state
	Position start;
	std::vector<Move> moves;
	std::vector<Position> pos;
	std::vector<Review> reviews;
	std::vector<char> has;
	std::vector<std::optional<Score>> evalW; // white point of view, size = moves+1
	std::map<std::string, std::string> tags;
	std::string result = "*";
	int cursor = 0;
	Mode mode = Free;
	int human = WHITE;
	int gen = 0;
	std::atomic<int> genA{0};
	bool gameOver = false, engineThinking = false, reviewing = false, coachOk = false, oppOk = false;
	int hintLevel = 0;
	QString transient;
	std::vector<Arrow> extraArrows;
	int hintSqv = -1;
	bool showBest = true;

	// preview of an engine line
	bool previewing = false;
	std::vector<Position> prevPos;
	std::vector<Move> prevMv;
	std::vector<std::string> prevSan;
	int prevIdx = 0;

	// ------------------------------------------------------------- widgets
	BoardWidget *board;
	EvalBar *bar;
	GraphWidget *graph;
	QTextBrowser *panel;
	QTableWidget *table;
	QLabel *status;
	QProgressBar *progress;
	QWidget *previewBar;
	QLabel *previewLabel;
	QSpinBox *eloSpin;
	QCheckBox *coachCheck, *arrowCheck, *termsCheck;
	QThread coachT, oppT;
	Worker *coachW = nullptr, *oppW = nullptr;

	QString tr_(const char *s) { return QString::fromUtf8(s); }

	// ------------------------------------------------------------- UI build
	void buildUi() {
		auto *playPage = new QWidget;
		tabs = new QTabWidget;
		tabs->setDocumentMode(true);
		setCentralWidget(tabs);
		tabs->addTab(playPage, "Play && Review");
		auto *root = new QHBoxLayout(playPage);

		// left: eval bar + board + status
		auto *left = new QVBoxLayout;
		auto *bb = new QHBoxLayout;
		bar = new EvalBar;
		board = new BoardWidget;
		bb->addWidget(bar);
		bb->addWidget(board, 1);
		left->addLayout(bb, 1);
		status = new QLabel;
		status->setStyleSheet("font-size:14px; padding:4px;");
		left->addWidget(status);
		progress = new QProgressBar;
		progress->setVisible(false);
		left->addWidget(progress);
		root->addLayout(left, 3);

		board->canMoveColor = [this](int color) { return userMayMove(color); };
		board->onMove = [this](Move m) { applyMove(m, true); };

		// right: toolbar, panel, preview bar, move list, graph
		auto *right = new QVBoxLayout;
		auto *tb1 = new QHBoxLayout, *tb2 = new QHBoxLayout;

		auto *newBtn = new QToolButton;
		newBtn->setText("New game \u25BE");
		newBtn->setPopupMode(QToolButton::InstantPopup);
		auto *nm = new QMenu(newBtn);
		nm->addAction("Play as White vs Stockfish", [this] { newGame(Play, WHITE); });
		nm->addAction("Play as Black vs Stockfish", [this] { newGame(Play, BLACK); });
		nm->addAction("Analysis board (move both sides)", [this] { newGame(Free, WHITE); });
		newBtn->setMenu(nm);
		tb1->addWidget(newBtn);
		tb1->addWidget(new QLabel("Opponent Elo"));
		eloSpin = new QSpinBox;
		eloSpin->setRange(800, 3000);
		eloSpin->setSingleStep(100);
		eloSpin->setValue(QSettings("chesscoach", "chesscoach").value("elo", 1400).toInt());
		tb1->addWidget(eloSpin);
		tb1->addWidget(new QLabel("Coach level"));
		levelBox = new QComboBox;
		levelBox->addItems({"Beginner", "Intermediate", "Advanced"});
		levelBox->setCurrentIndex((int)level);
		levelBox->setToolTip("Adapts the explanations: plain words and definitions for beginners, concepts and numbers for intermediate, concise engine-style detail for advanced");
		tb1->addWidget(levelBox);
		connect(levelBox, &QComboBox::activated, this, [this](int i) { setLevel((Level)i); });
		coachCheck = new QCheckBox("Live coaching");
		coachCheck->setChecked(true);
		arrowCheck = new QCheckBox("Arrows");
		arrowCheck->setChecked(true);
		termsCheck = new QCheckBox("Explain terms");
		termsCheck->setChecked(true);
		termsCheck->setToolTip("Show short definitions of chess terms (fork, pin, hanging piece...) under each explanation");
		tb1->addWidget(coachCheck);
		tb1->addWidget(arrowCheck);
		tb1->addWidget(termsCheck);
		connect(termsCheck, &QCheckBox::toggled, this, [this](bool) { refresh(); });
		tb1->addStretch(1);
		connect(arrowCheck, &QCheckBox::toggled, this, [this](bool) { refresh(); });

		auto mkBtn = [&](const QString &t, std::function<void()> f, const QString &tip) {
			auto *b = new QPushButton(t);
			b->setToolTip(tip);
			b->setFocusPolicy(Qt::NoFocus);
			connect(b, &QPushButton::clicked, this, [f] { f(); });
			return b;
		};
		tb2->addWidget(mkBtn("\U0001F4A1 Hint", [this] { hint(); }, "Get a hint (click twice for the move and why)"));
		tb2->addWidget(mkBtn("Analyze position", [this] { analyzePosition(); }, "Top engine moves with explanations"));
		tb2->addWidget(mkBtn("Review game", [this] { runFullReview(); }, "Analyse every move of the game"));
		tb2->addWidget(mkBtn("Summary", [this] { transient = summaryHtml(); refresh(); }, "Accuracy, critical moments and what to study"));
		tb2->addWidget(mkBtn("\u26A0 Threats", [this] { showThreats(); }, "What is the opponent threatening here?"));
		tb2->addWidget(mkBtn("Retry mistakes", [this] { retryMistakes(); }, "Turn your mistakes in this game into puzzles"));
		tb2->addWidget(mkBtn("Undo", [this] { undo(); }, "Take back your last move"));
		tb2->addWidget(mkBtn("Flip", [this] { flipBoard(); }, "Flip board (F)"));
		right->addLayout(tb1);
		right->addLayout(tb2);

		panel = new QTextBrowser;
		panel->setOpenLinks(false);
		panel->setMinimumHeight(300);
		panel->setStyleSheet("QTextBrowser{font-size:14px;}");
		connect(panel, &QTextBrowser::anchorClicked, this, [this](const QUrl &u) { onLink(u.toString()); });
		right->addWidget(panel, 6);

		previewBar = new QWidget;
		auto *pl = new QHBoxLayout(previewBar);
		pl->setContentsMargins(0, 0, 0, 0);
		auto *pb = new QPushButton("\u25C0"), *nb = new QPushButton("\u25B6"), *xb = new QPushButton("Back to game");
		for (auto *b : {pb, nb, xb}) b->setFocusPolicy(Qt::NoFocus);
		previewLabel = new QLabel;
		previewLabel->setWordWrap(true);
		previewLabel->setTextFormat(Qt::RichText);
		pl->addWidget(pb);
		pl->addWidget(nb);
		pl->addWidget(previewLabel, 1);
		pl->addWidget(xb);
		previewBar->setVisible(false);
		connect(pb, &QPushButton::clicked, this, [this] { stepPreview(-1); });
		connect(nb, &QPushButton::clicked, this, [this] { stepPreview(+1); });
		connect(xb, &QPushButton::clicked, this, [this] { endPreview(); });
		right->addWidget(previewBar);

		auto *nav = new QHBoxLayout;
		for (auto [t, f] : std::vector<std::pair<QString, std::function<void()>>>{
		         {"\u23EE", [this] { goTo(0); }}, {"\u25C0", [this] { stepBack(); }}, {"\u25B6", [this] { stepFwd(); }}, {"\u23ED", [this] { goTo((int)moves.size()); }}})
			nav->addWidget(mkBtn(t, f, "Navigate (arrow keys)"));
		right->addLayout(nav);

		table = new QTableWidget(0, 3);
		table->setHorizontalHeaderLabels({"#", "White", "Black"});
		table->verticalHeader()->setVisible(false);
		table->setEditTriggers(QAbstractItemView::NoEditTriggers);
		table->setSelectionMode(QAbstractItemView::NoSelection);
		table->setFocusPolicy(Qt::NoFocus);
		table->horizontalHeader()->setSectionResizeMode(QHeaderView::Stretch);
		table->horizontalHeader()->setSectionResizeMode(0, QHeaderView::ResizeToContents);
		table->setMinimumHeight(130);
		connect(table, &QTableWidget::cellClicked, this, [this](int r, int c) {
			if (c == 0) return;
			int off = start.stm == BLACK ? 1 : 0, ply = r * 2 + (c - 1) - off;
			if (ply >= 0 && ply < (int)moves.size()) goTo(ply + 1);
		});
		right->addWidget(table, 2);

		graph = new GraphWidget;
		graph->onPick = [this](int i) { goTo(i); };
		right->addWidget(graph);
		root->addLayout(right, 2);

		buildTabs();

		// menus
		auto *fm = menuBar()->addMenu("&File");
		fm->addAction("Load PGN\u2026", [this] { loadPgnFile(); });
		fm->addAction("Load FEN\u2026", [this] { loadFen(); });
		fm->addAction("Save PGN\u2026", [this] { savePgn(false); });
		fm->addAction("Export annotated PGN\u2026", [this] { savePgn(true); });
		fm->addSeparator();
		fm->addAction("Quit", [this] { close(); });
		auto *em = menuBar()->addMenu("&Engine");
		em->addAction("Settings\u2026", [this] { settingsDialog(); });
		auto *hm = menuBar()->addMenu("&Help");
		hm->addAction("Keyboard shortcuts", [this] {
			QMessageBox::information(this, "Shortcuts", "\u2190 / \u2192  previous / next move\nHome / End  first / last position\nF  flip board\nDrag pieces or click piece then square to move.");
		});
	}

	// ------------------------------------------------------------- engines
	void startEngines() {
		coachOk = oppOk = false;
		QString path = enginePath;
		int th = threads, hs = hashMb;
		post(coachW, [this, path, th, hs] {
			coachW->eng = std::make_unique<Engine>();
			std::string err;
			bool ok = launchEngine(*coachW->eng, path, th, hs, err);
			if (!ok) coachW->eng.reset();
			post(this, [this, ok, err] { coachOk = ok; engineStarted(ok, Q(err)); });
		});
		post(oppW, [this, path, hs] {
			oppW->eng = std::make_unique<Engine>();
			std::string err;
			bool ok = launchEngine(*oppW->eng, path, 1, std::min(hs, 64), err);
			if (!ok) oppW->eng.reset();
			post(this, [this, ok] { oppOk = ok; });
		});
	}
	void engineStarted(bool ok, const QString &err) {
		if (!ok) {
			status->setText("<span style='color:#e0443a'>Stockfish not found \u2013 set the path in Engine \u2192 Settings</span>");
			QMessageBox::warning(this, "Stockfish not found",
			                     "Could not start Stockfish.\nBuild it from source and set its path in Engine \u2192 Settings (or export STOCKFISH=/path/to/stockfish).\n\n" + err);
			settingsDialog();
		} else updateStatus();
	}
	void settingsDialog() {
		QDialog d(this);
		d.setWindowTitle("Engine settings");
		auto *f = new QFormLayout(&d);
		auto *path = new QLineEdit(enginePath);
		path->setPlaceholderText("auto-detect (stockfish in PATH, $STOCKFISH, ~/Stockfish/src/stockfish)");
		auto *browse = new QPushButton("Browse\u2026");
		auto *row = new QHBoxLayout;
		row->addWidget(path, 1);
		row->addWidget(browse);
		connect(browse, &QPushButton::clicked, &d, [&] {
			QString p = QFileDialog::getOpenFileName(&d, "Select Stockfish binary");
			if (!p.isEmpty()) path->setText(p);
		});
		f->addRow("Stockfish binary", row);
		auto *dp = new QSpinBox; dp->setRange(8, 30); dp->setValue(depth);
		auto *th = new QSpinBox; th->setRange(1, 64); th->setValue(threads);
		auto *hs = new QSpinBox; hs->setRange(16, 8192); hs->setValue(hashMb); hs->setSuffix(" MB");
		auto *ms = new QSpinBox; ms->setRange(50, 10000); ms->setValue(oppMs); ms->setSuffix(" ms");
		f->addRow("Coach analysis depth", dp);
		f->addRow("Coach threads", th);
		f->addRow("Hash", hs);
		f->addRow("Opponent time per move", ms);
		auto *bb = new QDialogButtonBox(QDialogButtonBox::Ok | QDialogButtonBox::Cancel);
		f->addRow(bb);
		connect(bb, &QDialogButtonBox::accepted, &d, &QDialog::accept);
		connect(bb, &QDialogButtonBox::rejected, &d, &QDialog::reject);
		if (d.exec() != QDialog::Accepted) return;
		enginePath = path->text().trimmed();
		depth = dp->value(); threads = th->value(); hashMb = hs->value(); oppMs = ms->value();
		QSettings st("chesscoach", "chesscoach");
		st.setValue("engine", enginePath); st.setValue("depth", depth); st.setValue("threads", threads);
		st.setValue("hash", hashMb); st.setValue("oppms", oppMs);
		startEngines();
	}

	// ------------------------------------------------------------- state mgmt
	void resetState(Mode m, int humanColor, const Position &p) {
		analyseAs = -1;
		gen++;
		genA = gen;
		mode = m;
		human = humanColor;
		start = p;
		moves.clear();
		pos.assign(1, p);
		reviews.clear();
		has.clear();
		evalW.assign(1, std::nullopt);
		tags.clear();
		result = "*";
		cursor = 0;
		gameOver = engineThinking = reviewing = false;
		hintLevel = 0;
		transient.clear();
		extraArrows.clear();
		hintSqv = -1;
		previewing = false;
		previewBar->setVisible(false);
		progress->setVisible(false);
		board->flipped = (m == Play && humanColor == BLACK);
		bar->flipped = board->flipped;
		int g = gen;
		post(coachW, [this, g] { if (coachW->eng) { coachW->cache.clear(); coachW->eng->newGame(); } (void)g; });
	}
	void newGame(Mode m, int humanColor) {
		resetState(m, humanColor, Position());
		tags["Event"] = m == Play ? "Practice game vs Stockfish" : "Analysis";
		tags["White"] = (m == Play && humanColor == WHITE) ? "You" : (m == Play ? "Stockfish" : "White");
		tags["Black"] = (m == Play && humanColor == BLACK) ? "You" : (m == Play ? "Stockfish" : "Black");
		if (m == Play) {
			int elo = eloSpin->value();
			QSettings("chesscoach", "chesscoach").setValue("elo", elo);
			post(oppW, [this, elo] {
				if (!oppW->eng) return;
				if (elo >= 1320) {
					oppW->eng->option("Skill Level", "20");
					oppW->eng->option("UCI_LimitStrength", "true");
					oppW->eng->option("UCI_Elo", std::to_string(std::min(3190, elo)));
				} else {
					oppW->eng->option("UCI_LimitStrength", "false");
					oppW->eng->option("Skill Level", std::to_string(std::max(0, std::min(20, (elo - 600) / 40))));
				}
				oppW->eng->newGame();
			});
		}
		refresh();
		showWelcome();
		if (m == Play && humanColor == BLACK) requestEngineMove();
	}
	void showWelcome() {
		transient = mode == Play
		                ? "<h3>Game on!</h3><p>You play <b>" + QString(human == WHITE ? "White" : "Black") +
		                      "</b>. Drag a piece (or click a piece, then a square).</p><p>After every move of yours the coach tells you how good it was and <b>why</b> \u2013 "
		                      "what it hangs, what it misses, and what to play instead. Use <b>Hint</b> if you are stuck.</p>"
		                : "<h3>Analysis board</h3><p>Move pieces for both sides, or load a game with <b>File \u2192 Load PGN</b> and press <b>Review game</b>. "
		                  "Click any move in the list (or use \u2190 \u2192) to see what the coach thinks of it.</p>";
		refresh();
	}
	void pushMove(const Move &m) {
		moves.push_back(m);
		pos.push_back(pos.back().after(m));
		reviews.emplace_back();
		has.push_back(0);
		evalW.push_back(std::nullopt);
	}
	void truncateTo(int n) {
		moves.resize(n);
		pos.resize(n + 1);
		reviews.resize(n);
		has.resize(n);
		evalW.resize(n + 1);
		gameOver = false;
		result = "*";
	}
	bool userMayMove(int color) {
		if (previewing || !board) return false;
		if (mode == Play) return !gameOver && color == human && cursor == (int)moves.size() && !engineThinking && oppOk;
		return !gameOver || true;
	}

	void applyMove(Move m, bool user) {
		if (previewing) return;
		bool atEnd = cursor == (int)moves.size();
		if (user && cursor < (int)moves.size()) truncateTo(cursor);
		int ply = (int)moves.size();
		pushMove(m);
		transient.clear();
		hintLevel = 0;
		extraArrows.clear();
		hintSqv = -1;
		if (user || atEnd) cursor = (int)moves.size();
		Status stt = pos.back().status();
		if (stt != Status::Ongoing) {
			gameOver = true;
			if (stt == Status::Checkmate) result = pos.back().stm == WHITE ? "0-1" : "1-0";
			else result = "1/2-1/2";
		}
		bool wantReview = coachCheck->isChecked() && (mode == Free || user);
		if (wantReview) requestReview(ply);
		refresh();
		if (gameOver) {
			if (moves.size() >= 4) QTimer::singleShot(400, this, [this, g = gen] { if (g == gen) runFullReview(); });
		} else if (mode == Play && pos.back().stm != human) requestEngineMove();
	}

	void requestEngineMove() {
		if (mode != Play || gameOver || !oppOk) return;
		engineThinking = true;
		updateStatus();
		int g = gen;
		size_t n = moves.size();
		std::string fen = pos.back().fen();
		int ms = oppMs;
		post(oppW, [this, g, n, fen, ms] {
			std::string best, err;
			try {
				if (oppW->eng) best = oppW->eng->analyse(fen, 12, ms, 1).best;
			} catch (std::exception &e) { err = e.what(); }
			post(this, [this, g, n, best, err] {
				if (g != gen || moves.size() != n) return;
				engineThinking = false;
				Move m;
				if (!findLegal(pos.back(), best, m)) { status->setText("Engine error: " + Q(err)); return; }
				applyMove(m, false);
			});
		});
	}

	void requestReview(int ply) {
		int g = gen, dp = depth;
		Position P = pos[ply];
		Move m = moves[ply];
		bool you = P.stm == mySide();
		Level lv = level;
		ReviewCtx ctx;
		if (ply > 0) { ctx.hasPrev = true; ctx.prev = moves[ply - 1]; ctx.prevWasCapture = capturedType(pos[ply - 1], moves[ply - 1]) != 0; }
		post(coachW, [this, g, dp, P, m, ply, you, lv, ctx] {
			if (!coachW->eng) return;
			try {
				AnalyseFn an = [this](const Position &p, int d, int mpv) { return cached(p, d, mpv); };
				Review r = reviewOne(P, m, an, dp, you ? Voice::youV(lv) : Voice::side(P.stm, lv), ctx);
				r.ply = ply;
				Position A = P.after(m);
				Analysis b = cached(P, dp, 3), a = cached(A, dp, 3);
				Score bw = whitePov(b.lines.empty() ? Score{} : b.lines[0].score, P.stm);
				Score aw = whitePov(a.lines.empty() ? Score{} : a.lines[0].score, A.stm);
				post(this, [this, g, ply, m, r, bw, aw] {
					if (g != gen || ply >= (int)moves.size() || moves[ply] != m) return;
					reviews[ply] = r;
					has[ply] = 1;
					evalW[ply] = bw;
					evalW[ply + 1] = aw;
					if (cursor >= ply && cursor <= ply + 2) { transient.clear(); }
					refresh();
				});
			} catch (std::exception &e) { post(this, [this, e = std::string(e.what())] { status->setText("Engine error: " + Q(e)); }); }
		});
	}
	Analysis cached(const Position &P, int dp, int mpv) { // runs on coach thread
		std::string key = P.fen() + "#" + std::to_string(dp) + "#" + std::to_string(mpv);
		auto it = coachW->cache.find(key);
		if (it != coachW->cache.end()) return it->second;
		Analysis a = evalPosition(*coachW->eng, P, dp, 0, mpv);
		if (coachW->cache.size() > 4000) coachW->cache.clear();
		coachW->cache[key] = a;
		return a;
	}

	void runFullReview() {
		if (moves.empty()) { transient = "<p>Nothing to review yet \u2013 play some moves or load a PGN.</p>"; refresh(); return; }
		if (!coachOk) { QMessageBox::warning(this, "Engine", "Stockfish is not running."); return; }
		reviewing = true;
		int g = gen, dp = depth;
		Level lv = level;
		std::vector<Position> ps = pos;
		std::vector<Move> mv = moves;
		std::vector<char> youv;
		for (size_t i = 0; i < mv.size(); i++) youv.push_back(ps[i].stm == mySide());
		progress->setRange(0, (int)mv.size());
		progress->setValue(0);
		progress->setFormat("Reviewing game\u2026 %v/%m");
		progress->setVisible(true);
		updateStatus();
		post(coachW, [this, g, dp, lv, ps, mv, youv] {
			if (!coachW->eng) return;
			try {
				AnalyseFn an = [this](const Position &p, int d, int mpv) { return cached(p, d, mpv); };
				GameReview gr = reviewGame(
				    ps, mv, an, dp, [&](size_t i) { return youv[i] ? Voice::youV(lv) : Voice::side(ps[i].stm, lv); },
				    [&](size_t i, size_t) { post(this, [this, g, i] { if (g == gen) progress->setValue((int)i); }); }, [&] { return genA != g; });
				if (genA != g || gr.reviews.size() != mv.size()) return;
				post(this, [this, g, gr, mv] {
					if (g != gen || mv.size() > moves.size()) return;
					for (size_t i = 0; i < mv.size() && i < moves.size(); i++) {
						if (moves[i] != mv[i]) return;
						reviews[i] = gr.reviews[i];
						has[i] = 1;
					}
					for (size_t i = 0; i < gr.evalWhite.size() && i < evalW.size(); i++) evalW[i] = gr.evalWhite[i];
					reviewing = false;
					progress->setVisible(false);
					recordGameProgress();
					transient = summaryHtml();
					refresh();
				});
			} catch (std::exception &e) {
				post(this, [this, e = std::string(e.what())] { reviewing = false; progress->setVisible(false); status->setText("Engine error: " + Q(e)); });
			}
		});
	}

	// ------------------------------------------------------------- teaching helpers
	void buildTabs() {
		sv.analyse = [this](const Position &P, int mpv, std::function<void(Analysis)> cb) {
			int dp = depth;
			post(coachW, [this, P, mpv, dp, cb] {
				if (!coachW->eng) return;
				Analysis a;
				try { a = cached(P, dp, mpv); } catch (std::exception &) {}
				post(this, [cb, a] { cb(a); });
			});
		};
		sv.currentPosition = [this] { return pos[std::min<size_t>(cursor, pos.size() - 1)]; };
		sv.selectedReview = [this]() -> const Review * { return cursor > 0 && cursor <= (int)has.size() && has[cursor - 1] ? &reviews[cursor - 1] : nullptr; };
		sv.level = [this] { return level; };
		sv.switchTab = [this](int i) { tabs->setCurrentIndex(i); };
		sv.mistakePuzzles = [this] { return mistakePuzzlesFromReviews(); };
		sv.showArrows = [this](const std::vector<std::string> &mv) {
			extraArrows.clear();
			const Position &P = pos[std::min<size_t>(cursor, pos.size() - 1)];
			for (auto &u : mv) { Move m; if (findLegal(P, u, m)) extraArrows.push_back({m.from, m.to, QColor("#2f9e44")}); }
			refresh();
		};
		sv.engineOk = [this] { return coachOk; };
		sv.progress = &prog;
		sv.save = [this] { prog.save(); };
		learnT = new LearnTab(sv);
		trainT = new TrainTab(sv);
		quizT = new QuizTab(sv);
		askT = new AskTab(sv);
		progT = new ProgressTab(sv);
		tabs->addTab(learnT, "Learn");
		tabs->addTab(trainT, "Train");
		tabs->addTab(quizT, "Quiz");
		tabs->addTab(askT, "Ask the Coach");
		tabs->addTab(progT, "Progress");
		learnT->startPuzzles = [this](const std::string &t, int n) { trainT->startTheme(t, n); tabs->setCurrentIndex(Services::TrainT); };
		learnT->startQuiz = [this](const std::string &k, int n) { quizT->begin(k, n); tabs->setCurrentIndex(Services::QuizT); };
		auto openLesson = [this](const std::string &id) { if (id.empty()) { tabs->setCurrentIndex(Services::LearnT); return; } learnT->openLesson(id); tabs->setCurrentIndex(Services::LearnT); };
		auto openPuzzles = [this](const std::string &t) { trainT->startTheme(t, 5); tabs->setCurrentIndex(Services::TrainT); };
		askT->openLesson = openLesson;
		askT->openPuzzles = openPuzzles;
		progT->openLesson = openLesson;
		progT->openPuzzles = openPuzzles;
		connect(tabs, &QTabWidget::currentChanged, this, [this](int i) { if (i == Services::ProgressT) progT->refresh(); if (i == Services::LearnT) learnT->rebuildList(); });
	}
	int mySide() const { return mode == Play ? human : analyseAs; }
	void setLevel(Level l) {
		level = l;
		prog.level = (int)l;
		prog.save();
		QSettings("chesscoach", "chesscoach").setValue("level", (int)l);
		bool any = false;
		for (auto c : has) any |= c != 0;
		if (any && coachOk && !reviewing) runFullReview(); // analyses are cached, so re-explaining is quick
		else refresh();
	}
	void recordGameProgress() {
		for (auto c : has) if (!c) return;
		if (moves.size() < 4) return;
		std::string w = tags.count("White") ? tags["White"] : "White", b = tags.count("Black") ? tags["Black"] : "Black";
		GameRecord g = makeGameRecord(reviews, w, b, result, mySide());
		if (mySide() >= 0 && mode == Play) { (human == WHITE ? w : b) = "You"; g.white = w; g.black = b; }
		prog.recordGame(g);
		prog.save();
		if (progT) progT->refresh();
	}
	std::vector<Puzzle> mistakePuzzlesFromReviews() {
		std::vector<std::pair<double, int>> v;
		for (size_t i = 0; i < reviews.size() && i < has.size(); i++) {
			if (!has[i] || !isBadCls(reviews[i].cls) || reviews[i].best.null() || reviews[i].drop < 8) continue;
			if (mySide() >= 0 && reviews[i].mover != mySide()) continue;
			v.push_back({reviews[i].drop, (int)i});
		}
		std::sort(v.rbegin(), v.rend());
		std::vector<Puzzle> out;
		for (size_t k = 0; k < v.size() && k < 8; k++) out.push_back(puzzleFromReview(reviews[v[k].second], v[k].second));
		return out;
	}
	void retryMistakes() {
		auto pz = mistakePuzzlesFromReviews();
		if (pz.empty()) { transient = "<p>No mistakes to retry yet. Press <b>Review game</b> first - the coach turns your mistakes into puzzles.</p>"; refresh(); return; }
		trainT->startMistakes();
		tabs->setCurrentIndex(Services::TrainT);
	}
	void showThreats() {
		if (previewing) endPreview();
		const Position &P = pos[std::min<size_t>(cursor, pos.size() - 1)];
		transient = Q(threatsHtml(P)) + "<p style='color:#888'>Red arrows show the opponent's threatening moves.</p>";
		extraArrows.clear();
		for (auto &t : threatsAgainst(P, P.stm, 3)) extraArrows.push_back({t.m.from, t.m.to, QColor("#c0392b")});
		if (arrowCheck && !arrowCheck->isChecked()) arrowCheck->setChecked(true);
		refresh();
	}

	// ------------------------------------------------------------- hint / analyze position
	void hint() {
		if (previewing) endPreview();
		if (mode == Play && (gameOver || pos.back().stm != human || cursor != (int)moves.size())) { transient = "<p>Hints are available on your turn.</p>"; refresh(); return; }
		if (cursor >= (int)pos.size()) return;
		Position P = pos[cursor];
		if (P.legal().empty()) return;
		int g = gen, dp = depth, cur = cursor, lvl = hintLevel;
		transient = "<p><i>Thinking\u2026</i></p>";
		refresh();
		post(coachW, [this, g, dp, P, cur, lvl] {
			if (!coachW->eng) return;
			try {
				Analysis a = cached(P, dp, 1);
				post(this, [this, g, P, cur, lvl, a] {
					if (g != gen || cur != cursor) return;
					Move b;
					if (a.lines.empty() || a.lines[0].pv.empty() || !findLegal(P, a.lines[0].pv[0], b)) { transient = "<p>No hint available.</p>"; refresh(); return; }
					if (lvl == 0) {
						hintSqv = b.from;
						transient = "<h3>\U0001F4A1 Hint</h3><p>Look at your <b>" + Q(pieceName(typeOf(P.b[b.from]))) + "</b> (highlighted). What can it do? Press <b>Hint</b> again to see the move.</p>";
						hintLevel = 1;
					} else {
						hintSqv = -1;
						extraArrows = {{b.from, b.to, QColor("#2f9e44")}};
						auto d = describeMove(P, b);
						QString h = "<h3>\U0001F4A1 Best move: <span style='color:#6cbf3c'>" + Q(P.san(b)).toHtmlEscaped() + "</span> (" + Q(fmtEval(whitePov(a.lines[0].score, P.stm))) + ")</h3>";
						if (!d.empty()) h += "<p>Why: it " + Q(joinAnd(d)).toHtmlEscaped() + ".</p>";
						h += "<p>Engine line: " + Q(pvLine(P, a.lines[0].pv, 7)).toHtmlEscaped() + "</p>";
						transient = h;
						hintLevel = 2;
					}
					refresh();
				});
			} catch (std::exception &e) { post(this, [this, e = std::string(e.what())] { status->setText("Engine error: " + Q(e)); }); }
		});
	}

	void analyzePosition() {
		if (previewing) endPreview();
		if (cursor >= (int)pos.size() || !coachOk) return;
		Position P = pos[cursor];
		int g = gen, dp = depth, cur = cursor;
		transient = "<p><i>Analysing position\u2026</i></p>";
		refresh();
		post(coachW, [this, g, dp, P, cur] {
			if (!coachW->eng) return;
			try {
				Analysis a = cached(P, dp, 3);
				post(this, [this, g, P, cur, a] {
					if (g != gen || cur != cursor) return;
					if (a.lines.empty() || a.lines[0].pv.empty()) { transient = "<h3>Game over</h3><p>No legal moves in this position.</p>"; refresh(); return; }
					Score s = a.lines[0].score;
					QString h = "<h3>Position analysis</h3><p><b>" + Q(fmtEval(whitePov(s, P.stm))) + "</b> \u2013 " +
					            Q(evalWords(winPct(s), colorName(P.stm), colorName(1 - P.stm))) + ". " + Q(colorName(P.stm)) + " to move.</p>";
					for (int c = 0; c < 2; c++) {
						auto lp = loosePieces(P, c);
						if (lp.empty()) continue;
						std::vector<std::string> n;
						for (int q : lp) n.push_back(pieceOn(P, q));
						h += "<p style='color:#e6b800'>\u26A0 " + Q(colorName(c)) + "'s pieces under pressure: " + Q(joinAnd(n)).toHtmlEscaped() + "</p>";
					}
					extraArrows.clear();
					static const char *cols[] = {"#2f9e44", "#2d6cdf", "#9a9a9a"};
					h += "<p><b>Best moves</b></p><ol>";
					for (size_t i = 0; i < a.lines.size(); i++) {
						Move m;
						if (a.lines[i].pv.empty() || !findLegal(P, a.lines[i].pv[0], m)) continue;
						extraArrows.push_back({m.from, m.to, QColor(cols[std::min<size_t>(i, 2)])});
						auto d = describeMove(P, m);
						h += "<li><b>" + Q(P.san(m)).toHtmlEscaped() + "</b> <span style='color:#aaa'>" + Q(fmtEval(whitePov(a.lines[i].score, P.stm))) + "</span> \u2013 " +
						     Q(pvLine(P, a.lines[i].pv, 6)).toHtmlEscaped();
						if (!d.empty()) h += "<br><i>idea: it " + Q(joinAnd(d)).toHtmlEscaped() + "</i>";
						h += "</li>";
					}
					h += "</ol>";
					transient = h;
					refresh();
				});
			} catch (std::exception &e) { post(this, [this, e = std::string(e.what())] { status->setText("Engine error: " + Q(e)); }); }
		});
	}

	void undo() {
		if (moves.empty()) return;
		if (previewing) endPreview();
		int n = (int)moves.size() - 1;
		if (mode == Play) while (n > 0 && pos[n].stm != human) n--;
		truncateTo(std::max(0, n));
		gen++;
		genA = gen;
		engineThinking = reviewing = false;
		progress->setVisible(false);
		cursor = (int)moves.size();
		transient.clear();
		extraArrows.clear();
		hintSqv = -1;
		hintLevel = 0;
		refresh();
		if (mode == Play && !gameOver && pos.back().stm != human) requestEngineMove();
	}

	// ------------------------------------------------------------- navigation
	void goTo(int c) {
		if (previewing) endPreview();
		c = std::max(0, std::min((int)moves.size(), c));
		if (c != cursor) { transient.clear(); extraArrows.clear(); hintSqv = -1; hintLevel = 0; }
		cursor = c;
		refresh();
	}
	void stepBack() { if (previewing) stepPreview(-1); else goTo(cursor - 1); }
	void stepFwd() { if (previewing) stepPreview(+1); else goTo(cursor + 1); }
	void flipBoard() { board->flipped = !board->flipped; bar->flipped = board->flipped; board->update(); bar->update(); }

	// ------------------------------------------------------------- previews
	void startPreview(const Position &from, const std::vector<Move> &seq) {
		previewing = true;
		prevPos.assign(1, from);
		prevMv = seq;
		prevSan.clear();
		Position p = from;
		for (auto &m : seq) { prevSan.push_back(p.san(m)); p = p.after(m); prevPos.push_back(p); }
		prevIdx = 0;
		previewBar->setVisible(true);
		refresh();
	}
	void stepPreview(int d) {
		prevIdx = std::max(0, std::min((int)prevMv.size(), prevIdx + d));
		refresh();
	}
	void endPreview() { previewing = false; previewBar->setVisible(false); refresh(); }
	std::vector<Move> pvMoves(const Position &p, const std::vector<std::string> &pv) {
		std::vector<Move> out;
		playPv(p, pv, 40, &out);
		return out;
	}
	void onLink(const QString &l) {
		if (l.startsWith("ply:")) { goTo(l.mid(4).toInt() + 1); return; }
		if (l.startsWith("retry:")) { retryMistakes(); return; }
		if (l.startsWith("ask:")) { tabs->setCurrentIndex(Services::AskT); return; }
		if (l.startsWith("lesson:")) { learnT->openLesson(S(l.mid(7))); tabs->setCurrentIndex(Services::LearnT); return; }
		if (l.startsWith("puzzles:")) { trainT->startTheme(S(l.mid(8)), 5); tabs->setCurrentIndex(Services::TrainT); return; }
		if (l.startsWith("palt:")) {
			auto parts = l.mid(5).split(':');
			if (parts.size() == 2) {
				int ply = parts[0].toInt(), k = parts[1].toInt();
				if (ply >= 0 && ply < (int)moves.size() && has[ply] && k >= 0 && k < (int)reviews[ply].alts.size()) startPreview(pos[ply], pvMoves(pos[ply], reviews[ply].alts[k].pv));
			}
			return;
		}
		int c = l.indexOf(':');
		if (c < 0) return;
		QString kind = l.left(c);
		int ply = l.mid(c + 1).toInt();
		if (ply < 0 || ply >= (int)moves.size() || !has[ply]) return;
		const Review &r = reviews[ply];
		const Position &P = pos[ply];
		if (kind == "best") { showBest = !showBest; refresh(); }
		else if (kind == "pbest") startPreview(P, pvMoves(P, r.bestPv));
		else if (kind == "pplayed") {
			std::vector<Move> seq{r.m};
			for (auto &m : pvMoves(P.after(r.m), r.afterPv)) seq.push_back(m);
			startPreview(P, seq);
		}
	}

	// ------------------------------------------------------------- rendering
	QString evalStr(const std::optional<Score> &s) { return s ? Q(fmtEval(*s)) : "?"; }

	void updateStatus() {
		QString s;
		if (!coachOk && !oppOk) s = "Starting Stockfish\u2026";
		else if (gameOver) {
			Status st = pos.back().status();
			s = st == Status::Checkmate ? "<b>Checkmate</b> \u2013 " + QString(pos.back().stm == WHITE ? "Black" : "White") + " wins"
			                            : "<b>Draw</b> (" + QString(st == Status::Stalemate ? "stalemate" : st == Status::FiftyMove ? "50-move rule" : "insufficient material") + ")";
		} else if (reviewing) s = "Coach is reviewing the whole game\u2026";
		else if (mode == Play) s = engineThinking ? "Stockfish is thinking\u2026" : (pos.back().stm == human ? "<b>Your move</b>" : "Waiting for Stockfish\u2026");
		else s = QString::fromStdString(colorName(pos[std::min<size_t>(cursor, pos.size() - 1)].stm)) + " to move \u2013 analysis board";
		if (cursor < (int)moves.size()) s += "  <span style='color:#888'>(viewing an earlier position \u2013 press End for the latest)</span>";
		status->setText(s);
	}

	void refresh() {
		updateStatus();
		Position shown;
		Move lastMv;
		if (previewing) {
			shown = prevPos[prevIdx];
			if (prevIdx > 0) lastMv = prevMv[prevIdx - 1];
		} else {
			shown = pos[cursor];
			if (cursor > 0) lastMv = moves[cursor - 1];
		}
		board->setPosition(shown);
		board->last = lastMv;
		board->arrows.clear();
		board->badgeSq = -1;
		board->hintSq = previewing ? -1 : hintSqv;
		if (!previewing) {
			bool arrows = arrowCheck->isChecked();
			if (cursor > 0 && has[cursor - 1]) {
				const Review &r = reviews[cursor - 1];
				if (arrows && showBest && !r.isBest && r.drop >= 5 && !r.best.null()) {
					board->arrows.push_back({r.m.from, r.m.to, QColor("#c0392b")});
					board->arrows.push_back({r.best.from, r.best.to, QColor("#2f9e44")});
				}
				QString bt = clsBadge(r.cls);
				if (!bt.isEmpty()) { board->badgeSq = r.m.to; board->badgeText = bt; board->badgeCol = clsCol(r.cls); }
			}
			if (arrows) for (auto &a : extraArrows) board->arrows.push_back(a);
		}
		// eval bar
		std::optional<Score> ev;
		for (int i = std::min<int>(cursor, (int)evalW.size() - 1); i >= 0 && !ev; i--) ev = evalW[i];
		bar->wp = ev ? winPct(*ev) : 50;
		bar->text = ev ? Q(fmtEval(*ev)) : "";
		bar->update();
		// panel
		if (!transient.isEmpty()) panel->setHtml(wrap(transient));
		else panel->setHtml(wrap(htmlForPly(cursor - 1)));
		// preview label
		if (previewing) {
			QString t;
			Position p = prevPos[0];
			for (size_t i = 0; i < prevMv.size(); i++) {
				QString num = p.stm == WHITE ? QString::number(p.full) + ". " : (i == 0 ? QString::number(p.full) + "\u2026 " : "");
				QString mv = Q(prevSan[i]).toHtmlEscaped();
				if ((int)i + 1 == prevIdx) mv = "<b style='color:#4aa3ff'>" + mv + "</b>";
				t += num + mv + " ";
				p = p.after(prevMv[i]);
			}
			previewLabel->setText("<span style='color:#aaa'>Line preview:</span> " + t);
		}
		rebuildTable();
		// graph
		graph->wp.clear();
		graph->marks.assign(moves.size() + 1, QColor(0, 0, 0, 0));
		for (size_t i = 0; i < evalW.size(); i++) graph->wp.push_back(evalW[i] ? std::optional<double>(winPct(*evalW[i])) : std::nullopt);
		for (size_t i = 0; i < moves.size(); i++)
			if (has[i] && (reviews[i].drop >= 5 || reviews[i].cls == "Brilliant" || reviews[i].cls == "Great")) graph->marks[i + 1] = clsCol(reviews[i].cls);
		graph->cursor = cursor;
		graph->update();
	}

	void rebuildTable() {
		int off = start.stm == BLACK ? 1 : 0, n = (int)moves.size(), rows = (n + off + 1) / 2;
		table->setRowCount(rows);
		for (int r = 0; r < rows; r++) {
			auto *num = new QTableWidgetItem(QString::number(start.full + r));
			num->setForeground(QColor("#888"));
			table->setItem(r, 0, num);
			for (int c = 0; c < 2; c++) {
				int ply = r * 2 + c - off;
				auto *it = new QTableWidgetItem;
				if (ply >= 0 && ply < n) {
					QString t = Q(pos[ply].san(moves[ply]));
					if (has[ply]) t += Q(clsSymbol(reviews[ply].cls));
					it->setText(t);
					if (has[ply]) {
						auto &c2 = reviews[ply].cls;
						if (isBadCls(c2) || c2 == "Brilliant" || c2 == "Great") it->setForeground(clsCol(c2));
						it->setToolTip(Q(c2));
					}
					if (ply + 1 == cursor) { it->setBackground(QColor("#2d5a8a")); QFont f = it->font(); f.setBold(true); it->setFont(f); }
				}
				table->setItem(r, c + 1, it);
			}
		}
		if (cursor > 0) table->scrollToItem(table->item((cursor - 1 + off) / 2, 1 + (cursor - 1 + off) % 2));
	}

	QString wrap(const QString &body) {
		return "<html><body style='font-size:14px;'>" + body + "</body></html>";
	}

	QString htmlForPly(int ply) {
		if (ply < 0) return mode == Play ? "<p>Make your move.</p>" : "<p>Start position. Move a piece, or load a PGN.</p>";
		const Position &P = pos[ply];
		const Move &m = moves[ply];
		std::string label = std::to_string(P.full) + (P.stm == WHITE ? ". " : "... ") + P.san(m);
		if (has[ply]) return reviewHtml(reviews[ply], ply);
		QString h = "<h3>" + Q(label).toHtmlEscaped() + "</h3>";
		if (mode == Play && P.stm != human) {
			if (ply > 0 && has[ply - 1] && pos[ply - 1].stm == human) h = "<p style='color:#888'>Feedback on your last move:</p>" + reviewHtml(reviews[ply - 1], ply - 1) + "<hr>" + h;
			h += "<p>Stockfish played <b>" + Q(P.san(m)).toHtmlEscaped() + "</b>.</p>";
			const Position &A = pos[ply + 1];
			std::vector<std::string> warn;
			if (A.inCheck()) warn.push_back("your king is in check");
			for (auto &t : threatsAgainst(A, human, 2)) warn.push_back("the opponent " + t.text);
			if (!warn.empty()) h += "<p style='color:#e6b800'>\u26A0 Watch out: " + Q(joinAnd(warn)).toHtmlEscaped() + ".</p>";
			auto lo = loosePieces(A, 1 - human);
			for (int s : lo) { h += "<p style='color:#6cbf3c'>\U0001F3AF Opportunity: the opponent's " + Q(pieceOn(A, s)).toHtmlEscaped() + " is loose.</p>"; break; }
			h += "<p style='color:#888'>Press <b>Hint</b> if you want help finding a move.</p>";
		} else if (coachCheck->isChecked() && coachOk) h += "<p><i>Coach is analysing this move\u2026</i></p>";
		else h += "<p>Not analysed. Press <b>Review game</b> to analyse every move.</p>";
		return h;
	}

	QString reviewHtml(const Review &r, int ply) {
		QString col = clsCol(r.cls).name();
		bool bad = isBadCls(r.cls);
		bool special = r.cls == "Brilliant" || r.cls == "Great";
		QString P_ = QString::number(ply);
		QString h = "<div style='font-size:19px'><b>" + E(moveLabel(r)) + Q(clsSymbol(r.cls)) + "</b> &nbsp;<span style='color:" + col + "'><b>" + Q(r.cls) + "</b></span>";
		if (r.confirmed) h += " <span style='font-size:11px; color:#8aa'>(verified at greater depth)</span>";
		h += "</div>";
		if (!r.summary.empty()) h += "<p style='font-size:15px; margin-top:4px'><b>" + E(r.summary) + "</b></p>";
		if (special && !r.special.empty()) h += cssBox(r.cls == "Brilliant" ? "#14363c" : "#1d2d47", "<b style='color:" + col + "'>" + (r.cls == "Brilliant" ? "\u2728 Why this is brilliant" : "\u2B50 Why this is great") + "</b><br>" + E(r.special));
		if (r.cls == "Book" && !r.special.empty()) h += cssBox("#3a3226", "<b style='color:#c8a46e'>\U0001F4D6 Opening theory</b><br>" + E(r.special) + (r.openingIdea.empty() ? "" : "<br>" + E(r.openingIdea)));
		// the opponent had just erred and this move did not punish it
		if (ply > 0 && has[ply - 1] && reviews[ply - 1].mover != r.mover && reviews[ply - 1].drop >= 10 && !r.isBest && r.drop >= 5)
			h += "<p style='color:#6cbf3c'>\U0001F4A1 The previous move (" + E(moveLabel(reviews[ply - 1])) + ") was a " + Q(reviews[ply - 1].cls).toLower() + " - this was the moment to punish it.</p>";
		if (ply > 0 && has[ply - 1] && reviews[ply - 1].mover != r.mover && reviews[ply - 1].cls == "Blunder" && r.isBest && r.drop < 1)
			h += "<p style='color:#6cbf3c'>\U0001F4A1 Your opponent blundered on the previous move and you found the punishment.</p>";
		if (!r.threatsBefore.empty() && (bad || special))
			h += "<p style='color:#e6b800'>\u26A0 <b>Before this move</b>, the opponent " + E(r.threatsBefore[0]) + ".</p>";
		h += "<table width='100%' cellspacing='0' cellpadding='4' bgcolor='#33312e'><tr><td width='55' style='color:#aaa'>Before</td><td>" + E(r.evalBeforePlain) + "</td></tr>"
		     "<tr><td style='color:#aaa'>After</td><td><b>" + E(r.evalAfterPlain) + "</b>";
		if (r.drop >= 1) h += QString(" <span style='color:%1'>(%2% less chance to win)</span>").arg(col).arg((int)std::lround(r.drop));
		h += "</td></tr></table>";
		auto sect = [&](const QString &icon, const QString &title, const std::vector<std::string> &v, const QString &c) {
			if (v.empty()) return;
			h += "<p style='margin-bottom:2px'><b style='color:" + c + "'>" + icon + " " + title + "</b></p><ul style='margin-top:2px'>";
			for (auto &l : v) h += "<li>" + E(l) + "</li>";
			h += "</ul>";
		};
		sect("\U0001F50D", "What happened", r.what, "#e6b800");
		sect(bad ? "\u2753" : "\u2705", bad ? "Why it matters" : "Why it works", r.why, bad ? "#ef8a17" : "#6cbf3c");
		if (!bad) sect("\U0001F3AF", "What the move threatens", r.idea, "#5aa0d8");
		sect("\U0001F4A1", bad ? "What to do instead" : "Note", r.fix, "#6cbf3c");
		if (!r.threatsAfter.empty() && ply + 1 <= (int)moves.size())
			h += "<p style='color:#e6b800'>\u26A0 <b>Watch out next:</b> after this move the opponent " + E(r.threatsAfter[0]) + ".</p>";
		if (!r.lesson.empty() && (bad || r.cls == "Brilliant" || r.cls == "Great"))
			h += cssBox("#2f3d2a", "<b style='color:#8cc152'>\U0001F393 Lesson</b><br>" + E(r.lesson));
		if (!r.think.empty() && bad) h += cssBox("#352d44", "<b style='color:#b79cf0'>\U0001F9E0 Ask yourself next time</b><br>" + E(r.think));
		// alternatives and variations
		if (!r.alts.empty() && (bad || r.drop >= 2 || special)) {
			h += "<p style='margin-bottom:2px'><b>Other good moves</b> <span style='color:#888'>(click to preview)</span></p><ul style='margin-top:2px'>";
			for (size_t k = 0; k < r.alts.size() && k < 3; k++) {
				auto &al = r.alts[k];
				h += "<li><a href='palt:" + P_ + ":" + QString::number(k) + "' style='color:#4aa3ff'><b>" + E(al.san) + "</b></a> (" + Q(fmtEval(whitePov(al.score, r.mover))) + ")" + (al.idea.empty() ? "" : " \u2013 " + E(al.idea)) + "</li>";
			}
			h += "</ul>";
		}
		if (bad && !r.best.null()) {
			h += "<p><a href='pbest:" + P_ + "' style='color:#4aa3ff'>\u25B6 Preview the better line</a> &nbsp; ";
			if (!r.afterPv.empty()) h += "<a href='pplayed:" + P_ + "' style='color:#e0443a'>\u25B6 See how the opponent punishes this move</a>";
			h += "</p><p style='color:#888'>Green arrow = better move, red arrow = what was played. <a href='best:" + P_ + "' style='color:#888'>Show/hide arrows</a></p>";
		} else if (!r.isBest && r.drop >= 2 && !r.bestSan.empty()) h += "<p><a href='pbest:" + P_ + "' style='color:#4aa3ff'>\u25B6 Preview the engine's line</a></p>";
		else if (special && !r.bestPv.empty()) h += "<p><a href='pbest:" + P_ + "' style='color:#4aa3ff'>\u25B6 Replay the main line</a></p>";
		if (!r.openingName.empty() && r.cls != "Book" && (ply < 24))
			h += "<p style='color:#c8a46e'>\U0001F4D6 Opening: <b>" + E(r.openingName) + "</b>" + (r.openingIdea.empty() ? "" : " \u2013 " + E(r.openingIdea)) + "</p>";
		h += "<p style='color:#888'>Want to know more? Ask the coach: <a href='ask:" + P_ + "' style='color:#888'>open the Ask the Coach tab</a></p>";
		if (termsCheck->isChecked() && !r.terms.empty() && level != Level::Advanced) {
			h += "<p style='margin-bottom:2px'><b style='color:#9aa5b1'>\U0001F4D6 Terms used</b></p><ul style='margin-top:2px; color:#b8c0c8'>";
			for (auto &t : r.terms)
				for (auto &g : glossary())
					if (t == g.title) h += "<li><b>" + Q(g.title).toHtmlEscaped() + "</b> \u2013 " + Q(g.text).toHtmlEscaped() + "</li>";
			h += "</ul>";
		}
		return h;
	}

	QString storyHtml() {
		QString h = "<h3>The story of the game</h3>";
		auto nm = [&](int c) { std::string k = c == WHITE ? "White" : "Black"; return tags.count(k) && tags[k] != "?" ? tags[k] : colorName(c); };
		int fm = ((int)moves.size() + 1) / 2;
		Status st = pos.back().status();
		QString res;
		if (st == Status::Checkmate) res = E(nm(pos.back().stm == WHITE ? BLACK : WHITE)) + " won by checkmate on move " + QString::number(fm) + ".";
		else if (result == "1-0" || result == "0-1") res = E(nm(result == "1-0" ? WHITE : BLACK)) + " won the game (resignation or time) after " + QString::number(fm) + " moves.";
		else if (result == "1/2-1/2" || st != Status::Ongoing) res = "The game ended in a draw after " + QString::number(fm) + " moves.";
		else res = "The game (" + QString::number(fm) + " moves so far) is not finished.";
		h += "<p>" + res + "</p>";
		// decisive moment
		std::vector<double> w;
		double lastv = 50;
		for (auto &e : evalW) { if (e) lastv = winPct(*e); w.push_back(lastv); }
		int dec = -1;
		for (int i = (int)w.size() - 1; i >= 1; i--) {
			bool ok = true;
			for (int j = i; j < (int)w.size(); j++) if (std::fabs(w[j] - 50) < 30 || (w[j] > 50) != (w[i] > 50)) { ok = false; break; }
			if (!ok) break;
			dec = i;
		}
		if (dec >= 1 && dec < (int)w.size() - 1)
			h += "<p>\u2696 The game was effectively decided around <a href='ply:" + QString::number(dec - 1) + "' style='color:#4aa3ff'>" + E(moveLabel(reviews[dec - 1])) + "</a> - from there " +
			     E(nm(w[dec] > 50 ? WHITE : BLACK)) + " had a winning position.</p>";
		// first slips
		QString slips;
		for (int c = 0; c < 2; c++)
			for (size_t i = 0; i < moves.size(); i++)
				if (has[i] && reviews[i].mover == c && reviews[i].drop >= 5) {
					slips += "<li>" + E(nm(c)) + "'s first slip: <a href='ply:" + QString::number(i) + "' style='color:" + clsCol(reviews[i].cls).name() + "'>" + E(moveLabel(reviews[i])) +
					         "</a> (" + Q(reviews[i].cls).toLower() + ")</li>";
					break;
				}
		if (!slips.isEmpty()) h += "<ul>" + slips + "</ul>";
		// turning points
		std::vector<int> big;
		for (size_t i = 0; i < moves.size(); i++) if (has[i] && reviews[i].drop >= 10) big.push_back((int)i);
		std::sort(big.begin(), big.end(), [&](int a, int b) { return reviews[a].drop > reviews[b].drop; });
		if (!big.empty()) {
			h += "<p><b>Turning points</b></p><ul>";
			for (size_t k = 0; k < big.size() && k < 4; k++) {
				const Review &r = reviews[big[k]];
				h += "<li><a href='ply:" + QString::number(big[k]) + "' style='color:" + clsCol(r.cls).name() + "'>" + E(moveLabel(r)) + Q(clsSymbol(r.cls)) + "</a> \u2013 " +
				     QString("%1's winning chances fell from %2% to %3%. ").arg(E(nm(r.mover))).arg((int)std::lround(r.wpBest)).arg((int)std::lround(r.wpPlayed)) + E(r.summary) + "</li>";
			}
			h += "</ul>";
		}
		// missed punishments
		QString missed;
		int cntMissed = 0;
		for (size_t i = 1; i < moves.size() && cntMissed < 3; i++)
			if (has[i] && has[i - 1] && reviews[i].mover != reviews[i - 1].mover && reviews[i - 1].drop >= 10 && reviews[i].drop >= 10 && !reviews[i].bestSan.empty()) {
				missed += "<li>After <a href='ply:" + QString::number(i - 1) + "' style='color:#4aa3ff'>" + E(moveLabel(reviews[i - 1])) + "</a>, " + E(nm(reviews[i].mover)) + " played " + E(reviews[i].san) +
				          " instead of <b>" + E(reviews[i].bestSan) + "</b> and let the chance go.</li>";
				cntMissed++;
			}
		if (!missed.isEmpty()) h += "<p><b>Missed chances</b> (your opponent erred and the punishment was not found)</p><ul>" + missed + "</ul>";
		return h;
	}

	QString summaryHtml() {
		int done = 0;
		for (auto c : has) done += c;
		if (!done) return "<p>No analysed moves yet \u2013 press <b>Review game</b>.</p>";
		QString h = storyHtml() + "<h3>Accuracy &amp; patterns</h3>";
		for (int c = 0; c < 2; c++) {
			std::map<std::string, int> cnt;
			double acc = 0, cpl = 0;
			int n = 0;
			double phA[3] = {0, 0, 0};
			int phN[3] = {0, 0, 0};
			std::vector<int> bad;
			std::map<std::string, int> th;
			for (size_t i = 0; i < moves.size(); i++) {
				if (!has[i] || reviews[i].mover != c) continue;
				auto &r = reviews[i];
				cnt[r.cls]++;
				acc += r.accuracy();
				cpl += r.cpLoss;
				n++;
				int ph = phaseOf(r.before);
				phA[ph] += r.accuracy();
				phN[ph]++;
				if (r.drop >= 10) bad.push_back((int)i);
				if (r.drop >= 5 && !r.theme.empty()) th[r.theme]++;
			}
			if (!n) continue;
			std::string who = tags.count(c == WHITE ? "White" : "Black") ? tags[c == WHITE ? "White" : "Black"] : colorName(c);
			h += "<p><b>" + Q(colorName(c)).toHtmlEscaped() + "</b> (" + Q(who).toHtmlEscaped() + ") \u2013 accuracy <b>" + QString::number(acc / n, 'f', 1) + "%</b>, avg. centipawn loss " +
			     QString::number((int)(cpl / n)) + "<br>";
			h += "<span style='color:#1bb3c9'>" + QString::number(cnt["Brilliant"]) + " brilliant</span> \u2022 <span style='color:#5c9bf5'>" + QString::number(cnt["Great"]) + " great</span> \u2022 <span style='color:#8cc152'>" + QString::number(cnt["Best"] + cnt["Excellent"]) + " best/excellent</span> \u2022 " + QString::number(cnt["Book"]) + " book \u2022 " + QString::number(cnt["Good"]) + " good \u2022 <span style='color:#e6b800'>" +
			     QString::number(cnt["Inaccuracy"]) + (cnt["Inaccuracy"] == 1 ? " inaccuracy" : " inaccuracies") + "</span> \u2022 <span style='color:#ef8a17'>" + QString::number(cnt["Mistake"]) + (cnt["Mistake"] == 1 ? " mistake" : " mistakes") + "</span> \u2022 <span style='color:#e0443a'>" +
			     QString::number(cnt["Blunder"]) + (cnt["Blunder"] == 1 ? " blunder" : " blunders") + "</span><br>";
			static const char *pn[] = {"Opening", "Middlegame", "Endgame"};
			QStringList ps;
			for (int i = 0; i < 3; i++) if (phN[i]) ps << QString("%1 %2%").arg(pn[i]).arg((int)(phA[i] / phN[i]));
			h += "<span style='color:#aaa'>" + ps.join(" \u2022 ") + "</span></p>";
			if (!bad.empty()) {
				std::sort(bad.begin(), bad.end(), [&](int a, int b) { return reviews[a].drop > reviews[b].drop; });
				h += "<p>Critical moments: ";
				for (size_t i = 0; i < bad.size() && i < 4; i++)
					h += "<a href='ply:" + QString::number(bad[i]) + "' style='color:" + clsCol(reviews[bad[i]].cls).name() + "'>" + Q(moveLabel(reviews[bad[i]])).toHtmlEscaped() + "</a>" + (i + 1 < std::min<size_t>(bad.size(), 4) ? ", " : "");
				h += "</p>";
			}
			std::vector<std::pair<int, std::string>> ord;
			for (auto &kv : th) ord.push_back({kv.second, kv.first});
			std::sort(ord.rbegin(), ord.rend());
			if (!ord.empty()) {
				h += "<p><b>What to work on</b></p><ul>";
				for (size_t i = 0; i < ord.size() && i < 3; i++) {
					std::string a = themeAdvice(ord[i].second);
					if (!a.empty()) h += "<li>" + Q(a).toHtmlEscaped() + " <span style='color:#888'>(" + QString::number(ord[i].first) + "\u00D7)</span></li>";
				}
				h += "</ul><p><b>Training plan for " + Q(colorName(c)).toHtmlEscaped() + "</b></p><ul>";
				for (size_t i = 0; i < ord.size() && i < 2; i++)
					for (auto &d : themeDrill(ord[i].second)) h += "<li>" + E(d) + "</li>";
				h += "</ul>";
			} else h += "<p style='color:#8cc152'>Clean game \u2013 no significant errors. Nice!</p>";
		}
		h += "<h3>Next steps</h3><ul><li><a href='retry:0' style='color:#4aa3ff'>\u25B6 Retry your mistakes from this game as puzzles</a></li>";
		for (auto &r : prog.recommendations()) {
			QString link;
			if (r.action == "lesson") link = " <a href='lesson:" + Q(r.arg) + "' style='color:#4aa3ff'>Open lesson \u25B6</a>";
			if (r.action == "puzzles") link = " <a href='puzzles:" + Q(r.arg) + "' style='color:#4aa3ff'>Start puzzles \u25B6</a>";
			h += "<li><b>" + E(r.title) + "</b> \u2013 " + E(r.detail) + link + "</li>";
		}
		h += "</ul>";
		return h;
	}

	// ------------------------------------------------------------- files
	void loadPgnFile() {
		QString f = QFileDialog::getOpenFileName(this, "Open PGN", QString(), "PGN files (*.pgn);;All files (*)");
		if (f.isEmpty()) return;
		QFile file(f);
		if (!file.open(QIODevice::ReadOnly)) return;
		QString text = QString::fromUtf8(file.readAll());
		QMessageBox box(this);
		box.setWindowTitle("Which side did you play?");
		box.setText("Which side did you play in this game?\n\nThe coach will then speak to you directly, and only your own games count toward your weaknesses and progress.");
		auto *w = box.addButton("I played White", QMessageBox::AcceptRole);
		auto *b = box.addButton("I played Black", QMessageBox::AcceptRole);
		box.addButton("Neither (just analyse)", QMessageBox::RejectRole);
		box.exec();
		loadPgnText(text, box.clickedButton() == w ? WHITE : (box.clickedButton() == b ? BLACK : -1));
	}
	void loadFen() {
		bool ok;
		QString f = QInputDialog::getText(this, "Load FEN", "FEN:", QLineEdit::Normal, "", &ok);
		if (!ok || f.trimmed().isEmpty()) return;
		Position p;
		if (!p.setFen(S(f.trimmed()))) { QMessageBox::warning(this, "FEN", "Invalid FEN."); return; }
		resetState(Free, WHITE, p);
		tags["FEN"] = S(f.trimmed());
		refresh();
		analyzePosition();
	}
	void savePgn(bool annotated) {
		QString f = QFileDialog::getSaveFileName(this, "Save PGN", annotated ? "annotated.pgn" : "game.pgn", "PGN files (*.pgn)");
		if (f.isEmpty()) return;
		Game g;
		g.tags = tags;
		g.start = start;
		g.moves = moves;
		g.result = result;
		bool all = !moves.empty();
		for (auto c : has) if (!c) all = false;
		if (annotated && !all) { QMessageBox::information(this, "Annotated PGN", "Run 'Review game' first so every move is analysed."); return; }
		if (annotated) writeAnnotatedPgn(S(f), g, reviews);
		else {
			std::ofstream o(S(f));
			auto tg = tags;
			tg["Result"] = result;
			for (auto k : {"Event", "Site", "Date", "Round", "White", "Black", "Result"}) o << "[" << k << " \"" << (tg.count(k) ? tg[k] : std::string("?")) << "\"]\n";
			o << "\n";
			Position p = start;
			for (auto &m : moves) { o << (p.stm == WHITE ? std::to_string(p.full) + ". " : "") << p.san(m) << " "; p = p.after(m); }
			o << result << "\n";
		}
	}
};

int main(int argc, char **argv) {
	QApplication app(argc, argv);
	app.setApplicationName("chesscoach");
	app.setStyle("Fusion");
	QPalette pal;
	pal.setColor(QPalette::Window, QColor("#2b2a28"));
	pal.setColor(QPalette::WindowText, QColor("#e6e6e6"));
	pal.setColor(QPalette::Base, QColor("#262421"));
	pal.setColor(QPalette::AlternateBase, QColor("#2f2d2a"));
	pal.setColor(QPalette::Text, QColor("#e6e6e6"));
	pal.setColor(QPalette::Button, QColor("#3d3b37"));
	pal.setColor(QPalette::ButtonText, QColor("#e6e6e6"));
	pal.setColor(QPalette::Highlight, QColor("#2d5a8a"));
	pal.setColor(QPalette::HighlightedText, Qt::white);
	pal.setColor(QPalette::ToolTipBase, QColor("#3d3b37"));
	pal.setColor(QPalette::ToolTipText, QColor("#e6e6e6"));
	app.setPalette(pal);

	QString engine, shot, pgn, selftest;
	QStringList args = app.arguments();
	for (int i = 1; i < args.size(); i++) {
		if (args[i] == "--engine" && i + 1 < args.size()) engine = args[++i];
		else if (args[i] == "--shot" && i + 1 < args.size()) shot = args[++i];
		else if (args[i] == "--pgn" && i + 1 < args.size()) pgn = args[++i];
		else if (args[i] == "--selftest" && i + 1 < args.size()) selftest = args[++i];
	}
	MainWindow w(engine);
	w.show();

	auto waitFor = [&](std::function<bool()> cond, int ms) {
		QElapsedTimer t;
		t.start();
		while (!cond() && t.elapsed() < ms) { QCoreApplication::processEvents(QEventLoop::AllEvents, 50); QThread::msleep(20); }
	};
	auto save = [&](const QString &path) {
		QCoreApplication::processEvents();
		w.grab().save(path);
	};
	if (!pgn.isEmpty() && !shot.isEmpty()) { // headless review + screenshot
		waitFor([&] { return w.engineReady(); }, 10000);
		QFile f(pgn);
		f.open(QIODevice::ReadOnly);
		w.loadPgnText(QString::fromUtf8(f.readAll()));
		waitFor([&] { return !w.busy(); }, 120000);
		QThread::msleep(300);
		QCoreApplication::processEvents();
		if (args.contains("--summary")) { w.resize(1240, 1700); QCoreApplication::processEvents(); QThread::msleep(200); }
		else w.gotoPly(w.firstBadMove());
		save(shot);
		return 0;
	}
	if (selftest == "tabs" && !shot.isEmpty()) {
		waitFor([&] { return w.engineReady(); }, 10000);
		w.resize(1300, 820);
		w.learn()->openLesson("b8-forks");
		w.tabWidget()->setCurrentIndex(1);
		QCoreApplication::processEvents();
		save(shot + "_learn.png");
		w.train()->startTheme("fork", 3);
		w.tabWidget()->setCurrentIndex(2);
		QCoreApplication::processEvents();
		save(shot + "_train.png");
		w.quiz()->begin("mixed", 5);
		w.tabWidget()->setCurrentIndex(3);
		QCoreApplication::processEvents();
		save(shot + "_quiz.png");
		w.tabWidget()->setCurrentIndex(4);
		w.askTab()->ask("What should I play here?");
		waitFor([&] { return false; }, 6000);
		w.askTab()->ask("What is a pin?");
		w.askTab()->ask("Is e4 a good move?");
		waitFor([&] { return false; }, 6000);
		save(shot + "_ask.png");
		w.progressTab()->refresh();
		w.tabWidget()->setCurrentIndex(5);
		QCoreApplication::processEvents();
		save(shot + "_progress.png");
		return 0;
	}
	if (selftest == "train" && !shot.isEmpty()) {
		waitFor([&] { return w.engineReady(); }, 10000);
		w.tabWidget()->setCurrentIndex(2);
		w.train()->startTheme("mateIn1", 2);
		w.train()->selfTestWrong();
		QCoreApplication::processEvents();
		save(shot + "_wrong.png");
		w.train()->selfTestSolve();
		waitFor([&] { return false; }, 800);
		bool ok = w.train()->selfTestSolved();
		save(shot + "_solved.png");
		fprintf(stderr, "puzzle solved by handler: %s\n", ok ? "yes" : "NO");
		return ok ? 0 : 1;
	}
	if (selftest == "play" && !shot.isEmpty()) {
		waitFor([&] { return w.engineReady(); }, 10000);
		w.forceNewGame(WHITE);
		w.selfPlay("e4");
		waitFor([&] { return w.moveCount() >= 2; }, 20000);
		w.selfPlay("Qh5");
		waitFor([&] { return w.hasReviewAt(2); }, 60000);
		QThread::msleep(300);
		save(shot);
		return 0;
	}
	return app.exec();
}
