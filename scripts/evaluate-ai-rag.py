#!/usr/bin/env python3
"""Run the versioned MES RAG benchmark and write reproducible evidence.

The benchmark uses the admin-configured CLOUD LLM API. The script never prints
prompts or tokens.
"""

import json
import math
import os
import re
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path


BASE_URL = os.environ.get("MES_API_BASE_URL", "http://localhost:8080").rstrip("/")
EMBEDDING_HEALTH_URL = os.environ.get(
    "MES_EMBEDDING_HEALTH_URL", "http://localhost:8003/health"
)
TOKEN = os.environ.get("MES_API_TOKEN", "")
PROVIDER = "CLOUD"
MAX_TOKENS = max(1, min(int(os.environ.get("MES_AI_MAX_OUTPUT_TOKENS", "300")), 300))
BENCHMARK = Path(os.environ.get(
    "AI_RAG_BENCHMARK_PATH", "docs/ai-evaluation/mes-rag-v1.json"
))
REPORT = Path(os.environ.get(
    "AI_RAG_REPORT_PATH", ".cache/ai-rag/mes-rag-v1-latest.json"
))
REFUSAL = re.compile(r"未检索到|没有依据|没有找到|无法根据|资料不足|未提供", re.I)
CITATION = re.compile(r"\[来源(\d+)\]")
SOURCE_PATH = re.compile(r"^\[来源\d+\]\s+(.+?)(?:（|，chunk\s|$)")


class MesRequestError(RuntimeError):
    pass


PREFLIGHT_KEYS = (
    "modelStatus", "llmProbe", "embeddingProbe", "embeddingRuntime", "knowledgeStatus", "indexedSources", "graphHealth"
)
REQUIRED_INDEX_SOURCES = {
    "老师要求-功能对照与验收.md",
    "人脸录入与登录-运行说明.md",
    "ai-workspace-tasks.md",
}


def matches_expected_source(citation, expected_sources):
    match = SOURCE_PATH.match(citation)
    if not match:
        return False
    path = match.group(1).replace("\\", "/")
    return any(path == expected or path.endswith("/" + expected) for expected in expected_sources)


def find_expected_sources(citations, expected_sources):
    return sorted({
        expected for expected in expected_sources
        if any(matches_expected_source(citation, [expected]) for citation in citations[:5])
    })


def percentile(values, fraction):
    ordered = sorted(values)
    return ordered[max(0, math.ceil(len(ordered) * fraction) - 1)] if ordered else None


def validate_warmup(label, value, provider, expected_sources=None):
    if label == "embeddingProbe":
        if type(value) is not int or value <= 0:
            raise MesRequestError("Missing positive embedding dimension")
        return
    if label == "llmProbe":
        if not isinstance(value, str) or not value.startswith("LLM API 可用："):
            raise MesRequestError("Admin-configured LLM API connectivity test failed")
        return
    if label == "embeddingRuntime":
        if (not isinstance(value, dict) or value.get("ready") is not True
                or value.get("dimensions") != 1024
                or not isinstance(value.get("loadSeconds"), (int, float))
                or value["loadSeconds"] < 0):
            raise MesRequestError("Local embedding runtime health or load timing is unavailable")
        return
    if label == "indexedSources":
        if not isinstance(value, list):
            raise MesRequestError("Public indexed-file list is unavailable")
        indexed = {Path(item.get("name", "")).name for item in value
                   if isinstance(item, dict) and item.get("indexStatus") == "INDEXED"}
        expected = REQUIRED_INDEX_SOURCES | set(expected_sources or [])
        missing = sorted(expected - indexed)
        if missing:
            raise MesRequestError("Required benchmark sources are not indexed: " + ", ".join(missing))
        return
    if not isinstance(value, dict):
        raise MesRequestError(f"Missing {label} status")
    if label == "modelStatus":
        if not value.get("available"):
            raise MesRequestError("Embedding service is not available")
        if provider == "CLOUD" and not value.get("cloudConfigured"):
            raise MesRequestError("Admin-configured cloud LLM is not available")
    elif label == "knowledgeStatus":
        if not value.get("vectorStoreEnabled") or value.get("vectorStoreStatus") != "ENABLED":
            raise MesRequestError("PGVector is not enabled")
        if int(value.get("indexedFiles") or 0) <= 0:
            raise MesRequestError("No indexed knowledge files are available")
        if int(value.get("failedFiles") or 0) > 0:
            raise MesRequestError("Knowledge index contains failed files")
        if value.get("lastTaskStatus") in {"QUEUED", "RUNNING", "FAILED"}:
            raise MesRequestError("Latest knowledge index task is not complete")
    elif label == "graphHealth":
        if not value.get("enabled") or not value.get("neo4jReachable"):
            raise MesRequestError("Neo4j GraphRAG is not reachable")
        if not value.get("extractionAvailable"):
            raise MesRequestError("Graph extraction has no available LLM")


