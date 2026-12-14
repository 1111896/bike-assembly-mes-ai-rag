import importlib.util
import unittest
from pathlib import Path


SCRIPT = Path(__file__).resolve().parents[1] / "evaluate-ai-rag.py"
SPEC = importlib.util.spec_from_file_location("evaluate_ai_rag", SCRIPT)
EVALUATOR = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(EVALUATOR)


class RagMetricTest(unittest.TestCase):
    def test_multi_source_question_counts_each_expected_source(self):
        citations = [
            "[来源1] docs/生产状态机.md（状态流转，chunk 2）",
            "[来源2] docs/05-数据模型与状态机设计.md，chunk 4",
        ]
        expected = ["生产状态机.md", "05-数据模型与状态机设计.md"]

        matched = EVALUATOR.find_expected_sources(citations, expected)

        self.assertEqual(set(matched), set(expected))

    def test_one_matching_source_does_not_count_as_full_recall(self):
        citations = ["[来源1] docs/生产状态机.md（状态流转，chunk 2）"]
        expected = ["生产状态机.md", "05-数据模型与状态机设计.md"]

        matched = EVALUATOR.find_expected_sources(citations, expected)

        self.assertEqual(len(matched) / len(expected), 0.5)

    def test_only_top_five_citations_count(self):
        citations = [f"[来源{index}] irrelevant-{index}.md" for index in range(1, 6)]
        citations.append("[来源6] target.md")

        self.assertEqual(EVALUATOR.find_expected_sources(citations, ["target.md"]), [])
        self.assertEqual(EVALUATOR.find_expected_sources(citations, ["irrelevant-1.md"]), ["irrelevant-1.md"])

    def test_cloud_benchmark_requires_admin_configured_llm(self):
        with self.assertRaises(EVALUATOR.MesRequestError):
            EVALUATOR.validate_warmup("modelStatus", {"available": True, "cloudConfigured": False}, "CLOUD")
        with self.assertRaises(EVALUATOR.MesRequestError):
            EVALUATOR.validate_warmup("llmProbe", "LLM API 连接失败", "CLOUD")

        EVALUATOR.validate_warmup("llmProbe", "LLM API 可用：demo-model", "CLOUD")

    def test_benchmark_rejects_incomplete_index_and_graph_dependencies(self):
        with self.assertRaises(EVALUATOR.MesRequestError):
            EVALUATOR.validate_warmup("knowledgeStatus", {
                "vectorStoreEnabled": True,
                "vectorStoreStatus": "ENABLED",
                "indexedFiles": 0,
                "failedFiles": 0,
            }, "CLOUD")
        with self.assertRaises(EVALUATOR.MesRequestError):
            EVALUATOR.validate_warmup("graphHealth", {
                "enabled": True,
                "neo4jReachable": True,
                "extractionAvailable": False,
            }, "CLOUD")

    def test_preflight_failure_stops_the_benchmark(self):
        warmup = {key: {"ok": True} for key in EVALUATOR.PREFLIGHT_KEYS}
        warmup["graphHealth"] = {"ok": False, "error": "Neo4j unavailable"}

        self.assertFalse(EVALUATOR.preflight_succeeded(warmup))

    def test_all_required_dependencies_allow_the_benchmark(self):
        warmup = {key: {"ok": True} for key in EVALUATOR.PREFLIGHT_KEYS}

        self.assertTrue(EVALUATOR.preflight_succeeded(warmup))

    def test_required_index_sources_must_exist_and_be_indexed(self):
        EVALUATOR.validate_warmup("indexedSources", [
            {"name": name, "indexStatus": "INDEXED"}
            for name in EVALUATOR.REQUIRED_INDEX_SOURCES
        ], "CLOUD")
        with self.assertRaises(EVALUATOR.MesRequestError):
            EVALUATOR.validate_warmup("indexedSources", [], "CLOUD")

    def test_benchmark_expected_sources_must_exist_on_disk(self):
        with self.assertRaises(EVALUATOR.MesRequestError):
            EVALUATOR.validate_benchmark_sources({"cases": [{
                "expectedSources": ["does-not-exist.md"]
            }]}, docs_root=Path(__file__).resolve().parents[2] / "docs")

    def test_embedding_preflight_requires_load_time_and_expected_dimensions(self):
        EVALUATOR.validate_warmup("embeddingRuntime", {
            "ready": True,
            "dimensions": 1024,
            "loadSeconds": 12.4,
        }, "CLOUD")
        with self.assertRaises(EVALUATOR.MesRequestError):
            EVALUATOR.validate_warmup("embeddingRuntime", {
                "ready": True,
                "dimensions": 768,
                "loadSeconds": None,
            }, "CLOUD")


if __name__ == "__main__":
    unittest.main()
