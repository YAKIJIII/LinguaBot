import json
import httpx
import pytest
from fastapi.testclient import TestClient
from main import app
from schemas import Word, TutorRequest
from agents.trainer import assess
from agents.vocabulary import select_words
from agents.tutor import reply, BadModelResponse, ModelUnavailable

@pytest.mark.parametrize('lang,samples', [('en',['I am here.','I like tea.','We are friends.']), ('es',['Estoy aquí.','Me gusta el té.','Somos amigos.']), ('de',['Ich bin hier.','Ich mag Tee.','Wir sind Freunde.'])])
def test_assessment(lang,samples):
    result=assess(lang,samples)
    assert result['provisional'] is True and result['features']['tokens'] >= 6
    assert result['level'] in ('A1','A2','B1','B2','C1')

def words():
    return [Word(id=1,language='en',lemma='shop',level_mask=[0,1,1,0,0]), Word(id=2,language='de',lemma='Haus',level_mask=[0,1,0,0,0])]

def test_vectors():
    assert [w.id for w in select_words('en','A2',words())]==[1]
    assert select_words('en','C1',words())==[]
    assert select_words('es','A2',[])==[]

def req():
    return TutorRequest(session_id=1,language='en',level='A2',text='I go yesterday.',words=words())

def configure(monkeypatch):
    monkeypatch.setenv('LLM_BASE_URL','https://example.invalid/v1')
    monkeypatch.setenv('LLM_MODEL','test-model')

def test_llm_adapter(monkeypatch):
    configure(monkeypatch)
    def respond(r):
        body=json.loads(r.content)
        context=json.loads(body['messages'][1]['content'])
        assert context['vocabulary']==[{'id':1,'lemma':'shop'}]
        content={'reply':'Where did you go?', 'corrections':[{'category':'past','original':'I go yesterday.','corrected':'I went yesterday.','explanation':'Past Simple'},{'category':'fake','original':'not present','corrected':'other','explanation':'fake'}], 'suggested_word_ids':[1,2,999,1]}
        return httpx.Response(200,json={'choices':[{'message':{'content':json.dumps(content)}}]})
    result=reply(req(),httpx.MockTransport(respond))
    assert result.suggested_word_ids==[1] and len(result.corrections)==1

def test_invalid_provider(monkeypatch):
    configure(monkeypatch)
    with pytest.raises(BadModelResponse):
        reply(req(),httpx.MockTransport(lambda r:httpx.Response(200,json={})))
    with pytest.raises(ModelUnavailable):
        reply(req(),httpx.MockTransport(lambda r:httpx.Response(503)))

def test_routes(monkeypatch):
    monkeypatch.setenv('AI_SERVICE_TOKEN','test-secret')
    monkeypatch.delenv('LLM_BASE_URL',raising=False)
    client=TestClient(app)
    data={'language':'en','samples':['I am here.','I like tea.','We are friends.']}
    assert client.post('/internal/v1/assess',json=data).status_code==401
    headers={'X-Service-Token':'test-secret'}
    assert client.post('/internal/v1/assess',json=data,headers=headers).status_code==200
    assert client.post('/internal/v1/assess',json={**data,'samples':['x']},headers=headers).status_code==422
    assert client.post('/internal/v1/tutor/reply',json=req().model_dump(),headers=headers).status_code==503

@pytest.mark.parametrize('status,reason', [(401,'invalid API key'),(402,'insufficient balance'),(429,'rate limit'),(404,'model or endpoint not found')])
def test_provider_error_diagnostics(monkeypatch,status,reason):
    configure(monkeypatch)
    with pytest.raises(ModelUnavailable,match=reason):
        reply(req(),httpx.MockTransport(lambda r:httpx.Response(status,text='private response body')))


def test_routerai_configuration(monkeypatch):
    monkeypatch.setenv('LLM_BASE_URL','https://routerai.ru/api/v1')
    monkeypatch.setenv('LLM_MODEL','openai/gpt-4o-mini')
    monkeypatch.delenv('LLM_API_KEY',raising=False)
    with pytest.raises(ModelUnavailable,match='API key missing'):
        reply(req())
    monkeypatch.setenv('LLM_API_KEY','fake-test-key')
    def respond(r):
        assert str(r.url)=='https://routerai.ru/api/v1/chat/completions'
        assert r.headers['Authorization']=='Bearer fake-test-key'
        body=json.loads(r.content)
        assert body['model']=='openai/gpt-4o-mini'
        assert body['response_format']=={'type':'json_object'}
        assert body['max_tokens']==1000
        assert 'session_id' not in json.loads(body['messages'][1]['content'])
        return httpx.Response(200,json={'choices':[{'finish_reason':'stop','message':{'content':json.dumps({'reply':'Where did you go?', 'corrections':[], 'suggested_word_ids':[]})}}]})
    assert reply(req(),httpx.MockTransport(respond)).reply=='Where did you go?'


@pytest.mark.parametrize('choice',[{'finish_reason':'length','message':{'content':'{}'}},{'message':{'refusal':'refused','content':None}},None])
def test_incomplete_response(monkeypatch,choice):
    configure(monkeypatch)
    with pytest.raises(BadModelResponse):
        reply(req(),httpx.MockTransport(lambda r:httpx.Response(200,json={'choices':[choice]})))


def test_insecure_key(monkeypatch):
    monkeypatch.setenv('LLM_BASE_URL','http://example.invalid/v1')
    monkeypatch.setenv('LLM_MODEL','test-model')
    monkeypatch.setenv('LLM_API_KEY','fake-test-key')
    with pytest.raises(ModelUnavailable,match='HTTPS required'):
        reply(req())
