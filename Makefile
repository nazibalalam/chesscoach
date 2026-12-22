CXX      ?= g++
CXXFLAGS ?= -std=c++17 -O2 -Wall -Wextra
PREFIX   ?= /usr/local
QT        = $(shell pkg-config --cflags --libs Qt6Widgets)
STOCKFISH ?= $(shell command -v stockfish 2>/dev/null || echo /usr/games/stockfish)

CORE = board.hpp uci.hpp tactics.hpp book.hpp knowledge.hpp coach.hpp
LEARN = puzzles.hpp puzzles_data.hpp quiz.hpp lessons.hpp progress.hpp ask.hpp report.hpp session.hpp
GUI = gui.cpp widgets.hpp learn_tabs.hpp

all: chesscoach-gui chesscoach

chesscoach-gui: $(GUI) $(CORE) $(LEARN)
	$(CXX) $(CXXFLAGS) -Wno-unused-parameter -fPIC -o $@ gui.cpp $(QT)

chesscoach: main.cpp $(CORE) $(LEARN)
	$(CXX) $(CXXFLAGS) -o $@ main.cpp

# ---- tests: rules (perft), content, parser, session need no engine; review tests need Stockfish
tests/bin:
	mkdir -p tests/bin

test: tests/bin
	$(CXX) $(CXXFLAGS) -o tests/bin/test_rules tests/test_rules.cpp
	$(CXX) $(CXXFLAGS) -o tests/bin/test_content tests/test_content.cpp
	$(CXX) $(CXXFLAGS) -o tests/bin/test_ask tests/test_ask.cpp
	$(CXX) $(CXXFLAGS) -o tests/bin/test_session tests/test_session.cpp
	$(CXX) $(CXXFLAGS) -o tests/bin/test_review tests/test_review.cpp
	tests/bin/test_rules && tests/bin/test_content && tests/bin/test_ask && tests/bin/test_session && STOCKFISH=$(STOCKFISH) tests/bin/test_review

install: all
	install -Dm755 chesscoach-gui $(DESTDIR)$(PREFIX)/bin/chesscoach-gui
	install -Dm755 chesscoach $(DESTDIR)$(PREFIX)/bin/chesscoach
	install -Dm644 chesscoach.desktop $(DESTDIR)$(PREFIX)/share/applications/chesscoach.desktop

clean:
	rm -rf chesscoach chesscoach-gui tests/bin

.PHONY: all install clean test
