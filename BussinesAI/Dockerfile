FROM python:3.11-slim
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 U2NET_HOME=/srv/model-cache/u2net TORCH_HOME=/srv/model-cache/torch EASYOCR_MODULE_PATH=/srv/model-cache/easyocr
WORKDIR /srv/bussines
RUN apt-get update && apt-get install -y --no-install-recommends libgl1 libgomp1 libglib2.0-0 tesseract-ocr tesseract-ocr-eng unzip && rm -rf /var/lib/apt/lists/*
COPY backend.bundle.b64 /tmp/backend.bundle.b64
RUN base64 -d /tmp/backend.bundle.b64 > /tmp/backend.zip && python -c "import zipfile; zipfile.ZipFile('/tmp/backend.zip').extractall('/srv/bussines')"
RUN pip install --no-cache-dir -r requirements.txt
EXPOSE 8000
CMD ["uvicorn","app.main:app","--host","0.0.0.0","--port","8000","--proxy-headers","--forwarded-allow-ips","*"]
