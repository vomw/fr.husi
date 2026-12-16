GOROOT = $(shell go env GOROOT)
CLIP = sh -c 'if [ -n "$$WAYLAND_DISPLAY" ]; then exec wl-copy; elif [ -n "$$DISPLAY" ]; then exec xclip -selection clipboard; else echo "No display detected"; exit 1; fi'

.PHONY: build libcore_android apk apk_debug assets icon aboutlibraries aboutlibraries_go aboutlibraries_android proto lint_android test_go generate_option

build: libcore_android assets apk

libcore_android:
	./run lib core --android

apk:
	BUILD_PLUGIN=none ./gradlew androidApp:assembleFossRelease androidApp:assemblePlayRelease

apk_debug:
	BUILD_PLUGIN=none ./gradlew androidApp:assembleFossDebug

assets:
	./run lib assets

icon:
	./run icon

aboutlibraries: aboutlibraries_go aboutlibraries_android

aboutlibraries_go:
	cd libcore && go run ./cmd/internal/licencecollect -d ../composeApp/src/commonMain/aboutlibraries/libraries -clean

aboutlibraries_android:
	./gradlew :composeApp:exportLibraryDefinitions

proto:
	./run proto

lint_android:
	BUILD_PLUGIN=none ./gradlew :composeApp:lintAndroidMain

test_go:
	cd libcore && go test -v -count=1 -tags with_quic,badlinkname -ldflags=-checklinkname=0 ./...

generate_option:
	cd ./libcore/cmd/internal/boxoption && go run . | $(CLIP)
