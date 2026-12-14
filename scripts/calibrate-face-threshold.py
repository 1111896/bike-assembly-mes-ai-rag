#!/usr/bin/env python3
"""Select a conservative cosine threshold from held-out consented face pairs."""
import argparse
import csv
import json
from pathlib import Path

MIN_GENUINE = 30
MIN_IMPOSTOR = 100


def read_scores(path: Path):
    genuine, impostor = [], []
    with path.open(newline="", encoding="utf-8-sig") as source:
        for row in csv.DictReader(source):
            label = row.get("label", "").strip().lower()
            score = float(row["score"])
            if not 0 <= score <= 1:
                raise ValueError("cosine score must be between 0 and 1")
            if label == "genuine":
                genuine.append(score)
            elif label == "impostor":
                impostor.append(score)
            else:
                raise ValueError("label must be genuine or impostor")
    return genuine, impostor


def calibrate(genuine, impostor, target_far: float) -> dict:
    if len(genuine) < MIN_GENUINE or len(impostor) < MIN_IMPOSTOR:
        return {"status": "INSUFFICIENT_DATA", "calibrated": False,
                "genuineCount": len(genuine), "impostorCount": len(impostor),
                "minimumGenuine": MIN_GENUINE, "minimumImpostor": MIN_IMPOSTOR}
    thresholds = sorted({*genuine, *impostor, 1.0})
    eligible = []
    for threshold in thresholds:
        false_accepts = sum(score >= threshold for score in impostor)
        false_rejects = sum(score < threshold for score in genuine)
        far = false_accepts / len(impostor)
        if far <= target_far:
            eligible.append((false_rejects, threshold, far, false_accepts))
    if not eligible:
        return {"status": "NO_SAFE_THRESHOLD", "calibrated": False}
    false_rejects, threshold, far, false_accepts = min(eligible)
    return {"status": "CALIBRATED_CANDIDATE", "calibrated": True,
            "threshold": threshold, "targetFar": target_far, "observedFar": far,
            "observedFrr": false_rejects / len(genuine), "genuineCount": len(genuine),
            "impostorCount": len(impostor), "falseAccepts": false_accepts,
            "falseRejects": false_rejects,
            "warning": "Candidate only; review validation protocol and approve before deployment."}


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("scores_csv", type=Path)
    parser.add_argument("--target-far", type=float, default=0.001)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    if not 0 <= args.target_far < 1:
        parser.error("--target-far must be in [0, 1)")
    report = calibrate(*read_scores(args.scores_csv), args.target_far)
    serialized = json.dumps(report, ensure_ascii=False, indent=2)
    if args.output:
        args.output.write_text(serialized + "\n", encoding="utf-8")
    print(serialized)
    return 0 if report.get("calibrated") else 2


if __name__ == "__main__":
    raise SystemExit(main())