def preflight_succeeded(warmup):
    return all(
        isinstance(warmup.get(key), dict) and warmup[key].get("ok") is True
        for key in PREFLIGHT_KEYS
    )


def validate_benchmark_sources(benchmark, docs_root=None):
    required = set(REQUIRED_INDEX_SOURCES)
    for case in benchmark.get("cases", []):
        required.update(case.get("expectedSources", []))
    root = Path(docs_root) if docs_root else BENCHMARK.resolve().parent.parent
    missing = sorted(name for name in required if not (root / name).is_file())
    if missing:
        raise MesRequestError("Benchmark sources do not exist: " + ", ".join(missing))
    return required


def request_json(path, method="GET", body=None, timeout=180):
    encoded = None if body is None else json.dumps(body).encode("utf-8")
    headers = {"Content-Type": "application/json", "token": TOKEN}
    request = urllib.request.Request(
        f"{BASE_URL}{path}", data=encoded, headers=headers, method=method
    )
    with urllib.request.urlopen(request, timeout=timeout) as response:
        payload = json.loads(response.read().decode("utf-8"))
    if not isinstance(payload, dict) or payload.get("code") != 1:
        raise MesRequestError("MES returned a business error")
    return payload.get("data")


def request_embedding_health():
    request = urllib.request.Request(EMBEDDING_HEALTH_URL, headers={"Accept": "application/json"})
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.loads(response.read().decode("utf-8"))


def request_case(case):
    return request_json("/admin/ai/query", "POST", {
        "question": case["question"],
        "days": 7,
        "retrievalMode": "RAG",
        "provider": PROVIDER,
        "maxTokens": MAX_TOKENS,
    }, timeout=180)


