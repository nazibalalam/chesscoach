// widgets.hpp - reusable Qt widgets: chess board, evaluation bar, evaluation graph.
// No Q_OBJECT anywhere on purpose: builds with plain g++ + pkg-config, no moc step.
#pragma once
#include <QtWidgets>
#include <functional>
#include <optional>

#include "coach.hpp"

using namespace ch;

static QString Q(const std::string &s) { return QString::fromStdString(s); }
static std::string S(const QString &s) { return s.toStdString(); }

static QColor clsCol(const std::string &c) {
	if (c == "Brilliant") return QColor("#1bb3c9");
	if (c == "Great") return QColor("#5c9bf5");
	if (c == "Best") return QColor("#6cbf3c");
	if (c == "Excellent") return QColor("#8cc152");
	if (c == "Good") return QColor("#5aa0d8");
	if (c == "Book") return QColor("#c8a46e");
	if (c == "Inaccuracy") return QColor("#e6b800");
	if (c == "Mistake") return QColor("#ef8a17");
	return QColor("#e0443a");
}
static QString E(const std::string &s) { return Q(s).toHtmlEscaped(); }
static QString clsBadge(const std::string &c) {
	if (c == "Brilliant") return "!!";
	if (c == "Great") return "!";
	if (c == "Best") return "\u2605";
	if (c == "Excellent") return "\u2713";
	if (c == "Book") return "\u2261";
	if (c == "Good") return "";
	return Q(clsSymbol(c));
}

template <class F> static void post(QObject *o, F f) { QMetaObject::invokeMethod(o, std::move(f), Qt::QueuedConnection); }

// ============================================================= board widget
struct Arrow { int from, to; QColor c; };

static QPainterPath g_glyph[7];
static double g_ext = 100;
static void buildGlyphs() {
	static bool built = false;
	if (built) return;
	built = true;
	static const ushort cps[7] = {0, 0x265F, 0x265E, 0x265D, 0x265C, 0x265B, 0x265A};
	QFont f;
	f.setFamilies({"DejaVu Sans", "Noto Sans Symbols 2", "FreeSerif", "Symbola", "Segoe UI Symbol"});
	f.setPixelSize(100);
	g_ext = 1;
	for (int t = 1; t <= 6; t++) {
		QPainterPath p;
		p.addText(0, 0, f, QString(QChar(cps[t])));
		QRectF br = p.boundingRect();
		p.translate(-br.center());
		g_glyph[t] = p;
		g_ext = std::max(g_ext, std::max(br.width(), br.height()));
	}
}

class BoardWidget : public QWidget {
  public:
	Position pos;
	Move last;
	bool flipped = false;
	std::vector<Arrow> arrows;
	int badgeSq = -1, hintSq = -1;
	std::vector<int> marks; // squares highlighted for teaching (lessons, hints)
	QString badgeText;
	QColor badgeCol;
	std::function<bool(int)> canMoveColor;
	std::function<void(Move)> onMove;

	BoardWidget() {
		setMinimumSize(360, 360);
		setMouseTracking(false);
		setSizePolicy(QSizePolicy::Expanding, QSizePolicy::Expanding);
	}
	void setPosition(const Position &p) { pos = p; sel = -1; dragging = false; targets.clear(); update(); }
	bool interactive = true;

  protected:
	int sel = -1;
	bool dragging = false;
	QPointF dragPt;
	std::vector<Move> targets;

