.PHONY: help doctor setup test android run ci

help:
	@echo 'make doctor   Check JDK and Android SDK'
	@echo 'make setup    Check tools and configure Gradle'
	@echo 'make test     Run shared and Android unit tests'
	@echo 'make android  Build the debug APK'
	@echo 'make run      Install and launch on a connected Android device'
	@echo 'make ci       Run tests, Android lint and debug build'

doctor setup test android run ci:
	@./scripts/dev $@
