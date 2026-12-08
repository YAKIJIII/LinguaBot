"""Browser contract test using simulated REST responses, not a real backend or LLM.
Install: python -m pip install playwright; python -m playwright install chromium
Run from repository root: python scripts/test-web-client.py
Optional CHROMIUM_PATH points to an installed Chromium binary.
"""
from pathlib import Path
from urllib.parse import urlparse
import json, os
from playwright.sync_api import sync_playwright, expect

ROOT=Path(__file__).resolve().parents[1]/'backend/src/main/resources/static'
profiles=[]; sessions={}; history={}; attempts=[]; message_ids=[]; calls=[]
notifications=[{'id':1,'exercise_id':7,'kind':'daily','day':'2026-12-08','read_at':None}]
correction={'category':'past','original':'go','corrected':'went','explanation':'Past Simple <b>текст</b>'}
def route(r):
    req=r.request; raw_path=urlparse(req.url).path
    if raw_path in ('/app/index.html','/app/app.css','/app/app.js'):
        mime={'html':'text/html','css':'text/css','js':'application/javascript'}[raw_path.rsplit('.',1)[1]]
        return r.fulfill(status=200,content_type=mime+'; charset=utf-8',body=(ROOT/raw_path.lstrip('/')).read_text())
    if not raw_path.startswith('/api/v1/'):return r.fulfill(status=404,body='')
    path=raw_path.removeprefix('/api/v1'); method=req.method
    data=req.post_data_json if req.post_data else {}; calls.append((method,path,data))
    def respond(value=None,status=200):
        r.fulfill(status=status,content_type='application/json',body='' if status==204 else json.dumps(value,ensure_ascii=False))
    if path not in ('/auth/register','/auth/login') and req.headers.get('authorization')!='Bearer test-token': return respond({'message':'Нет авторизации'},401)
    if path=='/auth/register':return respond({'user_id':1},201)
    if path=='/auth/login':return respond({'access_token':'test-token','token_type':'Bearer','expires_in':86400})
    if path=='/auth/logout':return respond(status=204)
    if path=='/profiles':
        if method=='POST':
            v={'id':len(profiles)+1,'language':data['language'],'level':'A1','provisional':True};profiles.append(v);return respond(v,201)
        return respond(profiles)
    if path=='/topics':return respond([{'id':1,'title':'Путешествия'}])
    parts=path.strip('/').split('/')
    if parts[0]=='profiles':
        pid=int(parts[1]); action=parts[2]
        if action=='sessions':
            if method=='POST':
                sid=100+sum(map(len,sessions.values()));s={'id':sid,'profile_id':pid,'topic_id':data['topic_id'],'started_at':'2026-12-08T10:00:00Z','ended_at':None};sessions.setdefault(pid,[]).insert(0,s);history[sid]=[];return respond({'session_id':sid},201)
            return respond(sessions.get(pid,[]))
        if action=='assessment':profiles[pid-1]['level']='A2';return respond({'level':'A2','provisional':True,'features':{}})
        if action=='exercises':return respond([] if attempts or len(parts)==3 else [{'id':7,'type':'word','prompt':'Переведите: привет','due_at':'2026-12-08'}])
        if action=='progress':return respond({'level':profiles[pid-1]['level'],'provisional':True,'learned_words':0,'repetitions':len(attempts) if pid==1 else 0,'achievements':[{'code':'FIRST_EXERCISE','title':'Первое упражнение','earned_at':'2026-12-08T10:00:00Z'}] if attempts and pid==1 else []})
        if action=='notifications':return respond(notifications if pid==1 else [])
    if parts[0]=='sessions':
        sid=int(parts[1]);action=parts[2]
        if action=='messages':
            if method=='POST':
                message_ids.append(data['request_id'])
                if len(message_ids)==1:return respond({'message':'Собеседник временно недоступен.'},503)
                history[sid]=[{'id':2,'role':'assistant','text':'What did you buy? <script>alert(1)</script>','corrections':[correction]},{'id':1,'role':'user','text':data['text'],'corrections':[]}]
                return respond({'reply':history[sid][0]['text'],'corrections':[correction],'suggested_word_ids':[]})
            return respond({'messages':history[sid],'next_cursor':None})
        if action=='close':
            for ss in sessions.values():
                for s in ss:
                    if s['id']==sid:s['ended_at']='2026-12-08T10:30:00Z'
            return respond(status=204)
    if parts[0]=='exercises':attempts.append(data);return respond({'correct':True,'feedback':'Верно!','next_review_at':'2026-12-09'})
    if parts[0]=='notifications':notifications[0]['read_at']='2026-12-08T10:00:00Z';return respond(status=204)
    return respond({'message':'Неизвестный тестовый путь'},404)
# Inject only the transport; the production client runs unchanged in Chromium.
from types import SimpleNamespace

def mock_api(url, method, headers, body):
    class MockRoute:
        request=SimpleNamespace(url=url,method=method,headers={k.lower():v for k,v in headers.items()},post_data=body,post_data_json=json.loads(body) if body else {})
        def fulfill(self,**kwargs): self.response=kwargs
    r=MockRoute();route(r);return r.response