	QRectF boardRect() const {
		qreal s = std::min(width(), height());
		return QRectF((width() - s) / 2, (height() - s) / 2, s, s);
	}
	QRectF rectOf(int sq) const {
		QRectF b = boardRect();
		qreal cs = b.width() / 8;
		int col = flipped ? 7 - fileOf(sq) : fileOf(sq), row = flipped ? rankOf(sq) : 7 - rankOf(sq);
		return QRectF(b.x() + col * cs, b.y() + row * cs, cs, cs);
	}
	int sqAt(const QPointF &p) const {
		QRectF b = boardRect();
		if (!b.contains(p)) return -1;
		qreal cs = b.width() / 8;
		int col = (int)((p.x() - b.x()) / cs), row = (int)((p.y() - b.y()) / cs);
		col = std::min(7, col); row = std::min(7, row);
		return mk(flipped ? 7 - col : col, flipped ? row : 7 - row);
	}
	bool isTarget(int sq) const { for (auto &m : targets) if (m.to == sq) return true; return false; }
	void computeTargets() {
		targets.clear();
		if (sel < 0) return;
		for (auto &m : pos.legal()) if (m.from == sel) targets.push_back(m);
	}
	void tryMove(int from, int to) {
		std::vector<Move> c;
		for (auto &m : targets) if (m.from == from && m.to == to) c.push_back(m);
		if (c.empty()) return;
		Move m = c[0];
		if (c.size() > 1) {
			QMenu menu;
			QAction *q = menu.addAction("Queen"), *r = menu.addAction("Rook"), *b = menu.addAction("Bishop"), *n = menu.addAction("Knight");
			QAction *ch_ = menu.exec(QCursor::pos());
			int pt = QUEEN;
			if (ch_ == r) pt = ROOK; else if (ch_ == b) pt = BISHOP; else if (ch_ == n) pt = KNIGHT; else (void)q;
			for (auto &x : c) if (x.promo == pt) m = x;
		}
		if (onMove) onMove(m);
	}

	void mousePressEvent(QMouseEvent *e) override {
		if (e->button() != Qt::LeftButton) return;
		int sq = sqAt(e->position());
		if (sq < 0) return;
		if (sel >= 0 && sq != sel && isTarget(sq)) {
			int f = sel;
			sel = -1;
			auto t = targets;
			targets.clear();
			targets = t;
			tryMove(f, sq);
			targets.clear();
			update();
			return;
		}
		int pc = pos.b[sq];
		if (pc && colorOf(pc) == pos.stm && canMoveColor && canMoveColor(colorOf(pc))) {
			sel = sq;
			dragging = true;
			dragPt = e->position();
			computeTargets();
		} else { sel = -1; targets.clear(); }
		update();
	}
	void mouseMoveEvent(QMouseEvent *e) override {
		if (dragging) { dragPt = e->position(); update(); }
	}
	void mouseReleaseEvent(QMouseEvent *e) override {
		if (!dragging) return;
		dragging = false;
		int sq = sqAt(e->position());
		if (sq >= 0 && sq != sel && isTarget(sq)) {
			int f = sel;
			sel = -1;
			tryMove(f, sq);
			targets.clear();
		}
		update();
	}

	void drawPiece(QPainter &p, int piece, QPointF c, qreal cs) {
		int t = typeOf(piece);
		qreal s = cs * 0.80 / g_ext;
		QTransform tr;
		tr.translate(c.x(), c.y());
		tr.scale(s, s);
		QPainterPath pp = tr.map(g_glyph[t]);
		bool white = piece > 0;
		p.setPen(QPen(white ? QColor("#1a1a1a") : QColor("#f4f4f4"), cs * (white ? 0.030 : 0.018), Qt::SolidLine, Qt::RoundCap, Qt::RoundJoin));
		p.setBrush(white ? QColor("#fdfdfd") : QColor("#262626"));
		p.drawPath(pp);
	}
	void drawArrow(QPainter &p, const Arrow &a, qreal cs) {
		QPointF A = rectOf(a.from).center(), B = rectOf(a.to).center();
		QLineF l(A, B);
		if (l.length() < 1) return;
		QPointF u = (B - A) / l.length(), n(-u.y(), u.x());
		qreal hw = cs * 0.085, head = cs * 0.34, hh = cs * 0.2;
		QPointF tip = B - u * cs * 0.10, base = tip - u * head;
		QPolygonF poly;
		poly << A + n * hw << base + n * hw << base + n * hh << tip << base - n * hh << base - n * hw << A - n * hw;
		QColor c = a.c;
		c.setAlpha(205);
		p.setPen(Qt::NoPen);
		p.setBrush(c);
		p.drawPolygon(poly);
	}

