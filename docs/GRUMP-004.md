# GRUMP-004 acceptance on Pixel 10 Pro XL

Install the debug APK from the matching PR build. An Android signature mismatch can require uninstalling an earlier debug build, which erases its private data and widgets. The APK contains the CPU inference library. Model weights are installed separately.

1. Open Home and add two widgets. Before adding a model, tap each character and confirm that the other widget keeps its reaction. The offline bubble should have no publisher link.
2. Open Sources. Add a website with an advertised feed, rename it, and refresh. Check retrieval status and last successful retrieval. Try a URL without a feed and then a direct feed. Disable, remove, and restore a default source.
3. On Wi-Fi open Model. Choose Qwen2.5 1.5B, review the size and available storage, and confirm Download. Keep the app open during initial installation. Cancellation or a checksum failure should preserve the previous model. The smaller Qwen option uses the same import and verification flow.
4. Select **Home → Refresh news** with adequate battery. Review the prepared count and processing status. Tap through several stories, then tap a bubble and compare the headline, source, summary and reaction. Try both the in-app original and external browser. A failed publisher page should leave the cached article available.
5. Turn on airplane mode. Rotate each widget independently. Restart the phone and verify each selection persists. Exhaust the queue and cycle cached stories. Try compact and expanded sizes and large system font.
6. Change grumpiness, profanity and length. Preview a selected story, edit the full prompt, and restore defaults. Explicitly regenerate the cache and let a session finish. Look for invented details, recycled punchlines, or inappropriate reactions to suffering.
7. Enable charging-only inference. Unplug and refresh, then plug in and refresh again. Check that retrieval continues and new reactions appear only when eligible. Delete the installed model and verify cached bubbles still open their articles.

For performance acceptance record phone build, model, queue size, battery percentage and thermal state before and after each run. Measure cold start separately from cached taps and generation. Sample process memory during generation with `adb shell dumpsys meminfo dev.strgzr.grump`; record initial model load and processing duration separately. Host timings do not establish Pixel performance.

## Implementation review

Review caught stale bubble actions after an empty queue, repeated attempts on rejected articles, competing manual source jobs, periodic scheduling being postponed by opening Settings, and native page alignment. Fixes reset fallback links, order pending articles by prior attempts, assign per-source job IDs, keep a matching periodic job, and request 16 KB native page support. Cache trimming preserves a prepared offline set. App-side checksum and runtime initialization precede atomic model replacement.

All four default feeds returned parseable RSS during host verification. The initial defaults are Hackaday, Quanta, Ars and NASA. Other publishers can be added manually. Model downloads interrupted by process death restart from the beginning; verified installed weights remain usable. Generation validation is heuristic and cannot establish that a reaction is factually correct.

## Baseline recovery and verification

The baseline commit was `29bde5633fae32b07d7d517beba92c4907199e97`. The wrapper cache held an incomplete ZIP. The JVM had an unreachable proxy configured, and the environment’s local resolver did not resolve the distribution hosts directly. Through the authorized HTTPS proxy both official Gradle endpoints responded, TLS validation succeeded, and the complete distribution matched the wrapper’s pinned SHA-256 (`20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78`). A previously installed SDK 35 and system JRE were insufficient. A complete local JDK, checksum-verified SDK 36 and build tools, and temporary JVM proxy settings restored the original build. No baseline dependency or wrapper revision changed.

The untouched baseline locally passed debug APK assembly, seven JVM tests, lint and instrumentation APK assembly in 6m15s. Its debug signature verified. The existing hosted baseline run also passed the real Android 15 widget-host tests. [Baseline CI](https://github.com/TAM-Hiding/GRUMP/actions/runs/39903813172)

Further independent review found that source changes needed immediate widget redraws, interrupted model imports could leave large staging files, and publisher URLs and dates needed limits before crossing Android IPC. The implementation refreshes widgets after cache/source changes, cleans abandoned model staging on next app startup, and bounds article metadata. The CI model smoke test uses the default 1.5B artifact with checksum verification, real import, production generation and validation, cached persistence, and widget rendering. Its results are available in the matching PR run.
