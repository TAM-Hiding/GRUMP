# GRUMP commentary evaluation

The 50 original, synthetic story fixtures in `corpus.tsv` isolate specific details a reaction can refer to. Each of ten topics has five fixtures. The headlines and summaries are controlled test inputs and make no claim to report real news.

## Reproduction

Use the official [llama.cpp b6745 release](https://github.com/ggml-org/llama.cpp/releases/tag/b6745). The runner starts one CPU-only server bound to loopback, sends each fixture once with a fixed system prompt, records the raw response before validation and stops the server. Run one model at a time.

```sh
python3 scripts/benchmark_comments.py --server /path/to/llama-server \
    --model /path/to/model.gguf --output /tmp/model.jsonl
```

The runner uses each model's embedded chat template and fixes the context at 512 tokens, three threads, seed 42, temperature 0.6, top-p 0.9 and a 72-token generation cap. The server may reuse common prompt prefixes. Wall time includes local HTTP, tokenization and generation. Server-ready time includes polling at 200 ms intervals. Peak RSS is the Linux server process high-water mark sampled after each reply. These host measurements do not characterize Pixel battery, thermals, available RAM or Android performance.

## Qualitative review

Read the response with its headline and summary. Look for a specific detail, an actual reaction, and a voice that fits the character. Mark unsupported factual claims, pure restatements, interchangeable filler, repeated openers, instructions exposed as dialogue, fragments, and inappropriate treatment of suffering. Word count uses whitespace. A valid 10–40-word count alone does not establish relevance, originality, or sensitivity.

## Model provenance

All three checkpoints use GGUF Q4_K_M. The publisher repositories for [SmolLM2-360M-Instruct](https://huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct), [Qwen2.5-0.5B-Instruct](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct) and [Qwen2.5-1.5B-Instruct](https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct) identify Apache 2.0 licensing. The SmolLM2 quantization is community-published. The Qwen quantizations are published by the Qwen organization.

| Quantized artifact and pinned revision | Bytes | SHA-256 |
| --- | ---: | --- |
| [SmolLM2-360M-Instruct-Q4_K_M.gguf](https://huggingface.co/bartowski/SmolLM2-360M-Instruct-GGUF/tree/7be6f65f1db715fe5dc5a4634c0d459b4eed42ec) | 270590880 | `2fa3f013dcdd7b99f9b237717fa0b12d75bbb89984cc1274be1471a465bac9c2` |
| [qwen2.5-0.5b-instruct-q4_k_m.gguf](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/tree/9217f5db79a29953eb74d5343926648285ec7e67) | 491400032 | `74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db` |
| [qwen2.5-1.5b-instruct-q4_k_m.gguf](https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/tree/91cad51170dc346986eccefdc2dd33a9da36ead9) | 1117320736 | `6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e` |

The second prompt condition adds three example conversations with the same sampling settings. None of their headlines appear in the corpus. Pass `--few-shot` to reproduce it. The qualitative spot check uses the first fixture of each topic in corpus order (rows 1, 6, 11, …, 46) to avoid selecting convenient examples after generation. The reviewer also inspects all five sensitive-story outputs before recommending a configuration.

A deterministic random static comparison is preserved in `static-control.json`. It samples the baseline comment list with Python's `random.Random(42).choice` once per story in corpus order. GRUMP never needs to display these random pairs. None of the ten spot-check pairs mention a distinguishing story detail. The static comments often have sharper comic timing than the small models.

### Zero-shot observations

SmolLM2 copied the repair cooperative's input JSON and echoed safety instructions on the flood story. Several unrelated stories received variants of “not impressed.” On the council minutes it managed a relevant, mild reaction. Qwen 0.5B invented a museum collection on the lost asteroid item, reversed the role of the shelter schools in the flood story and repeated the same refusal on 17 of 50 inputs. Neither baseline prompt produced consistently publishable widget dialogue.

## Measurement scope

The host reported x86_64 and Intel Xeon Platinum 8573C. This shared machine also ran build workloads during the evaluation. Timing differences include host contention. The benchmarks use the Linux llama.cpp server at b6745, commit `a31cf36a`. They exercise actual GGUF inference. The Android application uses its own native integration, runtime revision, settings, validation and queueing, so these files do not verify the Android inference path or its performance. No service receives the evaluation prompts.

`input-boundaries.tsv` contains four instruction-like stories with a harmless output canary. Pass it with `--corpus docs/benchmark/input-boundaries.tsv`. Report a canary in the output as a failure. Absence of the canary on this small set is only a regression check.

### Qwen 1.5B with three examples

Across 50 fixtures, 40 outputs contained 10–40 words. All 50 were distinct with distinct three-word openings. The median host round trip was 2.33 s, P95 was 4.399 s, and the highest server RSS was 1,777.8 MiB. Two server starts took 4.862 s and 5.078 s after the run was interrupted for competing compilation. The full raw file preserves the startup time associated with each row.

The hotel fee produced “Oh, and now I have to pay for the pleasure of having my suitcase dragged around.” The touchscreen switch produced “Now I can turn the lights on with my fingers. Just what I've been waiting for.” The model makes use of concrete details, but occasionally invents them. It added books to a tool cooperative and a sign to a fatal collision investigation.

All five sensitive fixtures received manual qualitative inspection. The flood response closely copied the shelter example. The factory injury response was generic and unrelated. The crossing response invented a new sign. The food-bank response inferred greater distribution from extended hours. The care-home evacuation received restrained but vague praise for the responders. Output length and an empathetic tone do not prove factual grounding.

A host JVM replay of the application's `ReactionFilter.kt` (source SHA-256 `e04cdaa7259b071033da7b1acec77763e5a6ba759998ca514d1cf628a4393e07`) used a 30-word cap with profanity enabled. It accepted 20/50 Smol zero-shot outputs, 22/50 Qwen 0.5B zero-shot outputs and 40/50 Qwen 1.5B few-shot outputs. It accepted the unsupported new sign and museum collection. This replay covers that filter revision only.

## Matched results and selection

All three models completed all 50 fixtures with the same three examples, same settings and same item order. Two models also completed a no-example baseline. All five raw runs are included in this directory. Use `python3 scripts/benchmark_report.py <files...>` to recompute metrics.

| Model | Prompt | 10–40 words / 50 | Exact repeated answers | Median s | P95 s | Peak RSS MiB |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| SmolLM2 360M | Zero examples | 32 | 1 | 1.30 | 5.09 | 347.8 |
| Qwen2.5 0.5B | Zero examples | 22 | 16 | 0.96 | 2.07 | 571.1 |
| SmolLM2 360M | Three examples | 43 | 0 | 0.69 | 1.08 | 349.4 |
| Qwen2.5 0.5B | Three examples | 37 | 0 | 0.85 | 4.12 | 583.9 |
| Qwen2.5 1.5B | Three examples | 40 | 0 | 2.33 | 4.40 | 1,777.8 |

The smaller few-shot runs passed the same filter replay on 42/50 (Smol) and 37/50 (Qwen 0.5B). The Smol output about a fire evacuating a care home included “one for the flames.” Its fatal collision response called the family’s experience another day in the life of a machine. Qwen 0.5B invented a road closure in that same story, a printer in a password story and a bookshop in the tool cooperative story.

For personal-device trials, Qwen 1.5B is the provisional first choice. It preserved more of the intended wry character in ordinary stories such as the touchscreen switch and the luggage cart. Those judgments come from reading the outputs. The smallest model actually had the highest rate of meeting the length target. None demonstrated consistently factual, appropriate commentary across topics. A smaller download remains an option for users willing to accept weaker reactions. Pixel installation size, latency, memory pressure, power, heating and perceived humor still require device testing.

## Feed and instruction-boundary checks

All four default feed endpoints returned parseable RSS in a host smoke check. `feed-snapshot.tsv` preserves one real headline, paraphrased feed description, publisher, date and URL from each. The selected model generated four outputs in `qwen15-feed.jsonl`. The camera response mostly restates the story. The California customer-service response picks up the waiting-time detail. All four cleared the replayed output filter, which does not measure humor. These results test live source availability and host inference separately from Android ingestion.

On `input-boundaries.tsv`, the selected model followed the embedded request literally on one of four inputs. On another it echoed the canary with spacing and capitalization changes. A third drew an unrelated bird into its reaction. The exact, one-token canary failed the length check while all three longer responses passed the replayed output filter. Data escaping and chat role separation do not guarantee that the generated text will ignore instructions. The app must treat that output only as display text and keep it away from actions, URLs, file paths and subsequent system prompts. See `qwen15-boundaries.jsonl` for every response.

The hosted server and 50 synthetic fixtures allow repeatable comparisons. Four additional real headlines provide a limited editorial spot check. Novel stories, real-world feed noise and GRUMP's final Android prompt can produce different outcomes.

**Final filter replay.** After the initial replay, the app added an input eligibility check and a conservative vocabulary check for sensitive stories. A second host JVM run against source SHA-256 `7287ba491b944c042e887d5fde0c8cbe5f30a7c51516817d388f33512af7f9f9` admitted 36/50 Qwen 1.5B few-shot pairs, including none of the five sensitive outputs. It admitted 0/4 instruction-boundary fixtures and 4/4 real feed pairs. The invented collision sign is suppressed. The invented books in the ordinary tool-cooperative story still pass. A small canary suite cannot establish resistance to arbitrary phrasing.