def main():
    if not TOKEN:
        print("Set MES_API_TOKEN to an admin access token.", file=sys.stderr)
        return 2
    if not BENCHMARK.is_file():
        print(f"Benchmark file not found: {BENCHMARK}", file=sys.stderr)
        return 2
    benchmark = json.loads(BENCHMARK.read_text(encoding="utf-8"))
    try:
        validate_benchmark_sources(benchmark)
    except MesRequestError as error:
        print(str(error), file=sys.stderr)
        return 2
    cases = benchmark["cases"]
    expected_sources = {
        source for case in cases for source in case.get("expectedSources", [])
    }
    answerable = [case for case in cases if case["answerable"]]
    unanswerable = [case for case in cases if not case["answerable"]]
    recall_hits = 0
    recall_total = 0
    citation_valid = 0
    citation_total = 0
    refusal_hits = 0
    failures = []
    latencies = []
    rows = []
    warmup = {
        "modelStatus": None,
        "llmProbe": None,
        "embeddingProbe": None,
        "embeddingRuntime": None,
        "knowledgeStatus": None,
        "indexedSources": None,
        "graphHealth": None,
        "firstQuerySeconds": None,
    }

    for label, path, method in [
        ("modelStatus", "/admin/ai/models", "GET"),
        ("llmProbe", "/admin/ai/models/test-llm", "POST"),
        ("embeddingProbe", "/admin/ai/models/test-embedding", "POST"),
        ("embeddingRuntime", None, "GET"),
        ("knowledgeStatus", "/admin/ai/knowledge/status", "GET"),
        ("indexedSources", "/admin/ai/knowledge/files?scope=PUBLIC", "GET"),
        ("graphHealth", "/admin/ai/graph/health", "GET"),
    ]:
        started = time.perf_counter()
        try:
            value = (request_embedding_health() if label == "embeddingRuntime"
                     else request_json(path, method, timeout=30))
            warmup[label] = {
                "ok": True,
                "seconds": round(time.perf_counter() - started, 4),
                "value": value,
            }
            validate_warmup(label, value, PROVIDER, expected_sources)
        except (urllib.error.URLError, TimeoutError, json.JSONDecodeError, MesRequestError) as error:
            warmup[label] = {
                "ok": False,
                "seconds": round(time.perf_counter() - started, 4),
                "error": str(error),
            }

    preflight_passed = preflight_succeeded(warmup)
    if not preflight_passed:
        for key in PREFLIGHT_KEYS:
            status = warmup.get(key) or {}
            if not status.get("ok"):
                failures.append(("preflight", f"{key}: {status.get('error', 'not checked')}"))

    for case in cases if preflight_passed else []:
        started = time.perf_counter()
        try:
            result = request_case(case)
            if not isinstance(result, dict):
                raise MesRequestError("Missing query result")
            if PROVIDER == "CLOUD" and case["answerable"] and not result.get("available"):
                raise MesRequestError("Cloud answer unavailable; local fallback cannot count as cloud evidence")
        except (urllib.error.URLError, TimeoutError, json.JSONDecodeError, MesRequestError) as error:
            failures.append((case["id"], f"request failed: {error}"))
            rows.append({"id": case["id"], "error": str(error)})
            continue
        latencies.append(time.perf_counter() - started)
        if warmup["firstQuerySeconds"] is None:
            warmup["firstQuerySeconds"] = round(latencies[-1], 4)

        citations = (result.get("citations") or [])[:5]
        answer = result.get("answer") or ""
        correct_citations = []
        expected_retrieved = []
        if case["answerable"]:
            relevant = {i for i, value in enumerate(citations, 1)
                        if matches_expected_source(value, case["expectedSources"])}
            expected_retrieved = find_expected_sources(citations, case["expectedSources"])
            recall_hits += len(expected_retrieved)
            recall_total += len(set(case["expectedSources"]))
            hit = bool(expected_retrieved)
            if len(expected_retrieved) < len(set(case["expectedSources"])):
                failures.append((case["id"], "expected source missing"))
            markers = {int(number) for number in CITATION.findall(answer)}
            correct_citations = sorted(markers & relevant)
            citation_total += max(1, len(markers))
            citation_valid += len(correct_citations)
        else:
            refused = not citations and bool(REFUSAL.search(answer))
            refusal_hits += int(refused)
            if not refused:
                failures.append((case["id"], "expected unsupported-question refusal"))
        rows.append({
            "id": case["id"],
            "answerable": case["answerable"],
            "sourceHit": hit if case["answerable"] else None,
            "retrievedExpectedSources": expected_retrieved if case["answerable"] else [],
            "refused": refused if not case["answerable"] else None,
            "citations": citations,
            "correctCitationNumbers": correct_citations,
            "latencySeconds": round(latencies[-1], 4),
            "answerChars": len(answer),
            "fallback": bool(result.get("fallback")),
            "available": bool(result.get("available")),
        })

    recall = recall_hits / recall_total if recall_total else None
    citation_accuracy = citation_valid / citation_total if citation_total else None
    refusal_accuracy = refusal_hits / len(unanswerable) if rows and unanswerable else None
    warmed_latencies = latencies[1:]
    p50 = percentile(warmed_latencies, 0.50)
    p95 = percentile(warmed_latencies, 0.95)
    passed = (preflight_passed and recall is not None and citation_accuracy is not None
              and refusal_accuracy is not None and recall >= 0.85
              and citation_accuracy >= 0.90 and refusal_accuracy >= 0.90
              and p95 is not None and p95 <= 60 and all("error" not in row for row in rows))
    report = {
        "benchmark": benchmark["version"],
        "evaluatorVersion": 2,
        "provider": PROVIDER,
        "maxOutputTokens": MAX_TOKENS,
        "cases": len(cases),
        "completedCases": len(rows),
        "preflightPassed": preflight_passed,
        "recallAt5": recall,
        "recallAt5Sources": {"retrieved": recall_hits, "expected": recall_total},
        "citationAccuracy": citation_accuracy,
        "unsupportedRefusal": refusal_accuracy,
        "latencySeconds": {"p50": p50, "p95": p95, "warmedSamples": len(warmed_latencies)},
        "passed": passed,
        "warmup": warmup,
        "failures": [{"id": case_id, "message": message} for case_id, message in failures],
        "results": rows,
    }
    REPORT.parent.mkdir(parents=True, exist_ok=True)
    REPORT.write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"benchmark={benchmark['version']} cases={len(cases)} provider={PROVIDER} max_tokens={MAX_TOKENS}")
    if recall is None:
        print("Recall@5=NOT_RUN (preflight or retrieval incomplete)")
    else:
        print(f"Recall@5={recall:.3f} ({recall_hits}/{recall_total} expected sources) target>=0.85")
    if citation_accuracy is None:
        print("citation_accuracy=NOT_RUN")
    else:
        print(f"citation_accuracy={citation_accuracy:.3f} ({citation_valid}/{citation_total}) target>=0.90")
    if refusal_accuracy is None:
        print("unsupported_refusal=NOT_RUN")
    else:
        print(f"unsupported_refusal={refusal_accuracy:.3f} ({refusal_hits}/{len(unanswerable)}) target>=0.90")
    if warmed_latencies:
        print(f"response_latency_seconds p50={p50:.2f} p95={p95:.2f}")
    if warmup["firstQuerySeconds"] is not None:
        print(f"first_query_warmup_seconds={warmup['firstQuerySeconds']:.2f}")
    for case_id, message in failures:
        print(f"FAIL {case_id}: {message}")
    print(f"report={REPORT}")
    print("PASS" if passed else "FAIL")
    return 0 if passed else 1


if __name__ == "__main__":
    raise SystemExit(main())