MOCK_FETCH = """() => {
    if (!crypto.randomUUID) Object.defineProperty(crypto,'randomUUID',{value:()=>{
      const a=crypto.getRandomValues(new Uint8Array(16));a[6]=(a[6]&15)|64;a[8]=(a[8]&63)|128;
      const h=Array.from(a,x=>x.toString(16).padStart(2,'0')).join('');return h.slice(0,8)+'-'+h.slice(8,12)+'-'+h.slice(12,16)+'-'+h.slice(16,20)+'-'+h.slice(20);
    }});
    window.fetch=async (url,options={})=>{
      const r=await window.mockApi(url, options.method||'GET', options.headers||{},options.body||null);
      return new Response(r.status===204?null:r.body,{status:r.status,headers:{'Content-Type':'application/json'}});
    };
}"""
try:
    with sync_playwright() as pw:
        opts={'headless':True,'args':['--no-sandbox']}
        if os.getenv('CHROMIUM_PATH'):opts['executable_path']=os.environ['CHROMIUM_PATH']
        browser=pw.chromium.launch(**opts);page=browser.new_page(viewport={'width':1280,'height':800});errors=[];page.on('pageerror',lambda e:errors.append(str(e)));page.expose_function('mockApi', mock_api);page.set_default_timeout(5000)
        page.set_content('<!doctype html><html lang="ru"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"></head><body><div id="app"></div></body></html>');page.add_style_tag(path=str(ROOT/'app/app.css'));page.evaluate(MOCK_FETCH);page.add_script_tag(path=str(ROOT/'app/app.js')); page.locator('#login').fill('student-01');page.locator('#password').fill('test-pass-123');page.get_by_role('button',name='Регистрация').click();expect(page.get_by_text('Выберите язык обучения')).to_be_visible()
        page.get_by_role('button',name='Английский').click();expect(page.get_by_role('heading',name='Новое занятие')).to_be_visible();page.locator('#topic').select_option('1');page.get_by_role('button',name='Начать занятие').click();expect(page.locator('#message')).to_be_visible()
        page.locator('#message').fill('Yesterday I go to the shop.');page.get_by_role('button',name='Отправить').click();assert not message_ids
        page.locator('#consent').check();page.get_by_role('button',name='Отправить').click();expect(page.locator('#status')).to_have_text('Собеседник временно недоступен.');expect(page.locator('#message')).to_have_value('Yesterday I go to the shop.');page.get_by_role('button',name='Отправить').click();expect(page.get_by_text('What did you buy?',exact=False)).to_be_visible();assert len(message_ids)==2 and message_ids[0]==message_ids[1];assert page.locator('.bubble script').count()==0;expect(page.get_by_text('Past Simple <b>текст</b>',exact=True)).to_be_visible()
        page.get_by_role('button',name='Завершить занятие').click();expect(page.get_by_text('Занятие завершено.',exact=False)).to_be_visible()
        page.get_by_role('button',name='Упражнения',exact=True).click();page.get_by_role('button',name='Подобрать упражнение').click();page.locator('#answer').fill('hello');page.get_by_role('button',name='Проверить ответ').click();expect(page.get_by_text('Верно!',exact=True)).to_be_visible();assert len(attempts)==1
        page.get_by_role('button',name='Прогресс',exact=True).click();expect(page.get_by_text('Первое упражнение',exact=True)).to_be_visible();expect(page.locator('.metric').nth(2)).to_have_text('1')
        page.get_by_role('button',name='Уведомления',exact=True).click();page.get_by_role('button',name='Отметить прочитанным').click();expect(page.get_by_text('Прочитано',exact=True)).to_be_visible()
        page.get_by_role('button',name='Профиль',exact=True).click();
        for i in range(3):page.locator('#sample'+str(i)).fill('This is sample '+str(i))
        page.get_by_role('button',name='Определить уровень').click();expect(page.locator('#status')).to_have_text('Предварительная оценка: A2')
        page.get_by_role('button',name='Немецкий').click();expect(page.get_by_text('Пока нет занятий.')).to_be_visible();page.get_by_role('button',name='Прогресс',exact=True).click();expect(page.locator('.metric').nth(2)).to_have_text('0')
        page.locator('#profileSelect').select_option('1');expect(page.get_by_text('Past Simple <b>текст</b>',exact=True)).to_be_visible()
        page.get_by_role('button',name='Выйти',exact=True).click();expect(page.locator('#login')).to_be_visible();assert any(x[1]=='/auth/logout' for x in calls)
        page.locator('#password').fill('test-pass-123');page.get_by_role('button',name='Войти',exact=True).click();expect(page.get_by_text('Past Simple <b>текст</b>',exact=True)).to_be_visible();assert 'localStorage' not in (ROOT/'app/app.js').read_text()
        page.set_viewport_size({'width':390,'height':844});assert page.evaluate('document.documentElement.scrollWidth <= innerWidth');assert not errors,errors
        if os.getenv('LINGUA_SCREENSHOT'):page.screenshot(path=os.environ['LINGUA_SCREENSHOT'],full_page=True)
        browser.close();print('PASS: browser flow, retry UUID, escaping, consent, history, reviews, progress, notifications, assessment, profiles, logout and mobile layout (mock API).')
finally:pass
