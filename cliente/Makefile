SRC_DIR = src
BIN_DIR = bin
MAIN_CLASS = Main
JVM_FLAGS = -Xmx8g

ifeq (run,$(firstword $(MAKECMDGOALS)))
  RUN_ARGS := $(wordlist 2,$(words $(MAKECMDGOALS)),$(MAKECMDGOALS))
  $(eval $(RUN_ARGS):;@:)
endif

build:
	mkdir -p $(BIN_DIR)
	javac -d $(BIN_DIR) $(SRC_DIR)/*.java

run: build
	java $(JVM_FLAGS) -cp $(BIN_DIR) $(MAIN_CLASS) $(RUN_ARGS)

clean:
	rm -rf $(BIN_DIR)/*