	void paintEvent(QPaintEvent *) override {
		buildGlyphs();
		QPainter p(this);
		p.setRenderHint(QPainter::Antialiasing);
		p.fillRect(rect(), palette().window());
		QRectF b = boardRect();
		qreal cs = b.width() / 8;
		int kingInCheck = pos.inCheck() ? pos.kingSq(pos.stm) : -1;
		for (int sq = 0; sq < 64; sq++) {
			QRectF r = rectOf(sq);
			bool light = ((fileOf(sq) + rankOf(sq)) & 1) == 1;
			p.fillRect(r, light ? QColor("#f0d9b5") : QColor("#b58863"));
			if (!last.null() && (sq == last.from || sq == last.to)) p.fillRect(r, QColor(155, 199, 0, 105));
			if (sq == sel) p.fillRect(r, QColor(20, 120, 60, 120));
			if (sq == hintSq) p.fillRect(r, QColor(40, 110, 220, 130));
			if (std::find(marks.begin(), marks.end(), sq) != marks.end()) p.fillRect(r, QColor(240, 190, 40, 140));
			if (sq == kingInCheck) {
				QRadialGradient g(r.center(), cs * 0.62);
				g.setColorAt(0, QColor(255, 0, 0, 230));
				g.setColorAt(0.7, QColor(220, 0, 0, 90));
				g.setColorAt(1, QColor(200, 0, 0, 0));
				p.fillRect(r, g);
			}
			QFont f = font();
			f.setPixelSize((int)(cs * 0.18));
			f.setBold(true);
			p.setFont(f);
			p.setPen(light ? QColor("#b58863") : QColor("#f0d9b5"));
			bool bottomRow = flipped ? rankOf(sq) == 7 : rankOf(sq) == 0, leftCol = flipped ? fileOf(sq) == 7 : fileOf(sq) == 0;
			if (bottomRow) p.drawText(r.adjusted(0, 0, -cs * 0.06, -cs * 0.03), Qt::AlignRight | Qt::AlignBottom, QString(QChar('a' + fileOf(sq))));
			if (leftCol) p.drawText(r.adjusted(cs * 0.05, cs * 0.03, 0, 0), Qt::AlignLeft | Qt::AlignTop, QString::number(rankOf(sq) + 1));
		}
		// legal move hints
		for (auto &m : targets) {
			QRectF r = rectOf(m.to);
			if (pos.b[m.to] || (typeOf(pos.b[m.from]) == PAWN && m.to == pos.ep)) {
				p.setPen(QPen(QColor(20, 85, 30, 140), cs * 0.09));
				p.setBrush(Qt::NoBrush);
				p.drawEllipse(r.center(), cs * 0.43, cs * 0.43);
			} else {
				p.setPen(Qt::NoPen);
				p.setBrush(QColor(20, 85, 30, 130));
				p.drawEllipse(r.center(), cs * 0.15, cs * 0.15);
			}
		}
		for (int sq = 0; sq < 64; sq++) {
			if (!pos.b[sq] || (dragging && sq == sel)) continue;
			drawPiece(p, pos.b[sq], rectOf(sq).center(), cs);
		}
		for (auto &a : arrows) drawArrow(p, a, cs);
		if (badgeSq >= 0 && !badgeText.isEmpty()) {
			QRectF r = rectOf(badgeSq);
			QPointF c(r.right() - cs * 0.17, r.top() + cs * 0.17);
			qreal rad = cs * 0.17;
			p.setPen(QPen(QColor(255, 255, 255, 230), cs * 0.02));
			p.setBrush(badgeCol);
			p.drawEllipse(c, rad, rad);
			QFont f = font();
			f.setPixelSize((int)(cs * (badgeText.size() > 1 ? 0.17 : 0.22)));
			f.setBold(true);
			p.setFont(f);
			p.setPen(Qt::white);
			p.drawText(QRectF(c.x() - rad, c.y() - rad, rad * 2, rad * 2), Qt::AlignCenter, badgeText);
		}
		if (dragging && sel >= 0) drawPiece(p, pos.b[sel], dragPt, cs * 1.15);
	}
};

