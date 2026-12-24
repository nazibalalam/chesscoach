CXX      ?= g++
CXXFLAGS ?= -std=c++17 -O2 -Wall -Wextra
STOCKFISH ?= $(shell command -v stockfish 2>/dev/null || echo /usr/games/stockfish)

CORE  = board.hpp uci.hpp tactics.hpp book.hpp knowledge.hpp coach.hpp
LEARN = puzzles.hpp puzzles_data.hpp quiz.hpp lessons.hpp progress.hpp ask.hpp report.hpp session.hpp

# ---- tests: rules (perft), content, parser, session need no engine; review tests need Stockfish
tests/bin:
	mkdir -p tests/bin

test: tests/bin $(CORE) $(LEARN)
	$(CXX) $(CXXFLAGS) -o tests/bin/test_rules tests/test_rules.cpp
	$(CXX) $(CXXFLAGS) -o tests/bin/test_content tests/test_content.cpp
	$(CXX) $(CXXFLAGS) -o tests/bin/test_ask tests/test_ask.cpp
	$(CXX) $(CXXFLAGS) -o tests/bin/test_session tests/test_session.cpp
	tests/bin/test_rules && tests/bin/test_content && tests/bin/test_ask && tests/bin/test_session
	@if [ -x "$(STOCKFISH)" ]; then \
		$(CXX) $(CXXFLAGS) -o tests/bin/test_review tests/test_review.cpp && \
		STOCKFISH=$(STOCKFISH) tests/bin/test_review; \
	else \
		echo "Skipping test_review (Stockfish not found at $(STOCKFISH))"; \
	fi

clean:
	rm -rf tests/bin

.PHONY: clean test
