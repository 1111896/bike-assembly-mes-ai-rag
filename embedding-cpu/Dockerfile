FROM python:3.11-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    HF_HUB_OFFLINE=1 \
    TRANSFORMERS_OFFLINE=1

WORKDIR /srv/embedding
ARG PIP_INDEX_URL=https://pypi.org/simple
# Use the PyTorch index for the CPU wheel only. Resolve its dependencies on PyPI.
RUN pip install --no-cache-dir --no-deps --timeout 30 --retries 2 \
    torch==2.6.0+cpu --index-url https://download.pytorch.org/whl/cpu
COPY requirements.txt .
RUN pip install --no-cache-dir --timeout 30 --retries 2 \
    --index-url "${PIP_INDEX_URL}" -r requirements.txt && pip check
COPY app.py .

EXPOSE 8000
CMD ["uvicorn", "app:app", "--host", "0.0.0.0", "--port", "8000", "--no-access-log"]
