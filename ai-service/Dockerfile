FROM python:3.12-slim
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt && python -m spacy download en_core_web_sm && python -m spacy download es_core_news_sm && python -m spacy download de_core_news_sm
COPY agents ./agents
COPY main.py schemas.py smoke_llm.py check_c1.py ./
EXPOSE 8000
CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000"]
