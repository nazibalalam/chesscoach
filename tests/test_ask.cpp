#include "../ask.hpp"
using namespace ch;
int fails = 0;
static const char *nm(Intent i){ switch(i){case Intent::Help:return "Help";case Intent::WhyMove:return "WhyMove";case Intent::BestMove:return "BestMove";case Intent::Threats:return "Threats";case Intent::Evaluate:return "Evaluate";case Intent::Candidate:return "Candidate";case Intent::Plan:return "Plan";case Intent::Tactics:return "Tactics";case Intent::Define:return "Define";case Intent::Concept:return "Concept";case Intent::Opening:return "Opening";case Intent::Weaknesses:return "Weaknesses";case Intent::Teach:return "Teach";case Intent::Puzzle:return "Puzzle";case Intent::Think:return "Think";case Intent::Alternatives:return "Alternatives";default:return "Unknown";} }
int main() {
	Position start;
	Position mid; mid.setFen("r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 3 3");
	struct C { const char *q; Intent want; const Position *pos; };
	C cs[] = {
	 {"help", Intent::Help, &start}, {"what can you do?", Intent::Help, &start},
	 {"Why was my last move a mistake?", Intent::WhyMove, &mid}, {"why is that bad", Intent::WhyMove, &mid}, {"what's wrong with Nf6", Intent::WhyMove, &mid},
	 {"why was it a blunder?", Intent::WhyMove, &mid}, {"explain my last move", Intent::WhyMove, &mid},
	 {"What should I play here?", Intent::BestMove, &mid}, {"best move?", Intent::BestMove, &mid}, {"give me a hint", Intent::BestMove, &mid},
	 {"What is my opponent threatening?", Intent::Threats, &mid}, {"any threats?", Intent::Threats, &mid},
	 {"who is better?", Intent::Evaluate, &mid}, {"am I winning", Intent::Evaluate, &mid}, {"explain this position", Intent::Evaluate, &mid},
	 {"Is Nf6 a good move?", Intent::Candidate, &mid}, {"what about Bc5?", Intent::Candidate, &mid}, {"can I play d5", Intent::Candidate, &mid},
	 {"what's the plan?", Intent::Plan, &mid}, {"what is my strategy here", Intent::Plan, &mid},
	 {"is anything hanging?", Intent::Tactics, &mid}, {"any tactics here?", Intent::Tactics, &mid},
	 {"what is a fork?", Intent::Define, &mid}, {"what is zugzwang", Intent::Define, &mid}, {"define skewer", Intent::Define, &mid}, {"what does overloaded mean", Intent::Define, &mid},
	 {"what opening is this?", Intent::Opening, &mid}, {"opening principles", Intent::Concept, &mid},
	 {"what should I work on?", Intent::Weaknesses, &mid}, {"how can I improve", Intent::Weaknesses, &mid},
	 {"teach me about pins", Intent::Teach, &mid}, {"I want to learn endgames", Intent::Teach, &mid},
	 {"give me a fork puzzle", Intent::Puzzle, &mid}, {"quiz me", Intent::Puzzle, &mid},
	 {"how do I think during a game?", Intent::Concept, &mid}, {"how do I stop blundering", Intent::Concept, &mid},
	 {"what else could I have played?", Intent::Alternatives, &mid}, {"show me alternatives", Intent::Alternatives, &mid},
	 {"endgame principles", Intent::Concept, &mid}, {"what is castling", Intent::Concept, &mid},
	 {"blorp", Intent::Unknown, &mid}, {"a b c", Intent::Unknown, &mid}, {"what is the weather", Intent::Unknown, &mid},
	};
	for (auto &c : cs) {
		auto r = parseQuestion(c.q, *c.pos);
		if (r.intent != c.want) { std::cout << "FAIL \"" << c.q << "\" -> " << nm(r.intent) << " expected " << nm(c.want) << "\n"; fails++; }
	}
	// move extraction
	{ auto r = parseQuestion("Is Nf6 a good move?", mid); if (!r.hasMove || r.moveText != "Nf6") { std::cout << "FAIL move extract Nf6\n"; fails++; } }
	{ auto r = parseQuestion("what about a the he she", mid); if (r.hasMove) { std::cout << "FAIL spurious move\n"; fails++; } }
	{ auto r = parseQuestion("should i castle O-O", start); (void)r; }
	{ auto r = parseQuestion("is e2e4 ok", start); if (!r.hasMove) { std::cout << "FAIL coordinate move\n"; fails++; } }
	// static answers are non-empty and sensible
	AskCtx ctx; ctx.pos = mid;
	for (auto q : {"help", "what is a fork", "opening principles", "teach me about pins", "give me a fork puzzle", "what should I work on", "what opening is this", "is anything hanging", "what is my opponent threatening", "how do I think"}) {
		auto r = parseQuestion(q, mid); auto a = answerStatic(r, ctx);
		if (a.html.empty()) { std::cout << "FAIL empty answer for " << q << "\n"; fails++; }
	}
	{ // threats and scan work on a real tactical position (scholar's mate threat)
		Position p; p.setFen("r1bqkbnr/pppp1ppp/2n5/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR b KQkq - 3 3");
		AskCtx c2; c2.pos = p; auto a = answerStatic(parseQuestion("what is my opponent threatening", p), c2);
		if (a.html.find("Qxf7#") == std::string::npos) { std::cout << "FAIL threat answer lacks Qxf7#: " << a.html << "\n"; fails++; }
		if (a.arrows.empty()) { std::cout << "FAIL no arrows\n"; fails++; }
	}
	{ Position p; p.setFen("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1"); auto h = tacticalScanHtml(p); if (h.find("Checkmate in one: Rd8#") == std::string::npos) { std::cout << "FAIL scan misses mate: " << h << "\n"; fails++; } }
	{ Position p; auto pl = planIdeas(p, WHITE, Level::Beginner); if (pl.empty()) { std::cout << "FAIL plan\n"; fails++; } for (auto &s : pl) std::cout << "plan: " << s << "\n"; }
	std::cout << (fails ? "ASK TESTS FAILED\n" : "ask tests ok\n");
	return fails != 0;
}
