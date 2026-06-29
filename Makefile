.PHONY: test run build

test:
	./gradlew --console=plain -p . test

run:
	./gradlew --console=plain -p . run --args="$(ARGS)"

build:
	./gradlew --console=plain -p . installDist
