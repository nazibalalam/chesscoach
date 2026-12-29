// teach.hpp - teaching layer: move-by-move walkthroughs, your-move-vs-best comparison and concept notes.
// Everything stated here is computed from the board (rules, SEE, features); nothing is guessed.
#pragma once
#include <map>
#include <string>
#include <vector>

#include "knowledge.hpp"
#include "tactics.hpp"

namespace ch {

// One sentence per ply of an engine line, saying what each move actually does.
inline std::vector<std::string> walkLine(const Position &start, const std::vector<Move> &seq, size_t plies) {
	std::vector<std::string> out;
	Position p = start;
	int lastCapture = -1;
	for (size_t i = 0; i < seq.size() && i < plies; i++) {
		const Move &m = seq[i];
		std::string num = std::to_string(p.full) + (p.stm == WHITE ? ". " : "... ");
		auto d = describeMove(p, m, lastCapture);
		if (d.size() > 2) d.resize(2);
		if (d.empty()) {
			Position a = p.after(m);
			if (features(a, p.stm).develop > features(p, p.stm).develop) d.push_back("brings another piece into play");
			else d.push_back(std::string("makes a quiet move with the ") + pieceName(typeOf(p.b[m.from])) + " to " + sqName(m.to));
		}
		out.push_back(num + p.san(m) + " - " + colorName(p.stm) + " " + joinAnd(d) + ".");
		lastCapture = capturedType(p, m) ? m.to : -1;
		p = p.after(m);
	}
	if (!seq.empty() && !out.empty()) {
		int change = settledDiff(p, start.stm) - matDiff(start, start.stm);
		if (p.legal().empty() && p.inCheck()) out.push_back("The line ends in checkmate.");
		else if (change > 0) out.push_back("Net result: " + colorName(start.stm) + " gains " + matWords(change) + ".");
		else if (change < 0) out.push_back("Net result: " + colorName(start.stm) + " loses " + matWords(-change) + ".");
		else out.push_back("Net result: material stays balanced, so the difference is about piece placement and safety.");
	}
	return out;
}

struct CompareRow {
	std::string label, played, best;
	int verdict = 0; // +1 the best move is better on this point, -1 the played move is, 0 equal
};

inline std::vector<CompareRow> compareMoves(const Position &P, const Move &played, const Move &best) {
	std::vector<CompareRow> r;
	int c = P.stm;
	Feat a = features(P.after(played), c), b = features(P.after(best), c);
	auto row = [&](const char *label, int x, int y, bool lowerIsBetter = false) {
		if (x == y) return;
		bool bestBetter = lowerIsBetter ? y < x : y > x;
		r.push_back({label, std::to_string(x), std::to_string(y), bestBetter ? 1 : -1});
	};
	row("Possible moves for your pieces", a.mobility, b.mobility);
	row("Knights and bishops developed", a.develop, b.develop);
	row("Control of the centre", a.center, b.center);
	row("Pawns shielding your king", a.shield, b.shield);
	row("Enemy pressure near your king", a.kingAtk, b.kingAtk, true);
	row("Doubled pawns", a.doubled, b.doubled, true);
	row("Isolated pawns", a.isolated, b.isolated, true);
	return r;
}

// The underlying chess idea, explained from scratch.
struct Concept {
	std::string name, idea, spot, habit;
};

inline Concept conceptFor(const std::string &theme) {
	static const std::map<std::string, Concept> C = {
	    {"hung_piece", {"Loose pieces", "A piece is loose when it has fewer defenders than attackers. Loose pieces are what most tactics feed on, even when nothing can take them yet.", "After choosing a move, look at each of your pieces and count who attacks it and who protects it.", "Touch nothing until you have checked your destination square and the square you are leaving."}},
	    {"ignored_threat", {"Reading the opponent's move", "Every move changes something: it attacks a new square, opens a line or abandons a defence. Your plan can wait until you know which.", "Ask what the piece that just moved now attacks, and what was uncovered behind it.", "Name the threat in words before you start thinking about your own move."}},
	    {"allowed_tactic", {"Forcing replies", "A tactic works because the reply is forced. If your opponent has a check, a capture or a double threat, you do not get to choose what happens next.", "Picture the board after your move, then list your opponent's checks, captures and threats.", "Finish every calculation on the opponent's move, never on yours."}},
	    {"missed_tactic", {"Forcing moves first", "Checks, captures and threats limit the replies, so they can be calculated far more reliably than quiet moves.", "Look for undefended enemy pieces, a king short of squares, and two targets on one line or a knight's jump apart.", "List every check and capture, even the ones that look silly, before settling on a quiet move."}},
	    {"missed_mate", {"Finishing the king", "Mate needs every escape square covered. Count those squares first; each one needs an attacker or a friendly blocker.", "When the enemy king has two or fewer free squares, start calculating checks.", "When you see a check, ask where the king goes afterwards and what covers that square."}},
	    {"allowed_mate", {"King safety", "A king is safe while it has defenders, an intact pawn shield and an escape square. Each pawn or defender you move away can remove one of these.", "Check which enemy pieces already point towards your king and which squares near it only the king defends.", "Before using a defender elsewhere, ask what it was stopping."}},
	    {"bad_trade", {"Counting an exchange", "Captures on one square come in a sequence. What matters is the total at the end, and each side may stop as soon as continuing would cost it.", "Line up attackers and defenders from cheapest to most valuable, then add up what each side gets.", "Count the whole sequence before making the first capture."}},
	    {"king_safety", {"A sheltered king", "The pawns in front of a castled king keep enemy pieces out. A pawn that advances can never come back.", "Look for open files, weakened squares and enemy pieces drifting toward your king.", "Castle early and move the shield pawns only for a concrete reason."}},
	    {"opening", {"Opening principles", "In the opening, time matters most: pieces in the centre and a castled king give you options that pawn grabs and repeated moves do not.", "Count developed pieces on each side; if you are behind, develop before attacking.", "Ask of every move: does it develop, fight for the centre, or protect my king?"}},
	    {"endgame", {"Active pieces in the endgame", "With little material left, the king becomes a strong piece and a passed pawn can decide the game.", "Find the passed pawns, then ask which king or rook reaches them first.", "Bring the king toward the centre as soon as the queens are gone."}},
	    {"positional", {"Improving your position", "When there is no tactic, the better move usually gives your pieces more squares, leaves fewer weak pawns or takes a good square from the opponent.", "Find your least active piece and the opponent's most active one.", "Each quiet move should improve something you can name."}},
	    {"conversion", {"Converting an advantage", "A material lead grows as pieces come off, while counterplay shrinks. Calm moves beat flashy ones.", "Ask what the opponent's last source of activity is.", "Trade pieces rather than pawns, and remove counterplay before pushing on."}}
	};
	auto it = C.find(theme);
	return it == C.end() ? C.at("positional") : it->second;
}

} // namespace ch
