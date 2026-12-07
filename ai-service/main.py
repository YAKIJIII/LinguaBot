import os
import secrets
from fastapi import FastAPI, Header, HTTPException, Depends
from schemas import Assessment, TutorRequest, TutorReply
from agents.trainer import assess
from agents.tutor import reply, ModelUnavailable, BadModelResponse

app = FastAPI(title='LinguaBot internal AI service', docs_url=None, redoc_url=None, openapi_url=None)

def authorize(x_service_token: str = Header(default='')):
    expected = os.getenv('AI_SERVICE_TOKEN', '')
    if not expected or not secrets.compare_digest(x_service_token.encode(), expected.encode()):
        raise HTTPException(401, 'Unauthorized')

@app.get('/health')
def health():
    return {'status': 'UP'}

@app.post('/internal/v1/assess', dependencies=[Depends(authorize)])
def assessment(request: Assessment):
    return assess(request.language, request.samples)

@app.post('/internal/v1/tutor/reply', response_model=TutorReply, dependencies=[Depends(authorize)])
def tutor(request: TutorRequest):
    try:
        return reply(request)
    except ModelUnavailable:
        raise HTTPException(503, 'AI unavailable') from None
    except BadModelResponse:
        raise HTTPException(502, 'Invalid AI response') from None
