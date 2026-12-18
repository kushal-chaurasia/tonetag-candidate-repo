SRC := $(wildcard *.java)

.PHONY: test run

out/.stamp: $(SRC)
	mkdir -p out
	javac -d out *.java
	touch out/.stamp

test: out/.stamp
	java -cp out Tests

run: out/.stamp
	java -cp out Main $(ARGS)