// =============================================================== eval bar
class EvalBar : public QWidget {
  public:
	double wp = 50;
	QString text = "0.0";
	bool flipped = false;
	EvalBar() { setFixedWidth(30); }
	void paintEvent(QPaintEvent *) override {
		QPainter p(this);
		p.setRenderHint(QPainter::Antialiasing);
		QRectF r = rect();
		p.fillRect(r, QColor("#3b3935"));
		qreal wh = r.height() * wp / 100.0;
		QRectF white = flipped ? QRectF(0, 0, r.width(), wh) : QRectF(0, r.height() - wh, r.width(), wh);
		p.fillRect(white, QColor("#f2f2f2"));
		p.setPen(QColor("#888"));
		p.drawLine(QPointF(0, r.height() / 2), QPointF(r.width(), r.height() / 2));
		QFont f = font();
		f.setPixelSize(10);
		f.setBold(true);
		p.setFont(f);
		bool whiteBottom = !flipped;
		bool textInWhite = wp >= 50;
		bool atBottom = textInWhite ? whiteBottom : !whiteBottom;
		p.setPen(textInWhite ? QColor("#222") : QColor("#eee"));
		p.drawText(QRectF(0, atBottom ? r.height() - 20 : 2, r.width(), 18), Qt::AlignCenter, text);
	}
};

// ============================================================ eval graph
class GraphWidget : public QWidget {
  public:
	std::vector<std::optional<double>> wp; // white win%, index = position (after i plies)
	std::vector<QColor> marks;             // per position index: marker colour (alpha 0 = none)
	int cursor = 0;
	std::function<void(int)> onPick;
	GraphWidget() { setMinimumHeight(80); setMaximumHeight(110); }
	qreal xOf(int i) const { size_t n = wp.size(); return n <= 1 ? 0 : 6 + (width() - 12) * (qreal)i / (n - 1); }
	void paintEvent(QPaintEvent *) override {
		QPainter p(this);
		p.setRenderHint(QPainter::Antialiasing);
		p.fillRect(rect(), QColor("#262421"));
		qreal h = height();
		auto yOf = [&](double w) { return h - 4 - (h - 8) * w / 100.0; };
		p.setPen(QColor("#555"));
		p.drawLine(QPointF(0, h / 2), QPointF(width(), h / 2));
		if (wp.size() < 2) { p.setPen(QColor("#888")); p.drawText(rect(), Qt::AlignCenter, "Eval graph appears after a game review"); return; }
		QPolygonF poly;
		poly << QPointF(xOf(0), h - 4);
		double lastv = 50;
		for (size_t i = 0; i < wp.size(); i++) { if (wp[i]) lastv = *wp[i]; poly << QPointF(xOf((int)i), yOf(lastv)); }
		poly << QPointF(xOf((int)wp.size() - 1), h - 4);
		p.setPen(Qt::NoPen);
		p.setBrush(QColor(235, 235, 235, 200));
		p.drawPolygon(poly);
		for (size_t i = 0; i < marks.size() && i < wp.size(); i++) {
			if (marks[i].alpha() == 0 || !wp[i]) continue;
			p.setBrush(marks[i]);
			p.drawEllipse(QPointF(xOf((int)i), yOf(*wp[i])), 3.2, 3.2);
		}
		p.setPen(QPen(QColor("#4aa3ff"), 1.5));
		p.drawLine(QPointF(xOf(cursor), 0), QPointF(xOf(cursor), h));
	}
	void mousePressEvent(QMouseEvent *e) override {
		if (wp.size() < 2 || !onPick) return;
		qreal t = (e->position().x() - 6) / std::max(1, width() - 12);
		int i = (int)std::lround(t * (wp.size() - 1));
		onPick(std::max(0, std::min((int)wp.size() - 1, i)));
	}
};

