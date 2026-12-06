"""Print metrics for raw GRUMP benchmark JSONL files."""
import argparse
from collections import Counter
import json
import math
from pathlib import Path
import statistics


def describe(path):
    rows = [json.loads(line) for line in path.read_text().splitlines()]
    latencies = sorted(row["seconds"] for row in rows)
    openers = [" ".join(row["comment"].lower().split()[:3]) for row in rows]
    opener, occurrences = Counter(openers).most_common(1)[0]
    return [
        path.stem, len(rows), sum(10 <= row["words"] <= 40 for row in rows),
        sum(row["finish"] != "stop" for row in rows),
        len(rows) - len({row["comment"] for row in rows}),
        f"{opener} ({occurrences})", rows[0]["startup_seconds"],
        round(statistics.median(latencies), 2),
        latencies[math.ceil(0.95 * len(rows)) - 1],
        round(max(row["peak_kib"] for row in rows) / 1024, 1),
    ]


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jsonl", nargs="+", type=Path)
    args = parser.parse_args()
    print("|Run|N|10–40 words|Hit cap|Exact repeats|Most repeated opener|Ready s|Median s|P95 s|Peak MiB|")
    print("|---|---:|---:|---:|---:|---|---:|---:|---:|---:|")
    for file in args.jsonl:
        print("|" + "|".join(map(str, describe(file))) + "|")
