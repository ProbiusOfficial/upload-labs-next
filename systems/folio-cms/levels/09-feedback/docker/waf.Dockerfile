FROM python:3.12-slim
COPY docker/waf.py /srv/waf.py
EXPOSE 8000
CMD ["python3", "/srv/waf.py"]
