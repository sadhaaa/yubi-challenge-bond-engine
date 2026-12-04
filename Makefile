HOST_PORT ?= 8080
CONTAINER_NAME ?= bond-engine-smoke
IMAGE_NAME ?= bond-engine:1.0.0
MAVEN ?= mvn

.PHONY: run test

run:
	powershell -NoProfile -ExecutionPolicy Bypass -File scripts/make-run.ps1 -HostPort "$(HOST_PORT)" -ContainerName "$(CONTAINER_NAME)" -ImageName "$(IMAGE_NAME)"

test:
	$(MAVEN) clean test
