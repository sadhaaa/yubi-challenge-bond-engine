HOST_PORT ?= 8080
CONTAINER_NAME ?= bond-engine-smoke
IMAGE_NAME ?= bond-engine:1.0.0
MAVEN ?= mvn

.PHONY: run test

run:
	sh scripts/run.sh "$(HOST_PORT)" "$(CONTAINER_NAME)" "$(IMAGE_NAME)"

test:
	$(MAVEN) clean test
