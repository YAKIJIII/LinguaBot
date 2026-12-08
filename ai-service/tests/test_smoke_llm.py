import json
import httpx
from smoke_llm import check_backend


def test_backend_smoke_contract(capsys):
    dialogue = []
    ids = []
    result = {'reply':'What did you see?', 'corrections':[], 'suggested_word_ids':[]}
    def respond(r):
        path = r.url.path
        data = json.loads(r.content) if r.content else None
        if path.endswith('/auth/register'):
            assert data['login'].startswith('smoke_')
            return httpx.Response(201,json={'user_id':1})
        if path.endswith('/auth/login'):
            return httpx.Response(200,json={'access_token':'test-token'})
        assert r.headers['Authorization']=='Bearer test-token'
        if path.endswith('/profiles'):
            return httpx.Response(201,json={'id':4})
        if path.endswith('/profiles/4/sessions'):
            return httpx.Response(201,json={'session_id':5})
        if path.endswith('/sessions/5/messages'):
            if r.method=='POST':
                ids.append(data['request_id'])
                if not dialogue:
                    dialogue.extend([{'role':'user','text':data['text']},{'role':'assistant','text':result['reply']}])
                return httpx.Response(200,json=result)
            return httpx.Response(200,json={'messages':dialogue[::-1]})
        if path.endswith('/sessions/5/close'):
            return httpx.Response(204)
        raise AssertionError(path)
    check_backend(httpx.MockTransport(respond))
    assert len(ids)==2 and ids[0]==ids[1]
    output=capsys.readouterr().out
    assert 'PASS:' in output and 'test-token' not in output
