import base64
import sys
import unittest
from pathlib import Path
from unittest.mock import patch

import cv2
import numpy as np
from fastapi import HTTPException
from fastapi.testclient import TestClient

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import app as face_service  # noqa: E402


class FakeDetector:
    def __init__(self, faces):
        self.faces = faces

    def setInputSize(self, size):
        self.input_size = size

    def detect(self, image):
        return 0, self.faces


class FakeRecognizer:
    def __init__(self, feature=None):
        self.result = np.zeros(128, dtype=np.float32) if feature is None else feature
        self.aligned_image = None

    def alignCrop(self, image, face):
        return image

    def feature(self, image):
        self.aligned_image = image
        return self.result


class FakeAntiSpoof:
    def __init__(self, scores):
        self.scores = scores
        self.input = None

    def setInput(self, value):
        self.input = value

    def forward(self):
        return self.scores


class FaceServiceTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.client = TestClient(face_service.app)
        image = np.full((64, 64, 3), 128, dtype=np.uint8)
        ok, encoded = cv2.imencode(".jpg", image)
        if not ok:
            raise RuntimeError("Could not create test image")
        cls.image_base64 = base64.b64encode(encoded.tobytes()).decode("ascii")

    def setUp(self):
        face_service.runtime.models = None

    def tearDown(self):
        face_service.runtime.models = None

    def install_models(self, faces, feature=None):
        if faces is not None and faces.shape[1] >= 9:
            faces[:, 4] = 22
            faces[:, 6] = 42
            faces[:, 8] = 32
        face_service.runtime.models = face_service.FaceModels(
            FakeDetector(faces), FakeRecognizer(feature), FakeAntiSpoof([0.1, 2.0, 0.1])
        )

    def test_health_is_unavailable_until_models_load(self):
        response = self.client.get("/health")
        self.assertEqual(response.status_code, 503)

    def test_health_reports_ready_after_models_load(self):
        self.install_models(None)
        response = self.client.get("/health")
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json(), {"status": "UP", "ready": True})

    def test_fast_frames_endpoint_returns_three_passive_liveness_results(self):
        frames = ["frame-one", "frame-two", "frame-three"]
        with patch.object(face_service.runtime, "verify_frames", return_value={
            "passed": True, "results": [{"faceCount": 1, "liveness": True}] * 3
        }) as verify:
            response = self.client.post("/v1/face/frames", json={"frames": frames})
        self.assertEqual(response.status_code, 200)
        self.assertTrue(response.json()["passed"])
        verify.assert_called_once_with(frames)

    def test_fast_frames_endpoint_rejects_wrong_frame_count(self):
        response = self.client.post("/v1/face/frames", json={"frames": ["one"]})
        self.assertEqual(response.status_code, 422)

    def test_fast_frames_rejects_repeated_still(self):
        self.install_models(None)
        live_result = {"faceCount": 1, "liveness": True, "quality": True, "embedding": [1.0] * 128}
        with patch.object(face_service.runtime, "extract", return_value=live_result):
            result = face_service.runtime.verify_frames([self.image_base64] * 3)
        self.assertFalse(result["passed"])
        self.assertIn("重复画面", result["reason"])

    def test_preview_returns_only_quality_and_normalized_boxes(self):
        face = np.zeros((1, 15), dtype=np.float32)
        face[0, :4] = [16, 16, 32, 32]
        self.install_models(face)
        with patch.object(face_service, "quality_hint", return_value=("OK", "画面合格")):
            response = self.client.post(
                "/v1/face/detection", json={"imageBase64": self.image_base64}
            )
        self.assertEqual(response.status_code, 200)
        body = response.json()
        self.assertEqual(set(body), {"faceCount", "boxes", "quality", "code", "message"})
        self.assertTrue(body["quality"])
        self.assertEqual(body["faceCount"], 1)
        self.assertTrue(all(0 <= value <= 1 for value in body["boxes"][0].values()))
        self.assertIsNone(face_service.runtime.models.recognizer.aligned_image)

    def test_preview_reports_no_face_and_multiple_face_without_identity(self):
        for faces, count, code in [
            (None, 0, "NO_FACE"),
            (np.zeros((2, 15), dtype=np.float32), 2, "MULTIPLE_FACES"),
        ]:
            with self.subTest(code=code):
                self.install_models(faces)
                response = self.client.post(
                    "/v1/face/detection", json={"imageBase64": self.image_base64}
                )
                self.assertEqual(response.status_code, 200)
                self.assertEqual(response.json()["faceCount"], count)
                self.assertEqual(response.json()["code"], code)
                self.assertFalse(response.json()["quality"])
                self.assertEqual(set(response.json()), {"faceCount", "boxes", "quality", "code", "message"})

    def test_zero_or_multiple_faces_never_returns_an_embedding(self):
        cases = [(None, 0), (np.zeros((2, 15), dtype=np.float32), 2)]
        for faces, count in cases:
            with self.subTest(face_count=count):
                self.install_models(faces)
                response = self.client.post(
                    "/v1/face/embedding", json={"imageBase64": self.image_base64}
                )
                self.assertEqual(response.status_code, 200)
                self.assertEqual(
                    response.json(),
                    {"faceCount": count, "liveness": False, "embedding": []},
                )

    def test_live_single_face_returns_normalized_128_dimension_embedding(self):
        face = np.zeros((1, 15), dtype=np.float32)
        face[0, :4] = [16, 16, 32, 32]
        feature = np.zeros(128, dtype=np.float32)
        feature[:2] = [3, 4]
        self.install_models(face, feature)
        with patch.object(face_service, "valid_quality", return_value=True), patch.object(
            face_service.FaceRuntime, "liveness_score", return_value=0.95
        ):
            response = self.client.post(
                "/v1/face/embedding", json={"imageBase64": self.image_base64}
            )

        self.assertEqual(response.status_code, 200)
        body = response.json()
        self.assertEqual(body["faceCount"], 1)
        self.assertTrue(body["liveness"])
        self.assertEqual(len(body["embedding"]), 128)
        self.assertAlmostEqual(np.linalg.norm(body["embedding"]), 1.0, places=6)
        self.assertAlmostEqual(body["embedding"][0], 0.6, places=6)
        self.assertAlmostEqual(body["embedding"][1], 0.8, places=6)

    def test_spoof_result_never_calls_face_recognizer(self):
        face = np.zeros((1, 15), dtype=np.float32)
        face[0, :4] = [16, 16, 32, 32]
        self.install_models(face)
        with patch.object(face_service.FaceRuntime, "liveness_score", return_value=0.2):
            response = self.client.post(
                "/v1/face/embedding", json={"imageBase64": self.image_base64}
            )

        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json()["embedding"], [])
        self.assertFalse(response.json()["liveness"])
        self.assertIsNone(face_service.runtime.models.recognizer.aligned_image)

    def test_invalid_feature_dimension_fails_closed(self):
        face = np.zeros((1, 15), dtype=np.float32)
        face[0, :4] = [16, 16, 32, 32]
        self.install_models(face, np.ones(127, dtype=np.float32))
        with patch.object(face_service, "valid_quality", return_value=True), patch.object(
            face_service.FaceRuntime, "liveness_score", return_value=0.95
        ):
            response = self.client.post(
                "/v1/face/embedding", json={"imageBase64": self.image_base64}
            )
        self.assertEqual(response.status_code, 503)

    def test_low_quality_face_is_rejected(self):
        face = np.zeros((1, 15), dtype=np.float32)
        face[0, :4] = [16, 16, 32, 32]
        self.install_models(face, np.ones(128, dtype=np.float32))
        with patch.object(face_service, "valid_quality", return_value=False):
            response = self.client.post(
                "/v1/face/template-embedding", json={"imageBase64": self.image_base64}
            )
        self.assertEqual(response.status_code, 200)
        self.assertFalse(response.json()["quality"])
        self.assertEqual(response.json()["embedding"], [])

    def test_template_photo_does_not_claim_liveness(self):
        face = np.zeros((1, 15), dtype=np.float32)
        face[0, :4] = [16, 16, 32, 32]
        self.install_models(face, np.ones(128, dtype=np.float32))
        with patch.object(face_service, "valid_quality", return_value=True), patch.object(
            face_service.FaceRuntime, "liveness_score", side_effect=AssertionError("must not run")
        ):
            response = self.client.post(
                "/v1/face/template-embedding", json={"imageBase64": self.image_base64}
            )
        self.assertEqual(response.status_code, 200)
        self.assertFalse(response.json()["liveness"])
        self.assertTrue(response.json()["quality"])

    def test_invalid_base64_is_rejected(self):
        self.install_models(None)
        response = self.client.post(
            "/v1/face/embedding", json={"imageBase64": "not-base64!"}
        )
        self.assertEqual(response.status_code, 400)

    def test_oversized_base64_is_rejected_before_decode(self):
        with patch.object(face_service, "MAX_IMAGE_BYTES", 3):
            with self.assertRaises(HTTPException) as error:
                face_service.decode_image(base64.b64encode(b"1234").decode("ascii"))
        self.assertEqual(error.exception.status_code, 413)

    def test_minifasnet_preprocessing_uses_expanded_bgr_pixel_crop(self):
        image = np.empty((100, 100, 3), dtype=np.uint8)
        image[:] = (10, 20, 30)
        face = np.zeros(15, dtype=np.float32)
        face[:4] = [40, 40, 20, 20]
        net = FakeAntiSpoof(np.array([[0.1, 2.0, 0.1]], dtype=np.float32))

        with patch.object(face_service, "ANTISPOOF_REAL_CLASS", 1), patch.object(
            face_service, "ANTISPOOF_CROP_SCALE", 2.7
        ):
            score = face_service.FaceRuntime.liveness_score(net, image, face)

        self.assertGreater(score, 0.7)
        self.assertEqual(net.input.shape, (1, 3, 80, 80))
        np.testing.assert_array_equal(net.input[0, :, 40, 40], [10, 20, 30])

    def test_unconfigured_real_class_fails_closed_at_startup(self):
        runtime = face_service.FaceRuntime.__new__(face_service.FaceRuntime)
        runtime.models = None
        with patch.object(face_service, "ANTISPOOF_REAL_CLASS", -1):
            runtime.load_models()
        self.assertIsNone(runtime.models)
        self.assertEqual(runtime.error, "ValueError")

    def test_non_finite_liveness_scores_fail_closed(self):
        image = np.zeros((100, 100, 3), dtype=np.uint8)
        face = np.zeros(15, dtype=np.float32)
        face[:4] = [40, 40, 20, 20]
        net = FakeAntiSpoof(np.array([[0.0, np.nan, 0.0]]))
        with patch.object(face_service, "ANTISPOOF_REAL_CLASS", 1):
            with self.assertRaises(HTTPException) as error:
                face_service.FaceRuntime.liveness_score(net, image, face)
        self.assertEqual(error.exception.status_code, 503)


if __name__ == "__main__":
    unittest.main()
