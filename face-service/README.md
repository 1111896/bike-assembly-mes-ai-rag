# Local face service

This CPU service detects one face with YuNet, aligns and embeds it with SFace,
and checks the frame with a MiniFASNet ONNX model before returning a feature.
It does not persist or log image bytes.

Provide these model files in `models/face/` before enabling the Compose profile:

- `face_detection_yunet_2023mar.onnx`
- `face_recognition_sface_2021dec.onnx`
- `minifasnet_v2.onnx`

Run with `docker compose --profile local-face up -d --build face`. The service
reports unhealthy and returns HTTP 503 if any model is missing. The backend also
fails closed when the service cannot be reached or a live, single face is not
reported.

MiniFASNet checkpoints differ in crop, color, normalization, input size, and
output-label conventions. The adapter currently uses an 80x80 RGB crop
normalized to [-1, 1]. Set `FACE_ANTISPOOF_REAL_CLASS_INDEX` only after checking
the exact checkpoint's output order and calibrating it against real
camera/replay samples. Its default `-1` deliberately fails closed. This is a
local demonstration baseline, not production-grade liveness protection.
