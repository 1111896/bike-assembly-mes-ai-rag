import base64
import binascii
import os
import hashlib
import threading
from dataclasses import dataclass
from typing import Any

import cv2
import numpy as np
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, ConfigDict, Field


MAX_IMAGE_BYTES = int(os.getenv("FACE_MAX_IMAGE_BYTES", str(4 * 1024 * 1024)))
MAX_IMAGE_SIDE = 4096
ANTISPOOF_SIZE = int(os.getenv("FACE_ANTISPOOF_INPUT_SIZE", "80"))
ANTISPOOF_REAL_CLASS = int(os.getenv("FACE_ANTISPOOF_REAL_CLASS_INDEX", "1"))
ANTISPOOF_THRESHOLD = float(os.getenv("FACE_ANTISPOOF_THRESHOLD", "0.80"))
ANTISPOOF_CROP_SCALE = float(os.getenv("FACE_ANTISPOOF_CROP_SCALE", "2.7"))


class EmbeddingRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    imageBase64: str = Field(min_length=1, max_length=5_600_000)


class FramesRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    frames: list[str] = Field(min_length=3, max_length=3)


@dataclass
class FaceModels:
    detector: Any
    recognizer: Any
    antispoof: Any


class FaceRuntime:
    def __init__(self) -> None:
        self.lock = threading.RLock()
        self.models: FaceModels | None = None
        self.error = "Models are not loaded."
        self.load_models()

    def load_models(self) -> None:
        try:
            if ANTISPOOF_REAL_CLASS < 0:
                raise ValueError("Live class index has not been calibrated.")
            if ANTISPOOF_SIZE < 16 or ANTISPOOF_SIZE > 512:
                raise ValueError("Anti-spoof input size is invalid.")
            if not 0.0 <= ANTISPOOF_THRESHOLD <= 1.0:
                raise ValueError("Anti-spoof threshold is invalid.")
            if not 1.0 <= ANTISPOOF_CROP_SCALE <= 8.0:
                raise ValueError("Anti-spoof crop scale is invalid.")
            if MAX_IMAGE_BYTES < 1:
                raise ValueError("Maximum image size is invalid.")
            detector_path = os.getenv(
                "FACE_DETECTOR_MODEL",
                "/models/face_detection_yunet_2023mar.onnx",
            )
            recognizer_path = os.getenv(
                "FACE_RECOGNIZER_MODEL",
                "/models/face_recognition_sface_2021dec.onnx",
            )
            antispoof_path = os.getenv(
                "FACE_ANTISPOOF_MODEL",
                "/models/minifasnet_v2.onnx",
            )
            for path in (detector_path, recognizer_path, antispoof_path):
                if not os.path.isfile(path):
                    raise FileNotFoundError("A required face model is missing.")

            cv2.setNumThreads(1)
            detector = cv2.FaceDetectorYN.create(
                detector_path, "", (320, 320), 0.85, 0.30, 5000
            )
            recognizer = cv2.FaceRecognizerSF.create(recognizer_path, "")
            antispoof = cv2.dnn.readNetFromONNX(antispoof_path)
            self.models = FaceModels(detector, recognizer, antispoof)
            self.error = ""
        except Exception as error:
            self.models = None
            self.error = error.__class__.__name__

    def extract(self, encoded: str, require_liveness: bool = True) -> dict[str, Any]:
        # OpenCV detector/recognizer/DNN instances mutate internal buffers.
        with self.lock:
            return self._extract(encoded, require_liveness)

    def detect(self, encoded: str) -> dict[str, Any]:
        with self.lock:
            if self.models is None:
                raise HTTPException(status_code=503, detail="Face models are not ready.")
            image = cv2.imdecode(np.frombuffer(decode_image(encoded), dtype=np.uint8), cv2.IMREAD_COLOR)
            if image is None or image.size == 0:
                raise HTTPException(status_code=400, detail="Invalid image.")
            height, width = image.shape[:2]
            if max(width, height) > MAX_IMAGE_SIDE:
                raise HTTPException(status_code=413, detail="Image dimensions are too large.")
            self.models.detector.setInputSize((width, height))
            _, faces = self.models.detector.detect(image)
            count = 0 if faces is None else len(faces)
            boxes = [] if faces is None else [
                {"x": max(0.0, min(1.0, float(face[0]) / width)),
                 "y": max(0.0, min(1.0, float(face[1]) / height)),
                 "width": max(0.0, min(1.0, float(face[2]) / width)),
                 "height": max(0.0, min(1.0, float(face[3]) / height))}
                for face in faces
            ]
            if count == 0:
                code, message = "NO_FACE", "请将脸部移入框内"
            elif count != 1:
                code, message = "MULTIPLE_FACES", "请确保画面中只有一人"
            else:
                code, message = quality_hint(image, faces[0])
            return {"faceCount": count, "boxes": boxes, "quality": code == "OK", "code": code, "message": message}

    def _extract(self, encoded: str, require_liveness: bool = True) -> dict[str, Any]:
        models = self.models
        if models is None:
            raise HTTPException(status_code=503, detail="Face recognition is not configured.")

        image_bytes = decode_image(encoded)
        image = cv2.imdecode(np.frombuffer(image_bytes, dtype=np.uint8), cv2.IMREAD_COLOR)
        if image is None or image.size == 0:
            raise HTTPException(status_code=400, detail="Invalid image.")
        height, width = image.shape[:2]
        if width > MAX_IMAGE_SIDE or height > MAX_IMAGE_SIDE:
            raise HTTPException(status_code=413, detail="Image dimensions are too large.")

        models.detector.setInputSize((width, height))
        _, faces = models.detector.detect(image)
        face_count = 0 if faces is None else int(faces.shape[0])
        if face_count != 1:
            return {"faceCount": face_count, "liveness": False, "embedding": []}

        face = faces[0]
        eye_mid_x = (float(face[4]) + float(face[6])) / 2
        eye_span = abs(float(face[6]) - float(face[4]))
        if eye_span < 1 or abs(float(face[8]) - eye_mid_x) / eye_span > 0.45:
            return {"faceCount": 1, "liveness": False, "embedding": [], "quality": False}
        if not valid_quality(image, face):
            return {"faceCount": 1, "liveness": False, "embedding": [], "quality": False}
        live_score = self.liveness_score(models.antispoof, image, face) if require_liveness else 1.0
        if require_liveness and live_score < ANTISPOOF_THRESHOLD:
            return {"faceCount": 1, "liveness": False, "embedding": [], "quality": True}

        aligned = models.recognizer.alignCrop(image, face)
        feature = np.asarray(models.recognizer.feature(aligned), dtype=np.float64).reshape(-1)
        norm = float(np.linalg.norm(feature))
        if feature.size != 128 or not np.isfinite(feature).all() or norm == 0:
            raise HTTPException(status_code=503, detail="Face model returned an invalid feature.")
        feature = feature / norm
        return {
            "faceCount": 1,
            "liveness": require_liveness,
            "quality": True,
            "embedding": feature.tolist(),
        }

    def verify_frames(self, frames: list[str]) -> dict[str, Any]:
        models = self.models
        if models is None:
            raise HTTPException(status_code=503, detail="Face recognition is not configured.")
        results = [self.extract(frame, require_liveness=True) for frame in frames]
        if len(results) != 3 or any(
            result.get("faceCount") != 1 or not result.get("liveness")
            or not result.get("quality") for result in results
        ):
            return {"passed": False, "reason": "连续画面的人脸数量、图像质量或活体检测未通过"}
        if len({hashlib.sha256(decode_image(frame)).digest() for frame in frames}) != len(frames):
            return {"passed": False, "reason": "检测到重复画面，请重新采集"}
        return {"passed": True, "results": results}

    @staticmethod
    def liveness_score(net: Any, image: np.ndarray, face: np.ndarray) -> float:
        box = np.asarray(face[:4], dtype=np.float64)
        if box.shape != (4,) or not np.isfinite(box).all():
            return 0.0
        x, y, width, height = (float(value) for value in box)
        image_height, image_width = image.shape[:2]
        if width <= 0 or height <= 0 or image_width < 2 or image_height < 2:
            return 0.0

        scale = min(
            ANTISPOOF_CROP_SCALE,
            (image_width - 1) / width,
            (image_height - 1) / height,
        )
        if scale <= 0:
            return 0.0

        center_x = x + width / 2
        center_y = y + height / 2
        crop_width = width * scale
        crop_height = height * scale
        left = max(0, int(center_x - crop_width / 2))
        top = max(0, int(center_y - crop_height / 2))
        right = min(image_width - 1, int(center_x + crop_width / 2))
        bottom = min(image_height - 1, int(center_y + crop_height / 2))
        crop = image[top : bottom + 1, left : right + 1]
        if crop.size == 0:
            return 0.0

        resized = cv2.resize(crop, (ANTISPOOF_SIZE, ANTISPOOF_SIZE))
        blob = np.transpose(resized.astype(np.float32), (2, 0, 1))[None, ...]
        net.setInput(blob)
        scores = np.asarray(net.forward(), dtype=np.float64).reshape(-1)
        if (
            not np.isfinite(scores).all()
            or ANTISPOOF_REAL_CLASS < 0
            or scores.size <= ANTISPOOF_REAL_CLASS
        ):
            raise HTTPException(status_code=503, detail="Anti-spoof model returned invalid scores.")
        if scores.size == 1:
            return float(1.0 / (1.0 + np.exp(-np.clip(scores[0], -80, 80))))
        scores -= scores.max()
        probabilities = np.exp(scores)
        probabilities /= probabilities.sum()
        return float(probabilities[ANTISPOOF_REAL_CLASS])


