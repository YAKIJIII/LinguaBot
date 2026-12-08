"""Opt-in real provider check. Run inside ai-service; may incur API charges."""
import argparse
import secrets
import sys
import uuid

import httpx
from agents.tutor import reply, ModelUnavailable, BadModelResponse
from schemas import TutorRequest, TutorReply


def check_model():
    request = TutorRequest(session_id=1, language='en', level='A2', topic='Travel',
                           text='Last weekend I visit a museum with my friend.')
    result = reply(request)
    print(result.model_dump_json(indent=2))
    print('PASS: real provider returned a valid tutor response. Review linguistic correctness manually.')


def check_backend(transport=None):
    # Creates one synthetic test account, profile and session in the local database.
    credentials = {'login': 'smoke_' + uuid.uuid4().hex[:12], 'password': secrets.token_urlsafe(24)}
    with httpx.Client(base_url='http://backend:8080/api/v1/', timeout=45, transport=transport) as client:
        def call(method, path, body=None):
            response = client.request(method, path, json=body) if body is not None else client.request(method, path)
            if not response.is_success:
                raise RuntimeError(f'{method} {path}: HTTP {response.status_code}')
            return response.json() if response.content else None
        call('POST', 'auth/register', credentials)
        token = call('POST', 'auth/login', credentials)['access_token']
        client.headers['Authorization'] = 'Bearer ' + token
        profile = call('POST', 'profiles', {'language': 'en'})
        session = call('POST', f"profiles/{profile['id']}/sessions", {})['session_id']
        path = f'sessions/{session}/messages'
        message = {'request_id': str(uuid.uuid4()), 'text': 'Last weekend I visit a museum with my friend.'}
        result = TutorReply.model_validate(call('POST', path, message))
        history = call('GET', path)['messages']
        if len(history) != 2 or not any(m['role']=='user' and m['text']==message['text'] for m in history) or not any(m['role']=='assistant' and m['text']==result.reply for m in history):
            raise RuntimeError('stored dialogue does not match response')
        repeat = TutorReply.model_validate(call('POST', path, message))
        if repeat != result or len(call('GET', path)['messages']) != 2:
            raise RuntimeError('duplicate request was not handled correctly')
        call('POST', f'sessions/{session}/close')
        print(result.model_dump_json(indent=2))
        print('PASS: Java -> Python -> LLM -> PostgreSQL, stored history and repeat UUID.')
        print('Synthetic test account remains in local database:', credentials['login'])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--backend', action='store_true', help='check the complete backend chain instead')
    args = parser.parse_args()
    try:
        check_backend() if args.backend else check_model()
    except (ModelUnavailable, BadModelResponse, RuntimeError) as exc:
        print('FAIL:', exc, file=sys.stderr)
        return 1
    except (httpx.HTTPError, ValueError, KeyError, TypeError):
        print('FAIL: connection or API response error. Check configuration and service logs.', file=sys.stderr)
        return 1
    return 0

if __name__ == '__main__':
    sys.exit(main())
