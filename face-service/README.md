# Local face service

This CPU service detects one face with YuNet, aligns and embeds it with SFace,
and checks the frame with a MiniFASNet ONNX model before returning a feature.
It does not persist or log image bytes.

Place these model files in `models/face/` before enabling the Compose profile:

- `face_detection_yunet_2023mar.onnx`
- `face_recognition_sface_2021dec.onnx`
- `minifasnet_v2.onnx`

Run `powershell -ExecutionPolicy Bypass -File scripts/download-face-models.ps1`
from the repository root to fetch the YuNet, SFace, and MiniFASNetV2 ONNX files.

Run with `docker compose --profile local-face up -d --build face`. The service
reports unhealthy and returns HTTP 503 if any model is missing. The backend also
fails closed when the service cannot be reached or a live, single face is not
reported.

The bundled download script uses a MiniFASNetV2 ONNX checkpoint whose labels
are `0=print`, `1=real`, and `2=replay`. Its input is an 80x80 BGR crop expanded
to 2.7x the detected face box, with pixel values kept in the 0-255 range. The
default real class is therefore `1`; tune `FACE_ANTISPOOF_THRESHOLD` against
the target camera and replay samples before relying on it. This is a local
demonstration baseline, not production-grade liveness protection.
