// coach_terminal.hpp - ANSI terminal rendering helpers (unused by headless Android builds).
#pragma once
#include <iostream>
#include "../engine/board.hpp"

namespace ch {

// ------------------------------------------------------------------ UI (terminal)
namespace ui {
inline bool color = true, ascii = false;
inline std::string paint(const std::string &code, const std::string &s) { return color ? "\033[" + code + "m" + s + "\033[0m" : s; }
inline std::string bold(const std::string &s) { return paint("1", s); }
inline std::string dim(const std::string &s) { return paint("2", s); }
inline std::string red(const std::string &s) { return paint("1;31", s); }
inline std::string green(const std::string &s) { return paint("1;32", s); }
inline std::string yellow(const std::string &s) { return paint("1;33", s); }
inline std::string blue(const std::string &s) { return paint("1;34", s); }
inline std::string cyan(const std::string &s) { return paint("1;36", s); }
inline std::string magenta(const std::string &s) { return paint("1;35", s); }
} // namespace ui

inline void printBoard(const Position &p, bool whiteBottom = true, Move last = Move{}) {
	static const char *G[] = {" ", "\u265F", "\u265E", "\u265D", "\u265C", "\u265B", "\u265A"};
	bool asc = ui::ascii || !ui::color;
	std::cout << "\n";
	for (int i = 0; i < 8; i++) {
		int r = whiteBottom ? 7 - i : i;
		std::cout << " " << ui::dim(std::to_string(r + 1)) << " ";
		for (int j = 0; j < 8; j++) {
			int f = whiteBottom ? j : 7 - j, s = mk(f, r), pc = p.b[s];
			bool light = ((f + r) & 1) == 1;
			bool hl = !last.null() && (s == last.from || s == last.to);
			std::string cell = "   ";
			if (pc) {
				std::string g;
				if (asc) {
					char c = pieceLetter(typeOf(pc));
					g = std::string(1, pc > 0 ? c : (char)std::tolower(c));
				} else g = std::string(G[typeOf(pc)]) + "\xEF\xB8\x8E";
				cell = " " + g + " ";
			} else if (!ui::color) cell = " . ";
			if (ui::color) {
				std::string bg = hl ? (light ? "185" : "107") : (light ? "144" : "65");
				std::string fg = pc > 0 ? "1;38;5;231" : "38;5;16";
				std::cout << "\033[48;5;" << bg << ";" << fg << "m" << cell << "\033[0m";
			} else std::cout << cell;
		}
		std::cout << "\n";
	}
	std::cout << "    ";
	for (int j = 0; j < 8; j++) std::cout << " " << ui::dim(std::string(1, char('a' + (whiteBottom ? j : 7 - j)))) << " ";
	std::cout << "\n\n";
}


} // namespace ch
