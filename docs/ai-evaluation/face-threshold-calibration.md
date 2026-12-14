# Face Threshold Calibration

By default, face login remains disabled until FACE_THRESHOLD_CALIBRATED=true. Keep FACE_DEMO_MODE=false for acceptance of recognition accuracy and real deployment. An explicitly enabled FACE_DEMO_MODE=true permits course demonstrations without calibration; every client must label this as an uncalibrated demonstration. It is not evidence of accuracy or replay protection. Do not declare calibration complete using the example threshold in .env.example.

Collect explicit, revocable consent before capturing samples. Use separate enrollment and held-out capture sessions for each participant; never reuse the enrollment photo as a probe. Genuine scores compare a held-out probe to that participant's enrolled template. Impostor scores compare probes to another participant's template. Export cosine comparisons as CSV with columns label,score; labels are genuine or impostor. Do not include images or biometric templates in the CSV.

Run:

```powershell
python scripts/calibrate-face-threshold.py .\\face-validation-scores.csv --target-far 0.001 --output .\\face-calibration-report.json
```

The tool requires at least 30 genuine and 100 impostor comparisons, selects the threshold with the lowest FRR among thresholds meeting the requested FAR, and reports observed FAR/FRR. This is a candidate only: review the held-out protocol, subject diversity, and confidence bounds before changing deployment configuration. With zero false accepts, the approximate 95% upper bound is still about 3/impostorCount; 100 pairs cannot establish a 0.1% FAR. Insufficient evidence leaves login disabled.