def decode_image(value: str) -> bytes:
    encoded = value.split(",", 1)[1] if value.startswith("data:") and "," in value else value
    if len(encoded) > 5_600_000:
        raise HTTPException(status_code=413, detail="Image is too large.")
    try:
        raw = base64.b64decode(encoded, validate=True)
    except (binascii.Error, ValueError):
        raise HTTPException(status_code=400, detail="Invalid base64 image.") from None
    if not raw or len(raw) > MAX_IMAGE_BYTES:
        raise HTTPException(status_code=413, detail="Image is too large.")
    return raw


def valid_quality(image: np.ndarray, face: np.ndarray) -> bool:
    height, width = image.shape[:2]
    x, y, face_width, face_height = (float(v) for v in face[:4])
    if face_width < 80 or face_height < 80 or face_width / width < 0.16:
        return False
    if x < 0 or y < 0 or x + face_width > width or y + face_height > height:
        return False
    gray = cv2.cvtColor(image, cv2.COLOR_BGR2GRAY)
    if float(gray.mean()) < 35 or float(gray.mean()) > 225:
        return False
    crop = gray[int(y):int(y + face_height), int(x):int(x + face_width)]
    return crop.size > 0 and float(cv2.Laplacian(crop, cv2.CV_64F).var()) >= 25


