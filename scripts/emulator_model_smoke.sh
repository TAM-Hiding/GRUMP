#!/usr/bin/env bash
set -euo pipefail
weights="$RUNNER_TEMP/smoke.gguf"
if [[ ! -f "$weights" ]]; then exit 0; fi
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell run-as dev.strgzr.grump mkdir -p no_backup
adb exec-in 'run-as dev.strgzr.grump sh -c "cat > no_backup/grump-model.gguf"' < "$weights"
adb shell am instrument -w -r -e grumpModelSmoke true -e class dev.strgzr.grump.ModelSmokeTest dev.strgzr.grump.test/androidx.test.runner.AndroidJUnitRunner | tee "$RUNNER_TEMP/grump-smoke.log"
grep -Fq 'OK (1 test)' "$RUNNER_TEMP/grump-smoke.log"
adb logcat -d -s GrumpModelTest:I
