# syntax=docker/dockerfile:1
FROM python:3.12-slim
WORKDIR /service
COPY requirements.txt .
RUN --mount=type=cache,target=/root/.cache/pip \
    pip install --timeout 120 --retries 8 -r requirements.txt && \
    useradd --no-create-home --uid 10001 analyst
COPY app app
USER 10001
EXPOSE 8000
CMD ["python", "-m", "uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