def quality_hint(image: np.ndarray, face: np.ndarray) -> tuple[str, str]:
    height, width = image.shape[:2]
    x, y, fw, fh = [float(v) for v in face[:4]]
    if not np.isfinite(face[:14]).all() or fw <= 0 or fh <= 0:
        return "POSE", "请正视摄像头"
    if x < 0 or y < 0 or x + fw > width or y + fh > height:
        return "POSITION", "请将完整脸部移入框内"
    if fw < max(32, width * 0.12) or fh < max(32, height * 0.12):
        return "TOO_FAR", "请靠近摄像头"
    if fw > width * 0.85 or fh > height * 0.9:
        return "TOO_CLOSE", "请稍微远离摄像头"
    eye_span = abs(float(face[6]) - float(face[4]))
    if eye_span < 1 or abs(float(face[8]) - (float(face[4]) + float(face[6])) / 2) / eye_span > 0.45:
        return "POSE", "请正视摄像头"
    gray = cv2.cvtColor(image, cv2.COLOR_BGR2GRAY)
    crop = gray[int(y):int(y + fh), int(x):int(x + fw)]
    if float(gray.mean()) < 35:
        return "TOO_DARK", "光线偏暗，请移到明亮处"
    if float(gray.mean()) > 225:
        return "TOO_BRIGHT", "光线过强，请避开直射光"
    if not crop.size or float(cv2.Laplacian(crop, cv2.CV_64F).var()) < 25:
        return "BLURRY", "画面模糊，请保持稳定"
    return "OK", "画面合格，请保持面向摄像头"


runtime = FaceRuntime()
app = FastAPI(docs_url=None, redoc_url=None)


@app.get("/health")
def health() -> dict[str, Any]:
    if runtime.models is None:
        raise HTTPException(status_code=503, detail="Face models are not ready.")
    return {"status": "UP", "ready": True}


@app.post("/v1/face/embedding")
def embedding(request: EmbeddingRequest) -> dict[str, Any]:
    return runtime.extract(request.imageBase64)


@app.post("/v1/face/template-embedding")
def template_embedding(request: EmbeddingRequest) -> dict[str, Any]:
    return runtime.extract(request.imageBase64, require_liveness=False)


@app.post("/v1/face/frames")
def verify_frames(request: FramesRequest) -> dict[str, Any]:
    return runtime.verify_frames(request.frames)


@app.post("/v1/face/detection")
def detection(request: EmbeddingRequest) -> dict[str, Any]:
    return runtime.detect(request.imageBase64)
