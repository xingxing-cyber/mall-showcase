"""HTTP checks for the disposable instance started by the test runner only."""
import json
import base64
import socket
from io import BytesIO
from zipfile import ZipFile
from xml.etree import ElementTree
from concurrent.futures import ThreadPoolExecutor
import os
import time
from urllib.request import Request, build_opener, ProxyHandler
from urllib.error import HTTPError
from urllib.parse import quote

if not __debug__ or os.getenv('MALL_TEST_ISOLATED') != '1' or os.getenv('SERVER_PORT') != '18392':
    raise SystemExit('Use tests/verify.py --full or tests/run.py with assertions enabled; do not run smoke.py directly')
base = 'http://127.0.0.1:18392/api/'
client = build_opener(ProxyHandler({}))


def api(path, token='', data=None, method=None, code=0, stream=False):
    headers = {'Content-Type': 'application/json'}
    if token:
        headers['Authorization'] = 'Bearer ' + token
    body = json.dumps(data).encode() if data is not None else None
    try:
        response = client.open(Request(base + path, body, headers, method=method), timeout=20)
    except HTTPError as exc:
        if exc.code in (429,503):
            body=json.load(exc)
            assert int(exc.headers['Retry-After'])>0 and body['code']==code,(path,exc.code,body)
            return body['msg']
        assert exc.code == code, (path, exc.code)
        return
    with response:
        text = response.read().decode('utf-8')
    if stream:
        assert 'event:done' in text and 'event:failure' not in text, text
        return text
    result = json.loads(text)
    if isinstance(code,tuple):
        assert result['code'] in code, (path, result['code'])
        return result['code']
    assert result['code'] == code, (path, result.get('code'), result.get('msg'))
    return result['data']


def wait_delivery(predicate):
    for _ in range(100):
        if predicate(): return
        time.sleep(.1)
    raise AssertionError('notification delivery timeout')


def sheet(path):
    with client.open(Request(base+path,headers={'Authorization':'Bearer '+admin}),timeout=10) as response:
        assert response.headers['Content-Type'].endswith('spreadsheetml.sheet')
        with ZipFile(BytesIO(response.read())) as book:
            assert book.testzip() is None
            for name in book.namelist():
                ElementTree.fromstring(book.read(name))
            xml=ElementTree.fromstring(book.read('xl/worksheets/sheet1.xml'))
            assert not xml.findall('.//{*}f')
            return [[''.join(c.itertext()) for c in row] for row in xml.findall('.//{*}row')]


def login(username, password='test-pass'):
    credentials = dict(username=username, password=password)
    if username != 'admin':
        api('auth/register', data=credentials)
    return api('auth/login', data=credentials)['token']


def upload(token, data, expected=0, path='media', filename='sample.png', mime='image/png'):
    body = (f'--mall-test\r\nContent-Disposition: form-data; name="file"; filename="{filename}"\r\n'
            f'Content-Type: {mime}\r\n\r\n'.encode() + data + b'\r\n--mall-test--\r\n')
    headers = {'Content-Type':'multipart/form-data; boundary=mall-test', 'Authorization':'Bearer '+token}
    with client.open(Request(base+path,body,headers),timeout=10) as response:
        result = json.load(response)
    assert result['code'] == expected, result
    return result['data']


admin = login('admin', os.environ['MALL_ADMIN_PASSWORD'])
user = login('buyer')
other = login('second')
for endpoint in ('admin/staff','admin/login-events','admin/ai-settings'):
    api(endpoint,user,code=403)
root_id=api('user/info',admin)['id']
credentials=dict(username='newstaff',password='staff-test-only-0000')
staff=api('admin/staff',admin,dict(credentials,nickname='运营同事',role='OPS'))
assert api('admin/users?keyword=newstaff',admin)['total']==0
api(f'admin/users/{staff}/status',admin,dict(status=1),'PUT',code=2001)
api(f'admin/staff/{root_id}',admin,dict(role='OPS',status=1),'PUT',code=1001)
api('auth/login',data=dict(credentials,password='wrong-test'),code=2003)
ops=api('auth/login',data=credentials)['token']
assert api('user/info',ops)['role']=='OPS'
api('admin/statistics',ops)
api('admin/products',ops)
api('admin/flash-sales',ops)
api('admin/product-cache',ops,code=403)
api('admin/product-cache/local',ops,method='DELETE',code=403)
api('admin/staff',ops,code=403)
api('admin/ai-settings',ops,code=403)
api('admin/agents',ops,code=403)
api('admin/agents/tools/test',ops,{},code=403)
api('admin/knowledge',ops,code=403)
api('admin/knowledge/rag',ops,code=403)
api('admin/knowledge/rag/logs',ops,code=403)
api('admin/knowledge/rag/evaluate/1',ops,{},code=403)
api('admin/orders',ops,code=403)
api(f'admin/staff/{staff}',admin,dict(role='SUPPORT',status=0),'PUT')
api('user/info',ops,code=401)
support=api('auth/login',data=credentials)['token']
api('admin/reviews',support)
api('admin/flash-sales',support,code=403)
api('admin/orders/refunds',support)
assert set(api('admin/orders/pending-counts',support))=={'refunds'}
api('admin/inventory',support,code=403)
api('admin/orders/export',support,code=403)
api(f'admin/staff/{staff}',admin,dict(role='WAREHOUSE',status=0),'PUT')
api('admin/reviews',support,code=401)
warehouse=api('auth/login',data=credentials)['token']
api('admin/orders/shipments',warehouse)
assert set(api('admin/orders/pending-counts',warehouse))=={'shipments'}
api('admin/inventory',warehouse)
api('admin/reviews',warehouse,code=403)
api('user/profile',warehouse,dict(nickname='仓库同事',avatar=''),'PUT')
assert api('user/info',warehouse)['nickname']=='仓库同事'
api('user/password',warehouse,dict(currentPassword=credentials['password'],newPassword='short000'),'PUT',code=1001)
api('user/password',warehouse,dict(currentPassword=credentials['password'],newPassword='changed-test-123'),'PUT')
api('user/info',warehouse,code=401)
credentials['password']='changed-test-123'
warehouse=api('auth/login',data=credentials)['token']
api(f'admin/staff/{staff}',admin,dict(role='WAREHOUSE',status=1),'PUT')
api('user/info',warehouse,code=401)
api('auth/login',data=credentials,code=2004)
assert api('admin/login-events?keyword=newstaff&success=0',admin)['total']==2
assert 'changed-test' not in str(api('admin/login-events',admin))
assert 'password' not in str(api('admin/staff',admin))
print('PASS staff roles, login events, profile, password rules, revocation and buyer isolation')
settings='admin/ai-settings'
prior=api(settings,admin)
assert not prior['enabled'] and prior['managed'] and 'fixture-cipher' not in str(prior)
assert not api(settings,admin,method='DELETE')['managed']
empty=api(settings+'/overview',admin)
assert len(empty['trend'])==7 and empty['today']['calls']==0 and not empty['models']
config=dict(enabled=True,endpoint='http://127.0.0.1:18493/v1/chat/completions',model='managed-model',apiKey='mock-managed')
api(settings,admin,dict(config,endpoint='http://localhost:8000'),'PUT',code=1001)
inherited=api(settings,admin,dict(config,apiKey='',model='mock',enabled=False),'PUT')
assert inherited['managed'] and not inherited['enabled'] and inherited['hasKey']
api(settings,admin,dict(config,apiKey='',model='mock'),'PUT')
api(settings+'/test',admin,{},'POST')
model=api(settings,admin,config,'PUT')
assert model['hasKey'] and model['managed'] and 'mock-managed' not in str(model)
api(settings+'/test',admin,{},'POST')
api(settings,admin,dict(config,apiKey='',enabled=False),'PUT')
api('ai/chat',other,dict(message='你好'),code=7001)
api(settings,admin,dict(config,apiKey=''),'PUT')
assert '无线降噪耳机' in api('ai/chat',other,dict(message='推荐耳机'))['content']
assert not api(settings,admin,method='DELETE')['managed']
print('PASS model settings, hidden key, mock connection, live model switch and restoring defaults')
models=settings+'/models'
routing=settings+'/routing'
prompt=settings+'/prompt'
for url in (models,prompt,settings+'/calls',settings+'/overview'):
    api(url,user,code=403)
assert api(models,admin)['routing']['primaryId']==1
extra=dict(config,label='新模型',kind='CHAT',temperature=0.35,maxTokens=512,timeoutSeconds=4,inputRate=10,outputRate=20)
api(models,admin,dict(extra,temperature=3),code=1001)
api(models,admin,dict(extra,apiKey=''),code=1001)
catalog=api(models,admin,extra)
assert 'encryptedKey' not in str(catalog) and 'mock-managed' not in str(catalog) and 'apiKey' not in str(catalog)
second=catalog['profiles'][-1]['id']
path=models+'/'+str(second)
api(path,admin,dict(extra,apiKey='',label='智能顾问'),'PUT')
api(path+'/test',admin,{},'POST')
vector=api(models,admin,dict(extra,kind='EMBEDDING',model='vector',label='向量'))['profiles'][-1]['id']
prior_count=api('admin/protection',admin)['ai']['shared']['calls']
api(f'{models}/{vector}/test',admin,{},'POST')
assert api('admin/protection',admin)['ai']['shared']['calls']==prior_count+1
api(routing,admin,dict(primaryId=vector),'PUT',code=1001)
api(routing,admin,dict(primaryId=second,backupId=second),'PUT',code=1001)
api(routing,admin,dict(primaryId=second,backupId=1),'PUT')
api(path,admin,method='DELETE',code=1001)
api(settings,admin,dict(config,id=1),'PUT',code=1001)
defaults=api(prompt,admin)
version=api(prompt,admin,dict(version=0,content='专属顾问{小优}'),'PUT')['versions'][0]['id']
api(prompt,admin,dict(version=0,content='过期'),'PUT',code=1001)
assert api('ai/chat',admin,dict(message='验证提示词'))['content']=='配置生效'
latest=api(settings+'/calls',admin)['records'][0]
assert latest['inputTokens']==30 and latest['outputTokens']==10 and latest['cost']==0.0005, latest
assert latest['outcome']=='SUCCESS' and latest['scene']=='PRIMARY' and latest['profileId']==second
assert '验证提示词' not in str(latest)
api(prompt,admin,dict(version=version,content=defaults['original']),'PUT')
print('PASS profiles, model type, probes, selection, live prompt, generation options, telemetry and prices')
for name in ('broken','slow','partial'):
    api(path,admin,dict(extra,model=name,apiKey='',timeoutSeconds=1),'PUT')
    if name=='partial':
        api('ai/chat',admin,dict(message='推荐耳机'),code=1000)
        assert api(settings+'/calls',admin)['records'][0]['scene']=='PRIMARY'
    else:
        assert '无线降噪耳机' in api('ai/chat',admin,dict(message='推荐耳机'))['content']
        recent=api(settings+'/calls',admin)['records']
        assert recent[0]['scene']=='BACKUP' and recent[1]['outcome']==('TIMEOUT' if name=='slow' else 'FAILED'),recent[:2]
summary=api(settings+'/overview',admin)
assert len(summary['trend'])==7 and summary['today']['calls']==7 and summary['today']['successes']==4,summary
assert api(settings+'/overview?tests=true',admin)['today']['calls']==4
assert api(settings+'/calls?outcome=TIMEOUT',admin)['total']==2
assert api(settings+'/calls?tests=true',admin)['records'][0]['totalTokens']==3
api(routing,admin,dict(primaryId=1,backupId=second),'PUT')
assert not api(path,admin,dict(extra,enabled=False,apiKey=''),'PUT')['routing'].get('backupId')
api(routing,admin,dict(primaryId=second),'PUT',code=1001)
api(path,admin,method='DELETE')
api(f'{models}/{vector}',admin,method='DELETE')
assert len(api(models,admin)['profiles'])==1 and api(settings+'/calls',admin)['total']==7
print('PASS fallback before first content only, timeouts, usage breakdown and historical data after deletion')
api('admin/statistics', user, code=403)
api('ai/sessions', code=401)
assert api('products?categoryId=1')['total'] == 3
page=api('products?categoryId=1&pageNo=2&pageSize=2&sortBy=price_asc')
assert len(page.pop('records'))==1 and page==dict(total=3,size=2,current=2,pages=2)
assert {c['name'] for c in api('categories')} >= {'数码电器', '食品生鲜'}
image = upload(user, base64.b64decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII='))
upload(user,b'not an image',1001)
with client.open(base+image[5:]) as picture:
    assert picture.headers['Content-Type']=='image/png' and picture.read().startswith(b'\x89PNG')
api('user/profile',other,dict(nickname='测试',avatar=image),'PUT',code=1001)
api('user/profile',user,dict(nickname='小优',avatar=image),'PUT')
assert api('user/info',user)['avatar']==image
for kind in ['favorites','history']:
    uri='user/'+kind
    for i in [1,2,1]: api(uri+'/'+str(i),user,method='PUT')
    assert [r['id'] for r in api(uri,user)]==[1,2] and not api(uri,other)
assert api('user/favorites/1',user)
api('user/history',user,method='DELETE')
api('user/favorites/1',user,method='DELETE')
assert not api('user/history',user) and len(api('user/favorites',user))==1
print('PASS images, profile, favorites and history')
for endpoint in ('admin/logs','admin/announcements','admin/banners','admin/statistics/period'):
    api(endpoint,user,code=403)
outbox='admin/deliveries'
api(outbox,code=401)
api(outbox,user,code=403)
api(outbox+'?state=unknown',admin,code=1001)
wait_delivery(lambda: api(outbox+'?state=DEAD',admin)['page']['total']==1)
report=api(outbox+'?state=DEAD',admin)
assert report['rabbit']==(os.environ.get('MALL_DELIVERY_RABBIT')=='true')
assert not any(k in str(report) for k in ['recipient','private','orderNo','eventId','businessKey'])
paused=report['page']['records'][0]
assert paused['attempts']==6 and paused['failure']=='NO_RECEIPT'
retry=outbox+'/'+str(paused['id'])+'/retry?replays=0'
api(retry,user,{},code=403)
with ThreadPoolExecutor(2) as pool:
    assert sorted(pool.map(lambda _:api(retry,admin,{},code=(0,1001)),range(2)))==[0,1001]
wait_delivery(lambda: api(outbox+'?state=DONE',admin)['page']['total']==3)
assert api(outbox,admin)['page']['total']==3
api(retry,admin,{},code=1001)
print('PASS notification leases, recovery, paused tasks, concurrent retry and admin-only access')
api('messages',code=401)
assert api('messages/unread',user)==0
notice=api('admin/announcements',admin,dict(title='营业时间',body='欢迎光临'))
assert api('admin/announcements',admin)['records'][0]['id']==notice
assert api('messages/unread',user)==api('messages/unread',other)==1
for _ in range(2): api(f'messages/{notice}/read',user,method='PUT')
assert not api('messages?unreadOnly=true',user)['total'] and api('messages/unread',other)==1
api(f'admin/announcements/{notice}/withdraw',admin,method='PUT')
assert api('messages/unread',other)==0 and not api('messages',user)['total']
assert api('products/discovery')['hot'][0]['id']==2
api('user/favorites/2',user,method='DELETE')
api('user/history/1',user,method='PUT')
api('user/favorites/3',user,method='PUT')
assert api('products/discovery',user)['personal'][0]['id']==3
assert api('products/discovery',other)['personal'][0]['id']==2
banner=dict(spuId=1,title='手机精选',subtitle='夏日推荐',image=image,sort=2,enabled=True)
api('admin/banners',admin,banner,code=1001)
admin_image=upload(admin,base64.b64decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII='))
banner['image']=admin_image
bid=api('admin/banners',admin,banner)
bid2=api('admin/banners',admin,dict(banner,sort=1,spuId=3,image=''))
slides=api('products/discovery')['banners']
assert [b['id'] for b in slides]==[3,1] and slides[1]['mainImage']==admin_image
api(f'admin/banners/{bid}',admin,dict(banner,enabled=False),'PUT')
api(f'admin/banners/{bid2}',admin,method='DELETE')
assert not api('products/discovery')['banners'] and len(api('admin/banners',admin))==1
api(f'admin/banners/{bid}',admin,method='DELETE')
assert api('products/discovery')['banners']
print('PASS announcement visibility, read isolation, discovery, banner sorting and permissions')
category = api('admin/categories', admin, dict(name='新品', sort=1, parentId=0))
product = dict(categoryId=category, name='样品', status=1, skus=[dict(skuName='红色', stock=4, price=9.95)])
pid = api('admin/products', admin, product)
path = f'admin/products/{pid}'
sku = api(path, admin)['skus'][0]
assert api('admin/products', admin)['total'] == 4
for endpoint in ('admin/inventory','admin/reviews','admin/orders','admin/orders/export','admin/users/export','admin/products/export','admin/statistics/export'):
    api(endpoint,user,code=403)
assert api('admin/inventory?status=1&level=warning',admin)['total']==api('admin/statistics',admin)['totals']['stockAlerts']
assert api('admin/inventory?level=low&productId='+str(pid),admin)['records'][0]['id']==sku['id']
stock=dict(id=sku['id'],originalStock=4,stock=0)
api('admin/inventory',user,dict(changes=[stock]),'PUT',code=403)
api('admin/inventory',admin,dict(changes=[stock,stock]),'PUT',code=1001)
api('admin/inventory',admin,dict(changes=[stock,dict(stock,id=9999999)]),'PUT',code=1001)
assert api(path,admin)['skus'][0]['stock']==4
api('admin/inventory',admin,dict(changes=[stock]),'PUT')
api('admin/inventory',admin,dict(changes=[stock]),'PUT',code=1001)
assert api('admin/inventory?level=empty&productId='+str(pid),admin)['total']==1
api('admin/inventory',admin,dict(changes=[dict(stock,originalStock=0,stock=4)]),'PUT')
api('admin/products/status',admin,dict(ids=[pid,9999999],status=0),'PUT',code=1001)
assert api(path,admin)['product']['status']==1
extra=api('admin/products',admin,dict(product,name='=1+2 & <测试>',skus=[dict(skuName='A',price=2,stock=10),dict(skuName='B',price=2,stock=11)]))
extra_path=f'admin/products/{extra}'
variants=api(extra_path,admin)['skus']
assert api(f'admin/inventory?level=low&productId={extra}',admin)['total']==1
updates=[dict(id=r['id'],originalStock=r['stock'],stock=r['stock']+10) for r in variants]
api('admin/inventory',admin,dict(changes=updates),'PUT')
assert [r['stock'] for r in api(extra_path,admin)['skus']]==[20,21]
for status in (0,1):
    api('admin/products/status',admin,dict(ids=[extra,pid],status=status),'PUT')
    assert api(path,admin)['product']['status']==api(extra_path,admin)['product']['status']==status
assert sheet('admin/products/export?status=1')[1][1]=='=1+2 & <测试>'
api(extra_path,admin,method='DELETE')
assert sheet('admin/products/export?status=1')[1][1]=='样品'
assert len(sheet('admin/users/export?keyword=buyer'))==2
assert len(sheet('admin/statistics/export?days=30'))==31
print('PASS inventory alerts, batch rollback, stale stock, status and exports')
product['skus'][0].update(id=sku['id'], originalStock=4, price=10)
api(path, admin, product, 'PUT')
assert api(f'products/{pid}')['price'] == 10
assert api('products/discovery')['fresh'][0]['id']==pid
new_banner=api('admin/banners',admin,dict(banner,spuId=pid))
api(path, admin, dict(product,status=0), 'PUT')
assert not api('products/discovery')['banners']
assert pid not in [item['id'] for item in api('products/discovery')['hot']]
api(f'products/{pid}', code=3002)
api(path, admin, product, 'PUT')
api(path, admin, dict(product,skus=[dict(product['skus'][0],id=1)]), 'PUT', code=1001)
api(f'admin/categories/{category}', admin, method='DELETE', code=1001)
print('PASS permissions, product and category management')
address = api('addresses', user, dict(receiver='测试', phone='13912345678', province='浙江', city='杭州', district='西湖区', detail='示例路 1 号'))
assert not api('addresses', other)
api(f'addresses/{address}', other, method='DELETE')
assert api('addresses',user)[0]['id'] == address
api('orders', other, dict(skuId=sku['id'], quantity=1, addressId=address, idempotentToken='other'), code=1003)
original=api('store')
config=dict(name='新商城',logo=admin_image,timeoutSeconds=300,freight=6.5)
api('admin/store',user,config,'PUT',code=403)
api('admin/store',admin,dict(config,freight=-1),'PUT',code=1001)
api('admin/store',admin,config,'PUT')
assert api('store')==config
sample=dict(skuId=sku['id'],quantity=1,addressId=address)
assert api('orders/quote',user,sample)['payAmount']==16.5
api('orders',user,dict(sample,expectedPayAmount=10,idempotentToken='freight-stale'),code=1001)
shipping=api('orders',user,dict(sample,expectedPayAmount=16.5,idempotentToken='freight-new'))
assert shipping['freight']==6.5 and shipping['remainSeconds']>280
api('admin/store',admin,original,'PUT')
assert api('orders/'+shipping['orderNo'],user)['remainSeconds']>280
api('orders/'+shipping['orderNo']+'/cancel',user,method='PUT')
print('PASS shop settings, freight calculation, stale quotes and stored payment deadlines')
line = dict(skuId=sku['id'], quantity=2)
api('cart', user, line)
cart_id = api('cart', user)[0]['id']
order = api('orders', user, dict(cartIds=str(cart_id), addressId=address, idempotentToken='first'))
no = order['orderNo']
assert order['payAmount'] == 20 and not api('cart', user)
api('ai/chat', data=dict(message='我现在有什么订单'), code=401)
reply = api('ai/chat/stream', user, dict(message='我现在有什么订单'), stream=True)
assert all(field in reply for field in (no, '待支付', '样品', '红色', '×2', '20.00')), reply
assert '13912345678' not in reply and '示例路' not in reply
assert reply.index('event:delta') < reply.index('event:meta') < reply.index('event:done')
order_key = api('ai/sessions', user)[0]['sessionKey']
order_chat = api(f'ai/sessions/{order_key}/messages', user)
assert [m['role'] for m in order_chat] == ['user','assistant'] and no in order_chat[1]['content']
card = order_chat[1]['orders'][0]
assert card['number']==no and card['status']=='待支付' and card['amount']==20 and '样品' in card['items'],card
assert 'messageId' not in order_chat[0] and 'receiver' not in str(order_chat)
feedback = f"ai/messages/{order_chat[1]['messageId']}/feedback"
api(feedback,other,dict(rating='有帮助'),'PUT',code=1004)
api(feedback,user,dict(rating='任意内容'),'PUT',code=1001)
api(feedback,user,dict(rating='答非所问'),'PUT')
assert api(f'ai/sessions/{order_key}/messages',user)[1]['feedback']=='答非所问'
api(feedback,user,dict(rating='有帮助'),'PUT')
assert api(settings+'/overview',admin)['feedback']==[dict(rating='有帮助',votes=1)]
reply = api('ai/chat', other, dict(message='我现在有什么订单', userId=order['id']))
assert 'orders' not in reply
assert '没有订单' in reply['content'] and no not in reply['content']
reply = api('ai/chat', other, dict(message='查一下订单号' + no))
assert '没有找到' in reply['content'] and no not in reply['content']
api('ai/chat', other, dict(message='查我的订单', sessionKey=order_key), code=1004)
reply = api('ai/chat', user, dict(message='帮我取消订单' + no, sessionKey=order_key))
assert '不能代为操作' in reply['content'] and api('orders/' + no, user)['status'] == 0
api('cart', user, line)
assert api('cart', user)[0]['quantity'] == 2
api(path, admin, product, 'PUT', code=1001)
api(path, admin, method='DELETE', code=1001)
review = dict(orderItemId=order['items'][0]['id'], rating=5, content='好用')
api('reviews', user, review, code=5003)
api('pay/create', user, dict(orderNo=no,payType=2), code=1001)
with ThreadPoolExecutor(2) as pool:
    payments = list(pool.map(lambda _: api('pay/create',user,dict(orderNo=no)),range(2)))
pay = payments[0]
assert pay['payNo'] == payments[1]['payNo']
for _ in range(2):
    api('pay/callback', data=pay)
assert api(f'products/{pid}')['sales'] == 2
reply = api('ai/chat', user, dict(message='待发货的有哪些', sessionKey=order_key))
assert no in reply['content'] and '待发货' in reply['content']
reply = api('ai/chat', user, dict(message='还有待付款的订单吗', sessionKey=order_key))
assert '没有待支付订单' in reply['content'] and no not in reply['content']
assert api(f'admin/orders/{order["id"]}/items', admin)[0]['quantity'] == 2
pending = 'admin/orders/pending-counts'
api(pending, code=401)
api(pending, user, code=403)
assert api(pending,admin)==dict(shipments=1,refunds=0)
api('admin/orders/shipments', user, code=403)
api('admin/orders/refunds', user, code=403)
assert api('admin/orders/shipments?state=0',admin)['records'][0]['orderNo']==no
assert api('admin/orders/refunds',admin)['total']==0
shipment = dict(carrier='示例快递',tracking='TEST-123456')
api(f'admin/orders/{no}/ship',admin,dict(shipment,tracking=''),'PUT',code=1001)
api(f'admin/orders/{no}/ship',admin,shipment,'PUT')
assert api('admin/orders/shipments?state=0',admin)['total']==0
assert api(pending,admin)==dict(shipments=0,refunds=0)
sent=api('admin/orders/shipments?state=1&keyword=TEST-123456',admin)['records'][0]
wait_delivery(lambda: api('messages/unread',user)==1)
inbox=api('messages',user)
assert inbox['total']==1 and inbox['records'][0]['orderNo']==no and shipment['tracking'] in inbox['records'][0]['body']
api('messages/'+str(inbox['records'][0]['id'])+'/read',other,method='PUT')
assert api('messages/unread',user)==1 and api('messages',other)['total']==0
api('messages/read-all',user,method='PUT')
assert api('messages/unread',user)==0
assert sent['tracking']==shipment['tracking'] and sent['orderNo']==no and json.loads(sent['receiverInfo'])['receiver']=='测试'
assert api(f'orders/{no}',user)['fulfillment']['shipments'][0]['tracking']==shipment['tracking']
api(f'orders/{no}/receive', user, method='PUT')
api('reviews', other, review, code=5003)
api('reviews', user, dict(review, rating=6), code=1001)
api('reviews', user, dict(review,images=[image]))
assert api(f'products/{pid}/reviews')['records'][0]['images']==[image]
api('reviews', user, review, code=1006)
assert api(f'orders/{no}', user)['items'][0]['reviewed']
assert api(f'products/{pid}/reviews')['summary']['average'] == 5
review_path='admin/reviews/'+str(api('admin/reviews?state=pending&rating=5',admin)['records'][0]['id'])
api(review_path+'/reply',user,dict(reply='test'),'PUT',code=403)
api(review_path+'/reply',admin,dict(reply='  '),'PUT',code=1001)
api(review_path+'/reply',admin,dict(reply='谢谢反馈'),'PUT')
assert api('admin/reviews?state=pending',admin)['total']==0
api(review_path+'/visibility',admin,dict(hidden=True),'PUT')
assert api('admin/reviews?state=hidden',admin)['total']==1
assert api(f'products/{pid}/reviews')['summary']['total']==0 and not api(f'products/{pid}/reviews')['records']
api('reviews',user,review,code=1006)
api(review_path+'/visibility',admin,dict(hidden=False),'PUT')
assert api(f'products/{pid}/reviews')['records'][0]['reply']=='谢谢反馈'
orders=api('admin/orders?keyword='+no,admin)
assert orders['total']==1 and orders['records'][0]['orderNo']==no
assert json.loads(orders['records'][0]['receiverInfo'])['receiver']=='测试'
day=orders['records'][0]['createTime'][:10]
query=f'?status=3&startDate={day}&endDate={day}&minAmount=20&maxAmount=20'
assert api('admin/orders'+query,admin)['total']==1
assert not api('admin/orders'+query+'&pageNo=2',admin)['records']
assert api('admin/orders?maxAmount=19.99&status=3',admin)['total']==0
api('admin/orders?minAmount=2&maxAmount=1',admin,code=1001)
api('admin/orders?startDate=2026-03-01&endDate=2026-02-01',admin,code=1001)
assert sheet('admin/orders/export'+query)[1][0]==no
assert len(sheet('admin/orders/export?maxAmount=19.99&status=3'))==1
print('PASS merchant replies, visibility, order filters, pagination and XLSX')
stats = api('admin/statistics', admin)
assert stats['trend'][0]['revenue'] == 20 and stats['totals']['toShip'] == 0
assert stats['totals']['revenue'] == 20 and stats['units'] == 2 and stats['top'][0]['units'] == 2
api(path, admin, method='DELETE')
api(f'admin/categories/{category}', admin, method='DELETE')
print('PASS checkout, stock, payment, shipment, reviews, statistics')
reply = api('ai/chat', user, dict(message='查订单' + no, sessionKey=order_key))
assert no in reply['content'] and '已完成' in reply['content'] and '样品' in reply['content']
print('PASS local order list, status, snapshot, read-only access and user isolation')
reply = api('ai/chat/stream', user, dict(message='推荐耳机',sessionKey=order_key), stream=True)
assert '推荐' in reply and '无线降噪耳机' in reply
key = api('ai/sessions', user)[0]['sessionKey']
api(f'ai/sessions/{key}/messages', other, code=1004)
api('ai/chat', other, dict(sessionKey=key, message='你好'), code=1004)
answer = api('ai/chat', user, dict(sessionKey=key, message='还有吗'))
assert answer['sessionKey'] == key
messages = api(f'ai/sessions/{key}/messages', user)
assert messages[1]['orders'][0]['status']=='已完成' and messages[1]['feedback']=='有帮助'
assert messages[-1]['products'][0]['name']=='无线降噪耳机' and 'orders' not in messages[-1]
assert len(messages) == 14 and messages[-1]['tokenCount'] >= 40, messages
api('ai/chat', user, dict(message='我的订单'))
api('ai/chat', user, dict(message='a'*501), code=1001)
api('ai/chat', user, dict(message='限流'), code=7002)
print('PASS simulated AI, product tool, SSE, memory, ownership and rate limit')

shopper = login('variants')
reply = api('ai/chat/stream', shopper, dict(message='轻薄笔记本电脑有什么颜色'), stream=True)
assert '银灰色 5999元 30件' in reply and '深空灰 6499元 20件' in reply, reply
session = api('ai/sessions', shopper)[0]['sessionKey']
reply = api('ai/chat', shopper, dict(sessionKey=session, message='6000 元以内呢？'))
assert reply['content'] == '银灰色 5999元 30件', reply
assert len(reply['products'])==1 and reply['products'][0]['image']
variants=reply['products'][0]['variants']
assert len(variants)==1 and variants[0]['skuId'] and variants[0]['stock']==30 and variants[0]['price']==5999
past=api(f'ai/sessions/{session}/messages',shopper)
assert past[-1]['products']==reply['products'] and past[-1]['messageId']==reply['messageId']
assert len(past[1]['products'][0]['variants'])==2
api('admin/products/status',admin,dict(ids=[3],status=0),'PUT')
assert all('products' not in m for m in api(f'ai/sessions/{session}/messages',shopper))
api('admin/products/status',admin,dict(ids=[3],status=1),'PUT')
print('PASS chat cards, owner-only feedback, vote replacement, history refresh, shelf and budget filtering')
print('PASS product colors, per-SKU prices, stock and budget follow-up')

# A direct purchase expires without payment and must release stock exactly once.
before = api('products/1')['skus'][0]
campaign = dict(title='满 800 减 100',kind='fixed',threshold=800,discount=100,quota=10,
                starts='2020-01-01T00:00:00',ends='2099-01-01T00:00:00')
def publish(**fields):
    api('admin/coupons',admin,dict(campaign,**fields))
    return api('admin/coupons',admin)['records'][0]['id']

fixed = publish()
api(f'coupons/{fixed}/claim',user,{})
instant = dict(skuId=before['id'], quantity=1)
expired = api('orders', user, dict(instant, addressId=address, idempotentToken='timeout',couponId=fixed,points=20))
assert api('benefits',user)['account']['points']==0 and api('benefits',user)['couponCount']==0
assert api('products/1')['skus'][0]['stock'] == before['stock'] - 1
for _ in range(22):
    if api('orders/' + expired['orderNo'], user)['status'] == 4:
        break
    time.sleep(1)
else:
    raise AssertionError('Unpaid order did not expire')
assert api('products/1')['skus'][0]['stock'] == before['stock']
assert api('orders?status=3', user)[0]['items'][0]['reviewed']
assert api('admin/statistics', admin)['totals']['revenue'] == 20
assert api('benefits',user)['account']['points']==20 and api('benefits',user)['couponCount']==1
assert api('orders/'+expired['orderNo'],user)['fulfillment']['benefits']['reversed']==1
print('PASS unpaid timeout, stock, coupon and points release and order history')

# Refunding never accepts client totals, and a stale decision cannot approve a newer request.
addr = dict(receiver='示例',phone='13812345678',province='浙江',city='杭州',district='西湖区',detail='示例路 2 号')
api(f'addresses/{address}',other,addr,'PUT',code=2006)
api(f'addresses/{address}',user,addr,'PUT')
api(f'addresses/{address}/default',user,method='PUT')
assert api('addresses',user)[0]['isDefault']==1
assert api('user/summary',user)
buyer=api('admin/users?keyword=buyer',admin)['records'][0]
assert buyer['nickname']=='小优' and 'password' not in buyer
assert api(f'admin/users/{buyer["id"]}/orders',admin)
api('admin/users',user,code=403)
admin_id=api('user/info',admin)['id']
api(f'admin/users/{admin_id}/status',admin,dict(status=1),'PUT',code=2001)
uid=api('user/info',other)['id']
for status in [1,0]:
    api(f'admin/users/{uid}/status',admin,dict(status=status),'PUT')
    api('user/info',other,code=401)
    if status: api('auth/login',data=dict(username='second',password='test-pass'),code=2004)
other=api('auth/login',data=dict(username='second',password='test-pass'))['token']
api('user/password',other,dict(currentPassword='wrong',newPassword='new-test-pass'),'PUT',code=2003)
api('user/password',other,dict(currentPassword='test-pass',newPassword='new-test-pass'),'PUT')
api('user/info',other,code=401)
other=api('auth/login',data=dict(username='second',password='new-test-pass'))['token']
print('PASS addresses, admin user management, disable and password session revocation')

original=api('products/1')
for stage in (1,2,3):
    refund_no=api('orders',user,dict(skuId=before['id'],quantity=2,addressId=address,idempotentToken='refund'+str(stage)))['orderNo']
    uri='orders/'+refund_no
    apply=uri+'/refund'
    payment=api('pay/create',user,dict(orderNo=refund_no))
    api('pay/callback',data=payment)
    if stage>=2: api('admin/'+uri+'/ship',admin,shipment,'PUT')
    if stage==3: api(uri+'/receive',user,method='PUT')
    reason=dict(reason='示例退款')
    assert api(uri,user)['refundable']
    api(apply,other,reason,code=1003)
    api(apply,user,dict(reason=' '),code=1001)
    api(apply,user,reason)
    api(apply,user,reason,code=5003)
    assert api(uri,user)['status']==6 and not api(uri,user)['refundable']
    api('admin/'+uri+'/ship',admin,shipment,'PUT',code=5003)
    api(uri+'/receive',user,method='PUT',code=5003)
    assert api('admin/statistics',admin)['totals']['revenue']>20
    request=api('admin/'+uri+'/fulfillment',admin)['refunds'][0]
    decision='admin/'+apply+'/'+str(request['id'])
    queue=api('admin/orders/refunds?state=0&keyword='+refund_no,admin)
    assert api(pending,admin)==dict(shipments=0,refunds=1)
    assert queue['total']==1 and queue['records'][0]['refundId']==request['id']
    assert queue['records'][0]['reason']==reason['reason']
    assert request['priorStatus']==stage and request['decision']==0
    api(decision,admin,dict(approve=False,reply=''),'PUT',code=5003)
    api(decision,admin,dict(approve=False,reply='需要补充信息'),'PUT')
    assert api(pending,admin)==dict(shipments=int(stage==1),refunds=0)
    assert api(uri,user)['status']==stage
    api(apply,user,reason)
    api(decision,admin,dict(approve=True,returned=True),'PUT',code=5003)
    decision='admin/'+apply+'/'+str(api(uri,user)['fulfillment']['refunds'][0]['id'])
    if stage>1: api(decision,admin,dict(approve=True),'PUT',code=5003)
    def approve(_):
        return api(decision,admin,dict(approve=True,returned=stage>1),'PUT',code=(0,5003))
    with ThreadPoolExecutor(2) as pool:
        assert sorted(pool.map(approve, range(2))) == [0,5003]
    api('pay/callback',data=payment)  # 退款后收到旧支付回调不能重复扣库存
    assert api(uri,user)['status']==5 and api('pay/status/'+refund_no,user)['status']==3
    history=api('admin/orders/refunds?keyword='+refund_no,admin)['records']
    assert [r['decision'] for r in history]==[1,2] and history[1]['reply']=='需要补充信息'
    assert api(pending,admin)==dict(shipments=0,refunds=0)
    assert api('admin/orders/refunds?state=0',admin)['total']==0
    assert api('admin/orders/refunds?state=2&keyword='+refund_no,admin)['total']==1
    assert api('admin/orders/shipments?state=1&keyword='+refund_no,admin)['total']==int(stage>1)
    assert api('products/1')['sales']==original['sales']
    assert api('products/1')['skus'][0]['stock']==before['stock']
    assert api('admin/statistics',admin)['totals']['revenue']==20
print('PASS refund rejection, reapplication, concurrent approval, payment, stock and sales for three stages')

for length in [7,30]:
    period=api('admin/statistics/period?days='+str(length),admin)
    assert len(period['trend'])==length and period['top'][0]['units']==2
    today=period['trend'][-1]
    assert today['revenue']==20 and today['refunds']==3 and today['buyers']==3, today
    assert today['refunded']==6*before['price']
wait_delivery(lambda: api('messages/unread',user)==8)
msgs=api('messages?unreadOnly=true',user)
assert len([m for m in msgs['records'] if m['kind']=='refund'])==6 and msgs['total']==8
assert api('messages/unread',other)==0
logs=api('admin/logs?keyword='+refund_no,admin)
assert logs['total']==3 and all(row['actor']=='admin' for row in logs['records'])
assert all(shipment['tracking'] not in str(row) for row in logs['records'])
assert api('admin/logs?pageNo=2',admin)['records']
print('PASS shipping and refund notices, audit trail, seven and thirty day statistics')

api('coupons',code=401)
api('benefits',code=401)
api('admin/coupons',user,code=403)
api('admin/benefits/1',user,code=403)
for bad in [dict(kind='percent',discount=100),dict(ends='2021-01-01T00:00:00'),dict(quota=0)]:
    api('admin/coupons',admin,dict(campaign,**bad),code=1001)
future=publish(starts='2098-01-01T00:00:00')
api(f'coupons/{future}/claim',user,{},code=1001)
last=publish(quota=1,threshold=99999)
with ThreadPoolExecutor(2) as pool:
    assert sorted(pool.map(lambda token: api(f'coupons/{last}/claim',token,{},code=(0,1001)),[user,other]))==[0,1001]
    assert sorted(pool.map(lambda _: api('benefits/check-in',user,{},code=(0,1001)),range(2)))==[0,1001]
assert api('admin/coupons',admin)['records'][0]['claimed']==1
assert api('benefits',user)['account']==dict(points=30,growth=20,checkedIn=True)
assert not api('benefits',other)['account']['points']
percent=publish(title='八五折',kind='percent',discount=85)
grant=f'admin/coupons/{percent}/grant/{buyer["id"]}'
api(grant,user,{},code=403)
api(grant,admin,{})
api(grant,admin,{},code=1001)
wait_delivery(lambda: api('messages',user)['records'][0]['kind']=='coupon')
assert api('messages',user)['records'][0]['kind']=='coupon' and api('messages',other)['total']==0
assert len([m for m in api('messages',user)['records'] if m['kind']=='coupon'])==1
assert api('admin/logs',admin)['records'][0]['action']=='定向发券'
assert api('admin/coupons',admin)['records'][0]['claimed']==1
assert any(c['id']==percent and c['usageState']=='可使用' for c in api('coupons?mine=true',user)['records'])
api(f'admin/coupons/{percent}',admin,dict(enabled=False),'PUT')
api(f'coupons/{percent}/claim',other,{},code=1001)
api('orders/quote',other,dict(instant,couponId=percent),code=1001)
assert not any(c['id']==percent for c in api('coupons',other)['records'])
for invalid in [dict(couponId=last),dict(points=-1),dict(points=31)]:
    api('orders/quote',user,dict(instant,**invalid),code=1001)
print('PASS coupon validation, targeting, concurrent claims, account isolation and daily check-in')

api('cart',user,instant)
cart_row=next(x for x in api('cart',user) if x['skuId']==instant['skuId'])
cart_choice=dict(cartIds=str(cart_row['id']),couponId=percent,points=30)
price=api('orders/quote',user,cart_choice)
assert price['payAmount']==3398.85 and price['maxPoints']==30 and price['couponDiscount']==599.85,price
api('orders',user,dict(cart_choice,expectedPayAmount=1,idempotentToken='stale',addressId=address),code=1001)
assert api('products/1')['skus'][0]['stock']==before['stock'] and api('benefits',user)['account']['points']==30
purchase=api('orders',user,dict(cart_choice,expectedPayAmount=3398.85,idempotentToken='cart2',addressId=address))
assert purchase['payAmount']==3398.85 and purchase['totalAmount']==3999
api('orders/quote',user,dict(instant,couponId=percent),code=1001)
api('orders/'+purchase['orderNo']+'/cancel',user,method='PUT')
assert api('benefits',user)['account']['points']==30
assert api('orders/quote',user,dict(instant,couponId=percent))['couponDiscount']==599.85
with ThreadPoolExecutor(2) as pool:
    assert sorted(pool.map(lambda i: api('orders',user,dict(instant,points=30,addressId=address,idempotentToken='race'+str(i)),code=(0,1001)),range(2)))==[0,1001]
assert api('benefits',user)['account']['points']==0
api('orders/'+api('orders?status=0',user)[0]['orderNo']+'/cancel',user,method='PUT')
print('PASS price preview, stale quote rollback, cart checkout, concurrent redemption and manual cancellation')

def complete(choice,key):
    order=api('orders',user,dict(choice,addressId=address,idempotentToken=key))
    no=order['orderNo']
    pay=api('pay/create',user,dict(orderNo=no))
    assert pay['amount']==order['payAmount']
    for _ in range(2): api('pay/callback',data=pay)
    api('admin/orders/'+no+'/ship',admin,shipment,'PUT')
    api('orders/'+no+'/receive',user,method='PUT')
    api('orders/'+no+'/receive',user,method='PUT',code=5003)
    return no

def refund(no,approve):
    path='orders/'+no
    api(path+'/refund',user,reason)
    request=api(path,user)['fulfillment']['refunds'][0]
    api('admin/'+path+'/refund/'+str(request['id']),admin,dict(approve=approve,returned=True,reply='已核对'),'PUT')

first=complete(instant,'gold')
member=api('benefits',user)
assert member['tier']['percent']==90 and member['account']['points']==4029
high=publish(threshold=3800)
api(f'coupons/{high}/claim',user,{})
api('orders/quote',user,dict(instant,couponId=high),code=1001)
small=publish(threshold=0,discount=3598.10)
api(f'coupons/{small}/claim',user,{})
assert api('orders/quote',user,dict(instant,couponId=small))['maxPoints']==20
choice=dict(instant,couponId=fixed,points=4000)
price=api('orders/quote',user,choice)
assert price['payAmount']==3459.1 and price['memberDiscount']==399.9 and price['couponDiscount']==100
second=complete(choice,'stack')
snapshot=api('admin/orders/'+second+'/fulfillment',admin)['benefits']
assert snapshot['earned']==3459 and snapshot['pointsUsed']==4000 and snapshot['couponTitle']==campaign['title']
refund(second,False)
assert api('benefits',user)['account']['points']==3488
api('orders/quote',user,dict(instant,couponId=fixed),code=1001)
refund(first,True)
assert api('benefits',user)['account']['points']==-511
assert api('orders/quote',user,instant)['maxPoints']==0
refund(second,True)
member=api('admin/benefits/'+str(buyer['id']),admin)
assert member['account']==dict(points=30,growth=20,checkedIn=True) and member['tier']['percent']==100
assert member['records'][0]['reason']=='退款扣回赠分' and member['records'][1]['pointsDelta']==4000
assert api('orders/quote',user,dict(instant,couponId=fixed))['couponDiscount']==100
assert api('admin/statistics',admin)['totals']['revenue']==20
assert api('products/1')['skus'][0]['stock']==before['stock']
print('PASS membership, stacked discounts, pay, refund rejection, spent reward reversal and downgrade')

# 20 existing growth + 499 = silver. Apply the 95% rate before checking the coupon threshold.
earbuds=dict(skuId=api('products/2')['skus'][0]['id'],quantity=1)
silver=complete(earbuds,'silver')
assert api('benefits',user)['tier']['percent']==95
assert api('orders/quote',user,earbuds)['payAmount']==474.05
cap=publish(threshold=0,discount=500)
api(f'coupons/{cap}/claim',user,{})
minimum=api('orders/quote',user,dict(earbuds,couponId=cap))
assert minimum['payAmount']==0.01 and minimum['maxPoints']==0
with ThreadPoolExecutor(2) as pool:
    def redeem(i):
        return api('orders',user,dict(earbuds if i else instant,couponId=cap,addressId=address,idempotentToken='one-coupon'+str(i)),code=(0,1001))
    assert sorted(pool.map(redeem,range(2)))==[0,1001]
api('orders/'+api('orders?status=0',user)[0]['orderNo']+'/cancel',user,method='PUT')
refund(silver,True)
assert api('benefits',user)['tier']['percent']==100
print('PASS silver tier, minimum payable amount and concurrent coupon redemption')


def text_pdf():
    stream = b'BT /F1 12 Tf 45 120 Td (Store policy) Tj ET'
    objects = [b'<< /Type /Catalog /Pages 2 0 R >>',b'<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
               b'<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 300] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>',
               b'<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
               b'<< /Length %d >>\nstream\n'%len(stream) + stream + b'\nendstream']
    pdf = b'%PDF-1.4\n'
    xref = b'xref\n0 6\n0000000000 65535 f \n'
    for i,obj in enumerate(objects,1):
        xref += b'%010d 00000 n \n'%len(pdf)
        pdf += b'%d 0 obj\n'%i + obj + b'\nendobj\n'
    return pdf + xref + b'trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n%d\n%%%%EOF\n'%len(pdf)


def knowledge():
    path='admin/knowledge'
    api(path,code=401)
    api(path,user,code=403)
    [legacy]=api(path,admin)
    library=f"{path}/{legacy['id']}"
    faq,restored=api(library+'/documents',admin)['records']
    assert faq['chunkCount']==8
    status=library+'/index'
    before=api(status,admin)
    assert before['indexed']==8
    doc_path=f"{path}/documents/{faq['id']}"
    keyword=dict(mode='KEYWORD',query='买了东西不喜欢怎么办？',topK=3)
    hits=api(library+'/search',admin,keyword)
    assert hits[0]['seq']==3,hits
    api(doc_path+'/resplit',user,{},code=403)
    api(doc_path+'/resplit',admin,{})
    for _ in range(60):
        if api(library+'/documents',admin)['records'][0]['status']=='READY': break
        time.sleep(.2)
    after=api(status,admin)
    assert after['snapshot']!=before['snapshot'] and after['indexed']==0 and after['eligible']==38,after
    parts=[c['content'] for i in (1,2,3) for c in api(doc_path+f'/chunks?pageNo={i}',admin)['records']]
    assert len(parts)==37 and all(p.startswith('## ') and p.count('**')==2 and len(p)<=500 for p in parts)
    assert '怎么申请退款' in api(library+'/search',admin,keyword)[0]['content']
    print('PASS legacy FAQ resplit 8 -> 37, original query, snapshot change and stale vector removal')
    assert restored['status']=='READY' and restored['chunkCount']==1
    assert api(f"{path}/documents/{restored['id']}/chunks",admin)['records'][0]['content']=='restored'
    api(f"{path}/{legacy['id']}",admin,method='DELETE')
    base_data=dict(name='物流政策',description='配送',enabled=True)
    api(path,admin,dict(base_data,name=' '),code=1001)
    key=api(path,admin,base_data)
    api(path,admin,base_data,code=1001)
    library=f'{path}/{key}'
    api(library,admin,dict(base_data,name='售后规则',enabled=False),'PUT')
    assert not api(path,admin)[0]['enabled'] and api(path,admin)[0]['name']=='售后规则'
    docs=library+'/documents'
    def send(name,content,code=0):
        return upload(admin,content,code,docs,name,'application/octet-stream')
    def doc(i): return f'{path}/documents/{i}'
    def chunks(i,page=1): return api(doc(i)+f'/chunks?pageNo={page}',admin)['records']
    def finished():
        for _ in range(100):
            rows=api(docs,admin)['records']
            if all(r['status'] in ('READY','FAILED') for r in rows): return {r['id']:r for r in rows}
            time.sleep(.3)
        raise AssertionError('knowledge queue did not drain')
    send('wrong.exe',b'hello',1001)
    send('empty.txt',b'',1001)
    send('large.txt',b'a'*(3*1024*1024+1),1001)
    text='甲'*499+'📦'+'乙'*7100+'末尾'
    txt=send('物流.txt',text.encode('utf-8-sig'))
    md=send('returns.md',('# 规则\r\n'+'可退换。'*100+'仅限正品'*75).encode())
    word=BytesIO()
    with ZipFile(word,'w') as z:
        z.writestr('word/document.xml','''<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
        <w:body><w:p><w:r><w:t>退货</w:t></w:r></w:p><w:p><w:r><w:t>七天内</w:t></w:r></w:p></w:body></w:document>''')
    docx=send('word.docx',word.getvalue())
    pdf=send('policy.pdf',text_pdf())
    bad=send('bad.pdf',b'not-a-pdf')
    binary=send('binary.md',b'abc\0xyz')
    old=send('invalid.doc',b'invalid word')
    blank=send('blank.txt',b' \r\n')
    long_text=send('long.txt',b'x'*500001)
    rows=finished()
    assert len(rows)==9 and all('source' not in r for r in rows.values())
    assert set(rows[txt])=={'id','filename','fileSize','enabled','status','errorMessage','charCount','chunkCount','created'}
    assert rows[txt]['errorMessage'] is None and isinstance(rows[txt]['created'],str)
    assert api(docs+'?pageNo=2',admin)=={'records':[], 'total':9}
    assert rows[txt]['filename']=='物流.txt' and rows[txt]['charCount']==len(text),rows[txt]
    assert all(rows[i]['status']=='READY' for i in [txt,md,docx,pdf]),rows
    assert all(rows[i]['status']=='FAILED' and rows[i]['errorMessage'] for i in [bad,binary,old,blank,long_text]),rows
    pieces=chunks(txt)+chunks(txt,2)
    assert len(pieces)==rows[txt]['chunkCount']>15 and pieces[15]['seq']==16
    assert all(len(p['content'])<=500 for p in pieces) and pieces[0]['content'].endswith('📦')
    assert pieces[0]['content']+''.join(p['content'][50:] for p in pieces[1:])==text
    assert chunks(md)[0]['content'].endswith('。') and chunks(docx)[0]['content']=='退货\n七天内'
    assert chunks(pdf)[0]['content']=='Store policy'
    assert api(path,admin)[0]['chunkCount']==sum(r['chunkCount'] for r in rows.values())
    api(doc(txt)+'/chunks',user,code=403)
    api(doc(txt),admin,dict(enabled=False),'PUT')
    assert not finished()[txt]['enabled']
    api(doc(txt),admin,dict(enabled=True),'PUT')
    assert finished()[txt]['enabled']
    api(doc(txt)+'/retry',admin,{},code=1001)
    api(doc(bad)+'/retry',admin,{})
    assert finished()[bad]['status']=='FAILED'
    api(doc(txt),admin,method='DELETE')
    api(doc(txt)+'/chunks',admin,code=1004)
    assert api(path,admin)[0]['documentCount']==8
    send('queued.md',b'pending task')
    api(library,admin,method='DELETE')
    assert not api(path,admin)
    api(doc(pdf)+'/chunks',admin,code=1004)
    assert api('admin/logs?keyword=returns.md',admin)['total']==0
    print('PASS knowledge permissions, CRUD, text/PDF/DOCX parsing, Unicode chunks, retry, flags and deletion')


knowledge()


def knowledge_search():
    root='admin/knowledge'
    library=dict(name='向量检索测试',enabled=True)
    path=root+'/'+str(api(root,admin,library))
    status=path+'/index'
    search=path+'/search'
    docs=path+'/documents'
    def doc(i): return f'{root}/documents/{i}'
    def put(name,text): return upload(admin,text.encode(),0,docs,name,'application/octet-stream')
    def state(): return api(status,admin)
    def wait_for(fn):
        for _ in range(120):
            if fn(): return
            time.sleep(.2)
        raise AssertionError(state())
    def parsed(): wait_for(lambda: all(r['status']=='READY' for r in api(docs,admin)['records']))
    config=dict(kind='EMBEDDING',label='知识库模型',model='duplicate',endpoint='http://127.0.0.1:18493',
                apiKey='mock-managed',temperature=0,maxTokens=512,timeoutSeconds=5,inputRate=10,outputRate=0,enabled=True)
    pid=api(models,admin,config)['profiles'][-1]['id']
    model_path=f'{models}/{pid}'
    def change(**kwargs):
        config.update(kwargs)
        api(model_path,admin,dict(config,apiKey=''),'PUT')
    def build(): return dict(profileId=pid,endpoint=config['endpoint'],model=config['model'],snapshot=state()['snapshot'])
    def query(**kwargs):
        params=dict(indexId=state()['indexId'],query='邮寄费用',topK=3,minScore=0.1)
        params.update(kwargs)
        return params
    api(status,user,code=403)
    api(status,user,{},code=403)
    api(search,user,{},code=403)
    assert state()['status']=='NONE'
    api(status,admin,build(),code=1001)
    freight=put('运费.txt','运费满百免邮')
    hidden=put('草稿.txt','禁止发送')
    parsed()
    api(doc(hidden),admin,dict(enabled=False),'PUT')
    stale=build()
    put('退货.txt','退货'*30000)
    delivery=put('配送.md','配送需要两天')
    parsed()
    assert state()['eligible']>128
    api(status,admin,stale,code=1001)
    for change_set in (dict(profileId=None),dict(profileId=1),dict(endpoint='https://changed.invalid')):
        api(status,admin,dict(build(),**change_set),code=1001)
    change(enabled=False)
    api(status,admin,build(),code=1001)
    change(enabled=True)
    assert not api(settings+'/calls?knowledge=true',admin)['total']
    api(status,admin,build())
    wait_for(lambda: state()['status']=='FAILED')
    assert '向量' in state()['errorMessage'] and state()['completed']==0
    api(search,admin,query(),code=1001)
    change(model='semantic')
    request=build()
    api(status,admin,request)
    api(status,admin,request,code=1001)
    wait_for(lambda: state()['status']=='READY')
    ready=state()
    assert ready['dimensions']==2 and ready['completed']==ready['eligible']==ready['indexed'] and ready['compatible'],ready
    hits=api(search,admin,query())
    assert [h['documentId'] for h in hits]==[freight,delivery] and hits[0]['content']=='运费满百免邮',hits
    assert hits[0]['score']==1 and abs(hits[1]['score']-.6)<.0001 and hits[1]['seq']==1
    assert api(search,admin,query(minScore=.8))==hits[:1]==api(search,admin,query(topK=1))
    assert [h['seq'] for h in api(search,admin,query(query='办理退货',topK=2))]==[1,2]
    for opts in (dict(query=' '),dict(topK=11),dict(minScore=1.1),dict(indexId=999999),dict(query='维度错误'),dict(query='零向量')):
        api(search,admin,query(**opts),code=1001)
    api(doc(freight),admin,dict(enabled=False),'PUT')
    assert api(search,admin,query(minScore=.9))==[]
    api(doc(freight),admin,dict(enabled=True),'PUT')
    assert api(search,admin,query())==hits
    api(doc(freight),admin,method='DELETE')
    assert api(search,admin,query())==hits[1:]
    api(doc(hidden),admin,dict(enabled=True),'PUT')
    assert state()['eligible']==state()['indexed']+1
    api(path,admin,dict(library,enabled=False),'PUT')
    api(search,admin,query(),code=1001)
    api(status,admin,build(),code=1001)
    api(path,admin,library,'PUT')
    calls=settings+'/calls?knowledge=true'
    n=api(calls,admin)['total']
    change(model='different')
    assert not state()['compatible']
    api(search,admin,query(),code=1001)
    api(model_path,admin,method='DELETE')
    api(search,admin,query(),code=1001)
    assert api(calls,admin)['total']==n==api(settings+'/overview?knowledge=true',admin)['today']['calls']
    assert {r['scene'] for r in api(calls,admin)['records']}=={'SEARCH','INDEX'}
    assert api(calls+'&outcome=FAILED',admin)['total']==3
    assert all(r['scene'] in ('PRIMARY','BACKUP') for r in api(settings+'/calls',admin)['records'])
    assert not api('admin/logs?keyword='+quote('邮寄费用'),admin)['total']
    api(path,admin,method='DELETE')
    api(status,admin,code=1004)
    print('PASS knowledge snapshots, vector validation, retry, paged cosine search, visibility, model drift and billing')


knowledge_search()


def agent_tools(center):
    endpoint='admin/agents/tools/test'
    api(endpoint,user,{},code=403)
    api(endpoint,data={},code=401)
    tools={tool['key']:tool for tool in center['tools']}
    assert set(tools)=={'searchProducts','getProductDetail','checkStock','compareProducts','getAvailableCoupons','calculateOrderPrice'}
    for t in tools.values():
        schema=t['inputSchema']
        assert schema['type']=='object' and schema['properties'] and 'userId' not in schema['properties']
    schema=tools['calculateOrderPrice']['inputSchema']
    assert schema['required']==['items'] and schema['properties']['items']['items']['type']=='object',schema
    assert tools['searchProducts']['inputSchema']['required']==['keyword'],tools['searchProducts']
    def run(tool,code=0,**args):
        r=api(endpoint,admin,dict(tool=tool,arguments=args))
        assert r['tool']==tool and r['elapsedMs']>=0 and r['success']==(code==0) and r['code']==code,r
        if code: assert r['message'] and not r.get('output')
        return r.get('output')
    run('deleteOrder',1003)
    run('searchProducts',1001,keyword=' ')
    run('searchProducts',1001,keyword=42)
    run('searchProducts',1001,keyword='耳机',maxPrice=1.234)
    assert run('searchProducts',keyword='耳机',maxPrice=498)==[]
    laptop=run('searchProducts',keyword='笔记本',maxPrice=6000)[0]
    assert laptop['spuId']==3 and laptop['minPrice']==5999 and len(laptop['variants'])==1
    a=laptop['variants'][0]['skuId']
    phone=run('getProductDetail',spuId=2)
    b=phone['variants'][0]['skuId']
    assert phone['name']=='无线降噪耳机' and phone['variants'][0]['price']==499
    assert run('checkStock',skuId=a)['enough'] and not run('checkStock',skuId=a,quantity=31)['enough']
    for args in [dict(skuId=a,userId=1),dict(skuId='5'),dict(skuId=a,quantity=1.2),dict(skuId=a,quantity=0)]:
        run('checkStock',1001,**args)
    run('checkStock',3003,skuId=999999)
    run('compareProducts',1001,skuIds=[b,b])
    run('compareProducts',1001,skuIds=[a])
    comparison=run('compareProducts',skuIds=[a,b])
    assert [v['variant']['skuId'] for v in comparison]==[a,b] and comparison[0]['aboveLowest']==5500
    price='calculateOrderPrice'
    items=[dict(skuId=a,quantity=1),dict(skuId=b,quantity=1)]
    for bad in [[],[None],[items[0]]*2,[dict(items[0],price=1)],[dict(skuId=a)],[dict(skuId=a,quantity=100)]]:
        run(price,1001,items=bad)
    run(price,1001,items=items,userId=buyer['id'])
    run(price,1001,items=items,budget=-1)
    run(price,5002,items=[dict(skuId=a,quantity=31)])
    api('admin/products/status',admin,dict(ids=[3],status=0),'PUT')
    try:
        run('getProductDetail',3001,spuId=3)
        run('checkStock',3003,skuId=a)
        run('compareProducts',3003,skuIds=[a,b])
        run(price,3002,items=items)
        assert not run('searchProducts',keyword='笔记本')
    finally: api('admin/products/status',admin,dict(ids=[3],status=1),'PUT')
    original=api('store')
    try:
        api('admin/store',admin,dict(original,freight=6),'PUT')
        q=run(price,items=items,budget=6500)
        assert q['totalAmount']==6498 and q['payAmount']==6504 and q['overBudget']==4 and not q['withinBudget'],q
        assert run(price,items=items,budget=6504)['withinBudget']
        api('admin/store',admin,dict(original,freight=0),'PUT')
        q=run(price,items=items,budget=6500)
        assert q['payAmount']==6498 and q['withinBudget'] and q['overBudget']==0
    finally: api('admin/store',admin,original,'PUT')
    own=publish(title='导购试算券',threshold=6000)
    api(f'coupons/{own}/claim',admin,{})
    api('benefits/check-in',admin,{})
    def snapshot(): return [api(path,admin) for path in ['benefits','cart','products/3','coupons?mine=true']]
    state=snapshot()
    assert run('getAvailableCoupons',items=[items[1]])['count']==0
    coupons=run('getAvailableCoupons',items=items)
    assert coupons['count']==1 and coupons['coupons'][0]['id']==own and coupons['coupons'][0]['saving']==100
    run(price,1001,items=items,couponId=percent)
    run(price,1001,items=items,points=11)
    q=run(price,items=items,couponId=own,points=10)
    assert q['payAmount']==6397.90 and q['couponDiscount']==100 and q['pointsDiscount']==.1
    assert not {'balance','userId','coupons'}.intersection(q) and state==snapshot()
    print('PASS six tools, typed schemas, SKU visibility, stock, 6504 vs 6498, owned benefits and read-only previews')


def agent_center(index_id, embedding_id):
    root='admin/agents'
    api(root,code=401)
    api(root,user,code=403)
    api(root,user,{},code=403)
    center=api(root,admin)
    assert center['agents']==[] and center['knowledge']['indexId']==index_id
    agent_tools(center)
    assert not any(k in str(center) for k in ('encryptedKey','endpoint','apiKey','mock-managed'))
    assert not any(m['ref'].startswith(str(embedding_id)+':') for m in center['models'])
    calls=settings+'/calls?knowledge=true'
    before=api(calls,admin)['total']
    config=dict(name='导购',description='选购商品',avatar='shop',prompt='agent-only-private-prompt',
                modelRef=center['models'][0]['ref'],indexId=index_id,tools=['searchProducts'],
                maxSteps=6,maxTokens=2048,timeoutSeconds=30)
    for bad in [dict(name=' '),dict(avatar='bad'),dict(maxSteps=13),dict(timeoutSeconds=0),dict(maxTokens=32769),
                dict(modelRef='unknown'),dict(indexId=index_id+123),dict(tools=['refund']),dict(tools=['searchProducts']*2)]:
        api(root,admin,dict(config,**bad),code=1001)
    all_tools=dict(config,tools=[t['key'] for t in center['tools']])
    quote_call=dict(tool='calculateOrderPrice',arguments=dict(items=[dict(skuId=5,quantity=1)],budget=5999))
    check=api(root+'/preview',admin,dict(config=all_tools,call=quote_call))['execution']
    assert check['success'] and check['output']['withinBudget'] and check['output']['payAmount']==5999
    api(root+'/preview',admin,dict(config=all_tools,call=quote_call,keyword='耳机'),code=1001)
    path=root+'/'+str(api(root,admin,dict(config,modelRef=None)))
    def read(): return api(root,admin)['agents'][0]
    def change(rev): return dict(revision=rev)
    def debug(v): return dict(version=v,keyword='耳机')
    assert read()['published']==0 and not read()['enabled']
    api(path+'/enabled',admin,dict(revision=1,enabled=True),'PUT',code=1001)
    api(path+'/publish',admin,change(1),code=1001)
    api(root+'/preview',admin,dict(config=dict(config,tools=[]),keyword='耳机'),code=1001)
    preview=api(root+'/preview',admin,dict(config=config,keyword='耳机'))
    assert preview['version']==0 and preview['products'][0]['name']=='无线降噪耳机'
    api(path,admin,dict(revision=1,config=config),'PUT')
    api(path,admin,dict(revision=1,config=config),'PUT',code=1001)
    with ThreadPoolExecutor(2) as pool:
        results=list(pool.map(lambda _:api(path+'/publish',admin,change(2),code=(0,1001)),range(2)))
    assert sorted(results)==[0,1001] and read()['revision']==3 and not read()['changed']
    api(path+'/debug',admin,debug(1),code=1001)
    api(path+'/enabled',admin,dict(revision=3,enabled=True),'PUT')
    second=dict(config,tools=[],name='售后')
    api(path,admin,dict(revision=4,config=second),'PUT')
    assert read()['changed'] and read()['publishedName']=='导购'
    assert api(path+'/debug',admin,debug(1))['config']==config
    search_call=dict(tool='searchProducts',arguments=dict(keyword='耳机'))
    allowed=api(path+'/debug',admin,dict(version=1,call=search_call))['execution']
    assert allowed['success'] and allowed['output'][0]['spuId']==2
    assert api(root+'/preview',admin,dict(config=second,call=search_call))['execution']['code']==1003
    assert api(path+'/debug',admin,dict(version=1,call=dict(tool='checkStock',arguments=dict(skuId=1))))['execution']['code']==1003
    api(path+'/publish',admin,change(5))
    api(path+'/publish',admin,change(6),code=1001)
    api(path+'/debug',admin,debug(1),code=1001)
    api(path+'/debug',admin,debug(2),code=1001)
    assert api(path+'/debug',admin,dict(version=2,call=search_call,config=config))['execution']['code']==1003
    assert api(path+'/debug',admin,dict(version=2))['config']==second
    api(path+'/rollback/1',admin,change(6))
    assert read()['draft']==second and read()['changed'] and read()['published']==3
    assert api(path+'/debug',admin,debug(3))['config']==config
    assert api(path+'/debug',admin,dict(version=3,call=search_call))['execution']['success']
    versions=api(path+'/versions',admin)
    assert [v['version'] for v in versions]==[3,2,1] and versions[0]['restoredFrom']==1
    assert api(path+'/versions?before=2',admin)==versions[2:]
    assert not api('admin/logs?keyword=agent-only-private-prompt',admin)['total']
    assert api('admin/logs?module='+quote('智能体'),admin)['total']==7
    assert api(calls,admin)['total']==before
    api(path+'?revision=7',admin,method='DELETE',code=1001)
    print('PASS Agent permissions, draft, concurrent publication, snapshots, rollback, tool gates and local debug')
    return path


runs='admin/agents/executions'


def execution_trace(result,guide):
    mid=result['messageId']
    path=f'{runs}/{mid}'
    api(runs,code=401)
    api(path,user,code=403)
    api(runs,user,code=403)
    api(runs+'/99999999',admin,code=1004)
    api(runs+'?result=all',admin,code=1001)
    api(runs+'?days=-1',admin,code=1001)
    assert 'events' not in str(result)
    data=api(path,admin)
    assert data['agentId']==guide['id'] and data['version']==1 and data['reason']=='DONE' and not data['legacy'],data
    assert data['totalTokens']==160 and data['rounds']==4 and data['tools']==4
    assert [(e['kind'],e['round']) for e in data['events']]==[('MODEL',1),('TOOL',1),('TOOL',1),('MODEL',2),('TOOL',2),('MODEL',3),('TOOL',3),('MODEL',4)]
    assert all(e['outcome']=='SUCCESS' and e['elapsedMs']>=0 for e in data['events'])
    assert data['events'][0]['inputTokens']==30 and data['events'][0]['outputTokens']==10
    assert not any(k in str(data) for k in ['private-guide','预算6500','mock-managed','endpoint','arguments','skuId','userId','sessionKey','snapshot'])
    listing=api(f"{runs}?agent={guide['id']}&id={mid}&result=DONE&days=1&plan=PENDING",admin)
    assert listing['total']==1 and not listing['records'][0].get('events'),listing
    assert not api(f'{runs}?result=STOPPED&id={mid}',admin)['total']
    print('PASS admin execution timeline, filters, permissions, usage and data minimization')


def cart_plans(guide,toggle):
    # Run against a disposable fixture; no changes to demo inventory.
    product=dict(categoryId=11,name='组合文具',status=1,skus=[
        dict(skuName='铅笔',stock=10,price=2.5,attrs={'颜色':'黑'}),dict(skuName='本子',stock=4,price=8)])
    path='admin/products/'+str(api('admin/products',admin,product))
    variants=sorted(api(path,admin)['skus'],key=lambda s:s['id'])
    for v,item in zip(variants,product['skus']): item.update(id=v['id'],originalStock=item['stock'])
    a,b=[v['id'] for v in variants]
    buyer=login('cartagent')
    def ask(key='',text='帮我加购组合文具，铅笔一支，本子两本'):
        return api('ai/chat',buyer,dict(message=text,guide=guide,sessionKey=key))
    def url(plan): return 'ai/cart-plans/'+str(plan['id'])
    def decide(plan,action='confirm'): return api(url(plan)+'/'+action,buyer,{})['state']
    def cart(): return {i['skuId']:i['quantity'] for i in api('cart',buyer)}
    q=ask()
    plan=q['cartPlan']
    assert plan['state']=='PENDING' and plan['id']==q['messageId'] and not cart(),q
    assert [(i['skuId'],i['quantity'],i['unitPrice']) for i in plan['items']]==[(a,1,2.5),(b,2,8)]
    api(url(plan),code=401)
    api(url(plan),other,code=1004)
    api(url(plan)+'/confirm',other,{},code=1004)
    api(url(plan)+'/confirm',buyer,dict(items=[],userId=1),code=1001)
    events=api('ai/chat/stream',buyer,dict(message='这个搭配不错，帮我加入购物车吧。',guide=guide,sessionKey=q['sessionKey']),stream=True)
    assert 'event:step' not in events and '"cartPlan"' in events
    follow=next(json.loads(block.split('data:',1)[1])['value'] for block in events.replace('\r','').split('\n\n') if block.startswith('event:meta'))
    assert follow['cartPlan']==plan and follow['agent']['rounds']==0 and not cart(),follow
    history='ai/sessions/'+q['sessionKey']+'/messages'
    assert api(history,buyer)[1]['planMoved']
    assert [m['cartPlan'] for m in api(history,buyer) if 'cartPlan' in m]==[plan]
    api('cart',buyer,dict(skuId=a,quantity=1))
    with ThreadPoolExecutor(6) as pool:
        assert list(pool.map(lambda _:decide(plan),range(6)))==['ADDED']*6
    assert decide(plan,'decline')=='ADDED' and cart()=={a:2,b:2}
    assert api(history,buyer)[-1]['cartPlan']['state']=='ADDED'
    review=api(runs+'/'+str(follow['messageId']),admin)
    assert review['reason']=='CART_REVIEW' and not review['events'] and review['totalTokens']==0
    assert review['plan']['state']=='ADDED' and review['plan']['id']==plan['id'] and review['plan']['decided']
    assert api(runs+'/'+str(plan['id']),admin)['plan']==review['plan']
    assert api(runs+'?result=CART_REVIEW&plan=ADDED',admin)['total']==1
    assert ask(q['sessionKey'],'确认加购')['cartPlan']['state']=='ADDED' and cart()=={a:2,b:2}
    assert 'cartPlan' not in ask(text='帮我加入购物车')
    declined=ask()['cartPlan']
    assert decide(declined,'decline')==decide(declined)=='DECLINED' and cart()=={a:2,b:2}
    prev=ask()
    replacement=ask(prev['sessionKey'])['cartPlan']
    assert decide(prev['cartPlan'])=='REPLACED'
    api('cart',buyer,dict(skuId=b,quantity=1))
    assert decide(replacement)=='STOCK_CHANGED' and cart()=={a:2,b:3}
    buyer=login('cartrace')
    simultaneous=ask()['cartPlan']
    with ThreadPoolExecutor(2) as pool:
        states=list(pool.map(lambda action:decide(simultaneous,action),['confirm','decline']))
    assert states[0]==states[1] and states[0] in ('ADDED','DECLINED'),states
    assert cart()==({a:1,b:2} if states[0]=='ADDED' else {})
    quote=ask()
    unrelated=ask(quote['sessionKey'],'耳机有哪些')
    assert 'cartPlan' not in unrelated and 'cartPlan' not in ask(quote['sessionKey'],'加购')
    buyer=login('cartstale')
    stale=ask()['cartPlan']
    product['skus'][1]['price']=9
    api(path,admin,product,'PUT')
    assert decide(stale)=='CHANGED' and not cart()
    stale=ask()['cartPlan']
    api('admin/inventory',admin,dict(changes=[dict(id=b,originalStock=4,stock=3)]),'PUT')
    assert decide(stale)=='STOCK_CHANGED' and not cart()
    stale=ask()['cartPlan']
    product['skus'][1].update(originalStock=3,stock=3)
    product['skus'][0]['attrs']={'颜色':'白'}
    api(path,admin,product,'PUT')
    assert decide(stale)=='CHANGED' and not cart()
    expired=ask()['cartPlan']
    assert 0 < expired['expiresAt']/1000-time.time() <= 5.1
    time.sleep(5.1)
    assert api(runs+'?plan=EXPIRED&id='+str(expired['id']),admin)['total']==1
    assert api(url(expired),buyer)['state']=='EXPIRED' and decide(expired)=='EXPIRED' and not cart()
    revoked=ask()['cartPlan']
    toggle(4,False)
    toggle(5)
    assert decide(revoked)=='REVOKED' and not cart()
    pending=ask()['cartPlan']
    api(path,admin,dict(product,status=0),'PUT')
    assert decide(pending)=='CHANGED' and not cart()
    api(path,admin,method='DELETE')
    print('PASS cart plans: user confirmation, pure follow-up, concurrent replay, rejection, replacement, expiry, revocation and atomic SKU checks')


def quality_report(gid):
    base='admin/agents/quality'
    path=f'{base}/{gid}?version='
    api(base,code=401)
    api(path+'1',user,code=403)
    api(path+'1&days=8',admin,code=1001)
    api(path+'1&baseline=1',admin,code=1001)
    api(path+'1&baseline=6',admin,code=1001)
    guides=api(base,admin)
    assert any(g['id']==gid and g['published']==5 for g in guides)
    before=api(runs,admin)['total']
    data=api(path+'1&baseline=2&days=1',admin)
    assert not any(s in str(data) for s in ['prompt','modelRef','sessionKey','skuId','userId','private-guide','arguments'])
    a,b=data['current'],data['baseline']
    assert a['version']==1 and a['tasks']==sum(a['reasons'].values()) and a['completed']==a['reasons']['DONE']
    assert 'CART_REVIEW' not in a['reasons'] and a['decisions']['ADDED']+a['decisions']['DECLINED']==3,a
    assert a['modelCalls']>a['modelOk'] and a['toolCalls']>a['toolOk'] and a['votes']==a['helpful']==1
    assert 0<a['tokenSamples']<=a['tasks']-2 and a['tokens']>0 and a['p95Ms']>=0 and not a['truncated']
    assert [c['actual'] for c in a['checks']]==[6504,6498,6504,6504,6404] and all(c['result']=='PASS' for c in a['checks'])
    assert api(f'{runs}?agent={gid}&version=2&result=STOPPED',admin)['total']==1
    api(runs+'?version=2',admin,code=1001)
    assert b['reasons']=={'STEP_LIMIT':1} and b['completed']==0 and b['modelOk']==1
    assert all(c['result']=='STEP_LIMIT' and c.get('actual') is None for c in b['checks'])
    timed=api(path+'4&baseline=5',admin)
    assert timed['current'].get('avgCost') is None and timed['current']['costSamples']==0
    assert timed['baseline']['cost']==timed['baseline']['avgCost']==1.5002
    assert timed['baseline']['reasons']=={'COST_LIMIT':1} and timed['baseline']['costSamples']==1
    assert api(runs,admin)['total']==before
    print('PASS Agent quality: scoped comparison, missing usage, deduplicated decisions, feedback and offline rule checks')


def guide_flow(index_id,private):
    root='admin/agents'
    center=api(root,admin)
    api('ai/guides',code=401)
    buyer=login('guidebuyer')
    assert api('ai/guides',buyer)==[]
    api(private+'/storefront',admin,dict(revision=7,enabled=True),'PUT',code=1001)
    config=dict(name='选品参谋',description='选购商品',avatar='shop',prompt='private-guide-prompt',
                modelRef=center['models'][0]['ref'],indexId=index_id,
                tools=['searchProducts','calculateOrderPrice','getAvailableCoupons'],maxSteps=6,maxTokens=2048,timeoutSeconds=8)
    gid=api(root,admin,config)
    path=root+'/'+str(gid)
    guide=dict(id=gid,version=1)
    question='总预算6500元，搭配笔记本和耳机，算上运费够吗？'
    def ask(text,**kw): return api('ai/chat',buyer,dict(message=text,guide=guide,**kw))
    def toggle(rev,enabled=True): api(path+'/storefront',admin,dict(revision=rev,enabled=enabled),'PUT')
    api(path+'/publish',admin,dict(revision=1))
    api(path+'/enabled',admin,dict(revision=2,enabled=True),'PUT')
    api('ai/chat',buyer,dict(message=question,guide=guide),code=1001)
    toggle(3)
    assert api('ai/guides',buyer)==[dict(guide,name=config['name'])]
    original=api('store')
    try:
        api('admin/store',admin,dict(original,freight=6),'PUT')
        empty=api(f'admin/agents/quality/{gid}?version=1',admin)['current']
        assert not empty['tasks'] and empty.get('tokens') is None and empty.get('p95Ms') is None
        turns=api('ai/quota',buyer)['remaining']
        calls_before=api('admin/protection',admin)['ai']['shared']['calls']
        result=ask(question)
        assert api('ai/quota',buyer)['remaining']==turns-1
        assert api('admin/protection',admin)['ai']['shared']==dict(calls=calls_before+4,active=0)
        print('PASS guard: four Agent requests counted as one buyer turn and four outbound calls')
        execution_trace(result,guide)
        trace=result['agent']
        assert trace['reason']=='DONE' and trace['rounds']==4 and len(trace['steps'])==4,result
        assert '6504' in result['content'] and '超出预算 ¥4' in result['content'] and '模型声称' not in result['content'],result
        assert len(result['products'])==2 and 'private-guide' not in str(result) and 'arguments' not in str(trace)
        key=result['sessionKey']
        history='ai/sessions/'+key+'/messages'
        assert api(history,buyer)[-1]['agent']==trace
        api(history,other,code=1004)
        api('ai/messages/'+str(result['messageId'])+'/feedback',buyer,dict(rating='有帮助'),'PUT')
        assert 'agent' not in ask('我现在有什么订单',sessionKey=key)
        events=api('ai/chat/stream',buyer,dict(message='再看看耳机',guide=guide,sessionKey=key),stream=True)
        assert events.index('event:step')<events.index('event:delta')<events.index('event:meta')<events.index('event:done') and '"agent"' in events,events
        assert 'events' not in events and 'events' not in api(history,buyer)[-1]
        assert ask('漏项'+question)['agent']['reason']=='NO_QUOTE'
        coupon=publish(title='导购重算优惠',threshold=6000)
        api(f'coupons/{coupon}/claim',buyer,{})
        before=api('coupons?mine=true',buyer)
        saved=ask('我有6500元，搭配笔记本和耳机，可用券吗？')
        assert saved['agent']['reason']=='DONE' and saved['agent']['rounds']==5 and '6404' in saved['content'] and '符合 ¥6500' in saved['content'],saved
        assert api('coupons?mine=true',buyer)==before and not api('cart',buyer)
        assert all(r['scene']=='AGENT' for r in api(settings+'/calls',admin)['records'][:5])
        buyer=login('guideedges')
        for q,reason in [('越权','DENIED'),('伪造','UNVERIFIED'),('重复','REPEATED'),('无商品','NO_MATCH'),('无依据','NO_EVIDENCE'),('故障','MODEL_ERROR'),('试算耳机','NO_QUOTE')]:
            r=ask(q)
            assert r['agent']['reason']==reason and not r.get('products'),(q,r)
        failure=next(r for r in api(runs+'?result=STOPPED',admin)['records'] if r['reason']=='MODEL_ERROR')
        err=api(runs+'/'+str(failure['id']),admin)
        assert err['events'][0]['outcome']=='FAILED' and err.get('totalTokens') is None and err.get('cost') is None
        partial=ask('参数错误')
        report=api(runs+'/'+str(partial['messageId']),admin)
        assert report['reason']=='TOOL_ERROR' and len(report['events'])==3,report
        start,tool,end=report['events']
        assert tool['kind']=='TOOL' and tool['outcome']=='FAILED' and tool['code']==1001
        assert start['totalTokens']==40 and end.get('totalTokens') is None
        assert report.get('totalTokens') is None and report.get('cost') is None
        cart_plans(guide,toggle)
        first=api(runs,admin)
        second=api(runs+'?pageNo=2',admin)
        assert first['total']==second['total']>15 and first['records'][-1]['id']>second['records'][0]['id']
        buyer=login('guidelimits')
        rev=6
        for limits,text,reason in [(dict(maxSteps=1),question,'STEP_LIMIT'),(dict(maxTokens=5),'耳机','TOKEN_LIMIT'),(dict(timeoutSeconds=1),'慢响应','TIMEOUT')]:
            api(path,admin,dict(config=dict(config,**limits),revision=rev),'PUT')
            assert api('ai/guides',buyer)[0]['version']==guide['version']
            api(path+'/publish',admin,dict(revision=rev+1))
            assert not api('ai/guides',buyer)
            toggle(rev+2)
            api('ai/chat',buyer,dict(message=text,guide=guide),code=1001)
            guide['version']+=1
            r=ask(text)
            assert r['agent']['reason']==reason,r
            rev+=3
        priced=dict(label='导购成本测试',kind='CHAT',enabled=True,endpoint='http://127.0.0.1:18493',
                    model='managed-model',apiKey='mock-managed',temperature=0,maxTokens=512,timeoutSeconds=4,inputRate=50000,outputRate=20)
        pid=api(models,admin,priced)['profiles'][-1]['id']
        ref=next(m['ref'] for m in api(root,admin)['models'] if m['ref'].startswith(str(pid)+':'))
        api(path,admin,dict(config=dict(config,modelRef=ref),revision=rev),'PUT')
        api(path+'/publish',admin,dict(revision=rev+1))
        toggle(rev+2)
        guide['version']+=1
        charged=ask('耳机')
        limited=charged['agent']
        billed=api(runs+'/'+str(charged['messageId']),admin)
        assert billed['cost']==1.5002 and billed['events'][0]['cost']==billed['cost'],billed
        assert limited['reason']=='COST_LIMIT' and not limited['steps'],limited
        quality_report(gid)
        rev+=3
        toggle(rev,False)
        assert not api('ai/guides',buyer)
        api(path+'/enabled',admin,dict(revision=rev+1,enabled=False),'PUT')
        api(path+'?revision='+str(rev+2),admin,method='DELETE')
        api(models+'/'+str(pid),admin,method='DELETE')
    finally: api('admin/store',admin,original,'PUT')
    print('PASS buyer Agent release, tool loop, verified quote, SSE, history isolation and stopping limits')


def agent_invalidated(path):
    assert api('admin/agents',admin)['agents'][0]['problems']
    api(path+'/debug',admin,dict(version=3),code=1001)
    api(path+'/rollback/2',admin,dict(revision=7),code=1001)
    api(path+'/enabled',admin,dict(revision=7,enabled=False),'PUT')
    api(path+'/enabled',admin,dict(revision=8,enabled=True),'PUT',code=1001)
    api(path+'?revision=7',admin,method='DELETE',code=1001)
    api(path+'?revision=8',admin,method='DELETE')
    api(path+'/versions',admin,code=1004)
    api(path+'/debug',admin,dict(version=3),code=1004)
    assert not api('admin/agents',admin)['agents']
    print('PASS withdrawn knowledge fails closed; disabled agent can be archived')


def hybrid_search():
    from pathlib import Path
    root='admin/knowledge'
    base_data=dict(name='FAQ',enabled=True)
    path=root+'/'+str(api(root,admin,base_data))
    docs=path+'/documents'
    search=path+'/search'
    def state(): return api(path+'/index',admin)
    def wait_for(check):
        for _ in range(100):
            if check(): return
            time.sleep(.2)
        raise AssertionError(state())
    def put(name,body): return upload(admin,body,0,docs,name,'application/octet-stream')
    question='买了东西不喜欢怎么办？'
    keyword=dict(mode='KEYWORD',query=question,topK=5)
    calls=settings+'/calls?knowledge=true'
    start=api(calls,admin)['total']
    guide=(Path(__file__).resolve().parents[1]/'商城客服知识库.md').read_bytes()
    faq=put('guide.md',guide)
    duplicate=put('copy.md',guide)
    plain=put('other.txt','问：到店自提？\n答：咨询门店。\nQ: Does pickup cost extra?\nA: No.'.encode())
    wait_for(lambda: state()['eligible']==76)
    api(search,user,keyword,code=403)
    def toggle(i,flag): api(f'{root}/documents/{i}',admin,dict(enabled=flag),'PUT')
    for query,expected in [(question,'怎么申请退款'),('怎么成为金卡？','怎么升级会员'),('积分能当钱花吗？','积分可以抵多少钱'),
                           ('为什么我的订单自动取消了？','订单多久不付款会取消'),('我的快递到哪了？','快递发到哪里'),
                           ('收货地址写错了怎么办','下单后发现地址写错'),('PICKUP','Q: Does pickup')]:
        hits=api(search,admin,dict(keyword,query=query))
        assert hits and expected in hits[0]['content'],(query,[h['seq'] for h in hits])
        assert hits[0]['score']==hits[0]['keywordScore']>0 and 'similarity' not in hits[0]
        assert len({h['content'] for h in hits})==len(hits)
    assert not api(search,admin,dict(keyword,query='zzxyq987'))
    toggle(faq,False)
    assert api(search,admin,keyword)[0]['documentId']==duplicate
    toggle(duplicate,False)
    assert not api(search,admin,keyword)
    toggle(faq,True)
    api(path,admin,dict(base_data,enabled=False),'PUT')
    api(search,admin,keyword,code=1001)
    api(path,admin,base_data,'PUT')
    for invalid in (dict(mode='HYBRID'),dict(mode='VECTOR'),dict(mode='unknown'),dict(keywordWeight=101)):
        api(search,admin,dict(keyword,**invalid),code=1001)
    assert api(calls,admin)['total']==start
    cfg=dict(kind='EMBEDDING',label='混合检索',model='faq',endpoint='http://127.0.0.1:18493',
             apiKey='mock-managed',temperature=0,maxTokens=512,timeoutSeconds=5,enabled=True)
    pid=api(models,admin,cfg)['profiles'][-1]['id']
    api(path+'/index',admin,dict(profileId=pid,endpoint=cfg['endpoint'],model=cfg['model'],snapshot=state()['snapshot']))
    wait_for(lambda: state()['status']=='READY')
    mixed=dict(keyword,mode='HYBRID',indexId=state()['indexId'],keywordWeight=55,minScore=.3)
    assert '选购商品' in api(search,admin,dict(mixed,mode='VECTOR'))[0]['content']
    hits=api(search,admin,mixed)
    assert '怎么申请退款' in hits[0]['content'] and hits[0]['keywordScore']>0
    assert abs(hits[0]['similarity']-.5499)<.001 and hits[0]['score']>hits[1]['score']
    assert not api(search,admin,dict(mixed,minScore=.9))
    assert '选购商品' in api(search,admin,dict(mixed,keywordWeight=1))[0]['content']
    new=put('later.txt','新增专属词条'.encode())
    wait_for(lambda: state()['eligible']==40)
    assert api(search,admin,dict(keyword,query='专属词条'))[0]['documentId']==new
    assert all(h['documentId']!=new for h in api(search,admin,dict(mixed,query='专属词条')))
    before=state()
    api(f'{root}/documents/{faq}/resplit',admin,{})
    wait_for(lambda: state()['eligible']==40)
    assert state()['indexed']==39 and state()['snapshot']!=before['snapshot']
    # B3 显式发布当前索引；未索引文档不得进入买家答案，切换配置采用版本校验。
    rag=root+'/rag'
    api(rag,user,code=403)
    api(rag+'/logs',user,code=403)
    defaults=api(rag,admin)
    assert not defaults['enabled'] and not api(rag+'/logs',admin)
    publish=dict(defaults,enabled=True,baseId=int(path.split('/')[-1]),indexId=state()['indexId'])
    for change in [dict(indexId=999999),dict(topK=6),dict(minScore=-1),dict(keywordWeight=0)]:
        api(rag,admin,dict(publish,**change),'PUT',code=1001)
    evaluation=rag+'/evaluate/'+path.split('/')[-1]
    api(evaluation,user,{},code=403)
    n=api(calls,admin)['total']
    report=api(evaluation,admin,{})
    assert report['passages']==40 and len(report['cases'])==7 and api(calls,admin)['total']==n
    assert not report['cases'][5]['before']['passed'] and all(r['after']['passed'] for r in report['cases']),report
    assert '申请入口关闭' not in str(report) and not api(rag+'/logs',admin)
    print('PASS offline benchmark, seven local cases, no publication or embedding required:',sum(r['before']['passed'] for r in report['cases']),'-> 7')
    active=api(rag,admin,publish,'PUT')
    api(rag,admin,publish,'PUT',code=1001)
    agent=agent_center(active['indexId'],pid)
    guide_flow(active['indexId'],agent)
    buyer=login('ragbuyer')
    n=api(calls,admin)['total']
    order=api('ai/chat',buyer,dict(message='我现在有什么订单'))
    assert '订单' in order['content'] and 'sources' not in order
    assert '无线降噪耳机' in api('ai/chat',buyer,dict(message='推荐耳机'))['content']
    assert api(calls,admin)['total']==n and not api(rag+'/logs',admin)
    answer=api('ai/chat',buyer,dict(message=question,sessionKey=order['sessionKey']))
    assert answer['content']=='知识库测试回复' and '怎么申请退款' in answer['sources'][0]['content'],answer
    assert all(set(r)=={'seq','filename','content'} and r['filename']=='guide.md' for r in answer['sources'])
    history='ai/sessions/'+order['sessionKey']+'/messages'
    assert api(history,buyer)[-1]['sources']==answer['sources']
    api(history,other,code=1004)
    streamed=api('ai/chat/stream',buyer,dict(message='那要寄回去吗？',sessionKey=order['sessionKey']),stream=True)
    assert streamed.index('event:delta')<streamed.index('event:sources')<streamed.index('event:done') and 'guide.md' in streamed
    logs=api(rag+'/logs',admin)
    assert len(logs)==2 and logs[0]['followUp'] and logs[0]['outcome']=='HIT' and logs[0]['hitCount']>0
    assert '退款' not in str(logs) and question not in str(logs) and 'mock-managed' not in str(logs)
    fee=api('ai/chat',buyer,dict(message='运费谁出？',sessionKey=order['sessionKey']))
    assert '运费由谁承担' in fee['sources'][0]['content'] and api(rag+'/logs',admin)[0]['followUp']
    assert len(fee['sources'])==1 and len(api(history,buyer)[-3]['sources'])==1
    partial=api('ai/chat',buyer,dict(message='那我只退其中一件呢？',sessionKey=order['sessionKey']))
    assert len(partial['sources'])==1 and '部分金额' in partial['sources'][0]['content']
    coupon=api('ai/chat',buyer,dict(message='退款后优惠券还会回来吗？',sessionKey=order['sessionKey']))
    assert '优惠券有效期不顺延' in coupon['sources'][0]['content'] and not api(rag+'/logs',admin)[0]['followUp']
    assert len(coupon['sources'])==1
    late=api('ai/chat',buyer,dict(message='如果已经过去了8天呢？',sessionKey=order['sessionKey']))
    assert [r['seq'] for r in late['sources']]==[13,19] and api(rag+'/logs',admin)[0]['followUp'],late
    assert api(calls,admin)['total']==n+6
    # 单独一组会话，七问按原顺序重放，避免影响既有限流覆盖。
    replay=login('ragreplay')
    key=None
    for index,row in enumerate(report['cases']):
        reply=api('ai/chat',replay,dict(message=row['question'],sessionKey=key))
        key=reply['sessionKey']
        expected=[[14,13,15],[15],[15],[14],[19],[13,19],[]][index]
        assert [r['seq'] for r in reply.get('sources',[])]==expected,(row['question'],reply)
    assert '联系商家' in reply['content'] and api(rag+'/logs',admin)[0]['outcome']=='MISS'
    assert api(calls,admin)['total']==n+13
    print('PASS 7 turns: context, dynamic citations, refund+coupon ambiguity, price protection abstention, single embedding')
    owner=buyer
    buyer=login('ragthreshold')
    assert '支付倒计时' in str(api('ai/chat',buyer,dict(message='订单多久不付款会取消？'))['sources'])
    combined=api('ai/chat',buyer,dict(message='退货运费谁出，优惠券能返还吗？'))
    assert [s['seq'] for s in combined['sources']]==[15,19]
    shipping=api('ai/chat',buyer,dict(message='下单时运费怎么收？',sessionKey=combined['sessionKey']))
    assert [s['seq'] for s in shipping['sources']]==[31]
    print('PASS independent explicit intents, switching from return shipping to checkout shipping')
    # 清空上下文时不能把一个时间短语强行关联到某个政策，也不能把上一个会话带过来。
    n=api(calls,admin)['total']
    clarify=api('ai/chat',buyer,dict(message='如果已经过去了8天呢？'))
    assert '哪一步' in clarify['content'] and 'sources' not in clarify and api(calls,admin)['total']==n
    limited=api(rag,admin,dict(active,topK=1),'PUT')
    narrow=api('ai/chat',buyer,dict(message=question))
    assert [s['seq'] for s in narrow['sources']]==[14]
    active=api(rag,admin,dict(limited,topK=3),'PUT')
    print('PASS context-free duration prompts clarification, no API usage, admin reference cap enforced')
    toggle(faq,False)
    assert not any('sources' in m for m in api(history,owner))
    toggle(faq,True)
    strict=api(rag,admin,dict(active,minScore=.95),'PUT')
    before_chat=api(settings+'/calls',admin)['total']
    miss=api('ai/chat',buyer,dict(message=question))
    assert '联系商家' in miss['content'] and 'sources' not in miss
    assert api(rag+'/logs',admin)[0]['outcome']=='MISS' and api(settings+'/calls',admin)['total']==before_chat
    disabled=api(rag,admin,dict(strict,enabled=False),'PUT')
    agent_invalidated(agent)
    assert not any('sources' in m for m in api(history,owner))
    active=api(rag,admin,dict(publish,version=disabled['version']),'PUT')
    # 重建包含后来上传的文档；不能沿用管理员对旧索引的公开授权。
    api(path+'/index',admin,dict(profileId=pid,endpoint=cfg['endpoint'],model=cfg['model'],snapshot=state()['snapshot']))
    wait_for(lambda: state()['status']=='READY')
    assert state()['indexId']!=active['indexId'] and not api(rag,admin).get('indexId')
    assert not any('sources' in m for m in api(history,owner))
    second_buyer=login('ragsecond')
    before=api(calls,admin)['total']
    assert '联系商家' in api('ai/chat',second_buyer,dict(message=question))['content']
    assert '无线降噪耳机' in api('ai/chat',second_buyer,dict(message='有没有耳机'))['content']
    assert api(calls,admin)['total']==before
    api(rag,admin,active,'PUT',code=1001)
    api(rag,admin,dict(active,indexId=state()['indexId']),'PUT')
    assert 'sources' in api('ai/chat',second_buyer,dict(message=question))
    print('PASS rebuilt index is private until republished; no stale citations or unintended embedding calls')
    api(f'{models}/{pid}',admin,method='DELETE')
    assert '联系商家' in api('ai/chat',second_buyer,dict(message=question))['content']
    assert api(rag+'/logs',admin)[0]['outcome']=='UNAVAILABLE'
    print('PASS buyer RAG consent, grounding, stream citations, follow-up, privacy, order and product routing, miss and model outage')
    api(search,admin,mixed,code=1001)
    assert api(search,admin,keyword)[0]['documentId']==faq
    assert api('admin/logs?keyword='+quote(question),admin)['total']==0
    api(path,admin,method='DELETE')
    assert not api(rag,admin).get('indexId') and not any('sources' in m for m in api(history,owner))
    print('PASS local BM25, intent expansion, dedup, eligibility, hybrid reranking, threshold and no implicit model calls')


hybrid_search()


def cache(command):
    assert os.environ['REDIS_PORT']=='15393' and os.environ['REDIS_HOST']=='127.0.0.1'
    with socket.create_connection(('127.0.0.1',15393),timeout=2) as conn:
        conn.sendall((command+'\r\n').encode('ascii'))
        with conn.makefile('rb') as response:
            value=response.readline().strip()
            return response.read(int(value[1:])) if value.startswith(b'$') and value!=b'$-1' else value


def flash_sales():
    from threading import Barrier
    manage='admin/flash-sales'
    api(manage,other,code=403)
    api('flash-sales/1/join',data={},code=401)
    api('flash-sales/1/result',code=401)
    category=api('admin/categories',admin,dict(name='限时精选',sort=2,parentId=0))
    pid=api('admin/products',admin,dict(categoryId=category,name='抢购样品',status=1,
            skus=[dict(skuName='标准',stock=12,price=59),dict(skuName='共享',stock=1,price=49)]))
    specs=lambda: api(f'admin/products/{pid}',admin)['skus']
    first,second=specs()
    plan=dict(skuId=first['id'],price=12.34,quota=8,minutes=30)
    for bad in (dict(price=59),dict(quota=13),dict(quota=0),dict(minutes=0)):
        api(manage,admin,dict(plan,**bad),code=1001)
    def buyer(i):
        token=login('flashbuyer'+str(i))
        return token,api('addresses',token,addr)
    with ThreadPoolExecutor(6) as pool:
        buyers=list(pool.map(buyer,range(32)))
    def join(sale,i,code=0,**extra):
        token,address=buyers[i]
        return api(f'flash-sales/{sale}/join',token,dict(dict(addressId=address,expectedPrice=12.34),**extra),code=code)
    def result(sale,i):
        return api(f'flash-sales/{sale}/result',buyers[i][0])
    def card(sale):
        return next(c for c in api(manage,admin)['page']['records'] if c['id']==sale)
    def wait(sale,i,state='ORDERED',seconds=8):
        deadline=time.monotonic()+seconds
        while time.monotonic()<deadline:
            row=result(sale,i)
            if row['state']==state: return row
            time.sleep(.1)
        raise AssertionError((sale,i,row,card(sale)))
    later=api(manage,admin,dict(plan,startsAt=int(time.time()*1000)+600000))
    join(later,0,1001)
    api(f'{manage}/{later}/stop',admin,method='PUT')
    assert not api('flash-sales')['page']['records']
    api('admin/store',admin,dict(api('store'),freight=7,timeoutSeconds=15),'PUT')
    sale=api(manage,admin,plan)
    assert card(sale)['remaining']==8 and card(sale)['available']==1 and card(sale)['startsAt']<=time.time()*1000<card(sale)['endsAt']
    join(sale,0,1003,addressId=buyers[1][1])
    join(sale,0,1001,expectedPrice=.01)
    gate=Barrier(len(buyers))
    def grab(i):
        gate.wait(timeout=10)
        return join(sale,i,price=.01,quantity=40,userId=1)['state']
    with ThreadPoolExecutor(len(buyers)) as pool:
        states=list(pool.map(grab,range(len(buyers))))
    assert states.count('QUEUED')==8 and states.count('FULL')==24,states
    winners=[i for i,state in enumerate(states) if state=='QUEUED']
    loser=states.index('FULL')
    # 模拟仅本场的 Redis 缓存丢失，不改其它键。只访问测试启动器的隔离端口。
    assert cache(f'HGET mall:flash:{sale} left')==b'0'
    assert cache(f'DEL mall:flash:{sale}')==b':1'
    assert join(sale,loser)['state']=='FULL' and cache(f'HGET mall:flash:{sale} left')==b'0'
    print('PASS flash: Redis cache loss rebuilt from committed quota without reopening sold-out sale')
    numbers={i:wait(sale,i)['orderNo'] for i in winners}
    assert len(set(numbers.values()))==8 and specs()[0]['stock']==4
    assert card(sale)['remaining']==card(sale)['queued']==0
    assert result(sale,loser)['state']=='NONE' and not api('flash-sales')['page']['records'][0].get('orderNo')
    a,b=winners[:2]
    token=buyers[a][0]
    assert api('flash-sales',token)['page']['records'][0]['orderNo']==numbers[a]
    order=api('orders/'+numbers[a],token)
    assert order['payAmount']==12.34 and order['freight']==0 and order['items'][0]['price']==12.34 and order['items'][0]['quantity']==1
    print('PASS flash: 32 buyers / 8 slots -> 8 unique orders, 24 full, stock 12 -> 4; private results and frozen price')
    with ThreadPoolExecutor(2) as pool:
        assert sorted(pool.map(lambda _:api('orders/'+numbers[a]+'/cancel',token,method='PUT',code=(0,5003)),range(2)))==[0,5003]
    assert join(sale,a)['state']=='RELEASED' and specs()[0]['stock']==5 and card(sale)['remaining']==1
    with ThreadPoolExecutor(12) as pool:
        repeated=list(pool.map(lambda _:join(sale,loser)['state'],range(12)))
    assert repeated.count('QUEUED')==1,repeated
    wait(sale,loser)
    assert len(api('orders',buyers[loser][0]))==1 and specs()[0]['stock']==4
    no=numbers[b]
    token=buyers[b][0]
    api('pay/callback',data=api('pay/create',token,dict(orderNo=no)))
    api('orders/'+no+'/refund',token,dict(reason='退回秒杀商品'))
    rid=api('orders/'+no,token)['fulfillment']['refunds'][0]['id']
    api(f'admin/orders/{no}/refund/{rid}',admin,dict(approve=True),'PUT')
    assert result(sale,b)['state']=='RELEASED' and card(sale)['remaining']==1 and specs()[0]['stock']==5
    api(f'{manage}/{sale}/stop',admin,method='PUT')
    join(sale,states.index('FULL',loser+1),1001)
    print('PASS flash: concurrent cancel, 12 duplicate clicks, reuse by another buyer, payment, refund and stop')
    shared=api(manage,admin,dict(plan,skuId=second['id'],quota=1))
    normal=api('orders',token,dict(skuId=second['id'],quantity=1,addressId=buyers[b][1],idempotentToken='shared'))
    assert join(shared,a)['state']=='QUEUED'
    assert wait(shared,a,'FAILED')['failure'] and card(shared)['remaining']==1 and specs()[1]['stock']==0
    api('orders/'+normal['orderNo']+'/cancel',token,method='PUT')
    assert join(shared,a)['state']=='QUEUED'
    wait(shared,a)
    assert specs()[1]['stock']==0
    wait(shared,a,'RELEASED',23)
    for i in winners+[loser]: wait(sale,i,'RELEASED')
    assert card(shared)['remaining']==1 and card(sale)['remaining']==8 and [s['stock'] for s in specs()]==[12,1]
    print('PASS flash: normal checkout won shared inventory, failed reservation compensated, retry and timeout restored both counters')


flash_sales()


def product_cache():
    from threading import Barrier
    panel='admin/product-cache'
    api(panel,code=401)
    api(panel,other,code=403)
    api(panel+'/local',other,method='DELETE',code=403)
    report=lambda: api(panel,admin)
    clear=lambda: api(panel+'/local',admin,method='DELETE')
    category=api('admin/categories',admin,dict(name='缓存测试',sort=3,parentId=0))
    item=dict(name='缓存样品',categoryId=category,status=1,detail='公开详情',
              skus=[dict(skuName='黑色',price=89,stock=10,attrs={'颜色':'黑色'})])
    pid=api('admin/products',admin,item)
    path=f'products/{pid}'
    key=f'mall:product:content:v1:{pid}:1'
    gate=Barrier(24)
    def view(i):
        gate.wait(timeout=10)
        return api(path)
    before=report()
    with ThreadPoolExecutor(24) as pool:
        rows=list(pool.map(view,range(24)))
    after=report()
    assert all(row==rows[0] for row in rows) and rows[0]['name']==item['name']
    assert after['shared']['loads']==before['shared']['loads']+1 and after['liveReads']==before['liveReads']+24
    assert after['hits']-before['hits']+after['misses']-before['misses']==24
    assert 295<=int(cache('TTL '+key)[1:])<=420
    stored=json.loads(cache('GET '+key))
    assert stored['id']==pid and stored['version']==1 and stored['variants'][0]['attrs']=={'颜色':'黑色'}
    assert not {'price','stock','sales','status'} & (stored.keys()|stored['variants'][0].keys())
    assert api(path)==rows[0] and report()['hits']==after['hits']+1
    clear()
    assert report()['entries']==0 and api(path)==rows[0]
    assert report()['shared']['hits']==after['shared']['hits']+1
    print('PASS cache: 24 parallel detail reads, 1 content load, live fields excluded, L1 and Redis L2 hits')
    sku=rows[0]['skus'][0]
    api('admin/inventory',admin,dict(changes=[dict(id=sku['id'],originalStock=10,stock=8)]),'PUT')
    assert api(path)['skus'][0]['stock']==8 and report()['shared']['loads']==after['shared']['loads']
    draft=dict(item,name='修改后',skus=[dict(sku,price=39,stock=8,originalStock=8,skuName='白色',attrs={'颜色':'白色'})])
    api('admin/'+path,admin,dict(draft,skus=[dict(draft['skus'][0],originalStock=1)]),'PUT',code=1001)
    assert api(path)['name']==item['name'] and report()['shared']['loads']==after['shared']['loads']
    api('admin/'+path,admin,draft,'PUT')
    updated=api(path)
    assert updated['name']=='修改后' and updated['price']==updated['skus'][0]['price']==39
    assert updated['skus'][0]['attrs']=={'颜色':'白色'} and updated['skus'][0]['stock']==8
    assert cache('EXISTS '+key)==b':1' and cache(f'EXISTS mall:product:content:v1:{pid}:2')==b':1'
    for status in (0,1):
        api('admin/products/status',admin,dict(ids=[pid],status=status),'PUT')
        if not status: api(path,code=3002)
        else: assert api(path)==updated
    print('PASS cache: fresh inventory, rollback stability, immediate edit and shelf switch despite retained old versions')
    key=f'mall:product:content:v1:{pid}:4'
    clear()
    assert cache('SET '+key+' malformed EX 40')==b'+OK'
    assert api(path)==updated and report()['shared']['invalid']>0
    assert json.loads(cache('GET '+key))['name']=='修改后'
    clear()
    assert cache('DEL '+key)==b':1'
    assert cache('SET '+key+':lock other-owner EX 4')==b'+OK'
    assert api(path)==updated and cache('GET '+key+':lock')==b'other-owner' and cache('EXISTS '+key)==b':0'
    assert report()['shared']['waits']>0 and report()['shared']['bypasses']>0
    assert api('admin/logs?module='+quote('商品缓存'),admin)['total']>=3
    api('admin/'+path,admin,method='DELETE')
    api(path,code=3001)
    prior=report()
    for _ in range(5): api(path,code=3001)
    assert report()['negativeHits']==prior['negativeHits']+5 and report()['liveReads']==prior['liveReads']
    api(f'products/{pid+1}',code=3001)
    created=api('admin/products',admin,item)
    assert created==pid+1 and api(f'products/{created}')['name']==item['name']
    print('PASS cache: corrupt JSON repair, foreign lease preserved, delete, 5 negative hits, create after a prior miss')


product_cache()


def guard_checks():
    from datetime import datetime,timezone,timedelta
    panel='admin/protection'
    api(panel,code=401)
    api(panel,user,code=403)
    api('ai/quota',code=401)
    report=lambda:api(panel,admin)
    quota=lambda t:api('ai/quota',t)
    rules={r['rule']:r for r in report()['api']['rules']}
    assert rules['CHAT']['limit']==8 and rules['CHAT']['blocked']>=1
    t=login('guarddemo')
    uid=api('user/info',t)['id']
    # 临时库预置窗口，验证动态 ID 共用一个抢购桶，不影响查询或其他账号。
    minute=f'mall:guard:minute:FLASH:u:{uid}'
    assert cache(f"SET {minute} {rules['FLASH']['limit']-1} EX 30")==b'+OK'
    api('flash-sales/1/join',t,{},code=1001)
    assert '太频繁' in api('flash-sales/2/join',t,{},code=1007)
    api('flash-sales/2/join',user,{},code=1001)
    assert api('products',t)['total']>0
    assert next(row for row in report()['api']['rules'] if row['rule']=='FLASH')['blocked']==1
    assert report()['ai']['shared']['active']==0
    # Public registration uses the connection IP rather than a submitted username or a bearer identity.
    reg='mall:guard:minute:REGISTER:ip:127.0.0.1'
    assert int(cache('GET '+reg))>0
    assert cache(f"SET {reg} {rules['REGISTER']['limit']} EX 60")==b'+OK'
    try:
        assert '注册' in api('auth/register',t,{},code=1007)
    finally: cache('DEL '+reg)
    api('auth/register',t,{},code=1001)
    print('PASS guard: 429 + Retry-After, shared route bucket, independent user/read access and admin permissions')
    today=datetime.now(timezone(timedelta(hours=8))).date().isoformat()
    prefix='mall:guard:{ai}:'+today+':'
    day=prefix+'user:'+str(uid)
    calls=prefix+'calls'
    assert cache(f"SET {day} {quota(t)['limit']-1} EX 120")==b'+OK'
    start=report()['ai']['shared']['calls']
    assert '无线降噪耳机' in api('ai/chat/stream',t,dict(message='推荐耳机'),stream=True)
    assert quota(t)['remaining']==0 and quota(t)['siteAvailable'] and int(cache('GET '+calls))==start+2
    assert '用完' in api('ai/chat',t,dict(message='推荐耳机'),code=7004)
    assert '用完' in api('ai/chat/stream',t,dict(message='推荐耳机'),code=7004)
    assert api('ai/chat',t,dict(message='我现在有什么订单'))['content']
    assert int(cache('GET '+calls))==start+2
    print('PASS guard: SSE tool continuation charged twice, one daily turn, local orders available after quota')
    # Only one exchange remains: Spring AI must not issue its automatic tool follow-up.
    t2=login('guardquota')
    limit=report()['ai']['outbound']
    assert cache(f'SET {calls} {limit-1} EX 120')==b'+OK'
    try:
        assert '用完' in api('ai/chat',t2,dict(message='推荐耳机'),code=7004)
        assert report()['ai']['shared']==dict(calls=limit,active=0)
        assert not quota(t2)['siteAvailable']
        remaining=quota(t2)['remaining']
        assert '用完' in api('ai/chat/stream',t2,dict(message='推荐耳机'),code=7004)
        assert '用完' in api(settings+'/test',admin,{},code=7004)
        assert quota(t2)['remaining']==remaining and not api('ai/sessions',t2)
    finally:
        assert cache(f'SET {calls} {start+2} EX 300')==b'+OK'
    print('PASS guard: global outbound ceiling inside tool loop, probe blocked, no partial history or leaked slot')
    # Two simultaneous model probes compete for the same final unit.
    assert cache(f'SET {calls} {limit-1} EX 120')==b'+OK'
    def probe(i):
        req=Request(base+settings+'/test',b'{}',{'Authorization':'Bearer '+admin,'Content-Type':'application/json'})
        try:
            with client.open(req,timeout=15) as reply: return json.load(reply)['code']
        except HTTPError as e:
            assert e.code==429
            return json.load(e)['code']
    try:
        with ThreadPoolExecutor(2) as pool:
            assert sorted(pool.map(probe,range(2)))==[0,7004]
        assert int(cache('GET '+calls))==limit
    finally:
        assert cache(f'SET {calls} {start+3} EX 300')==b'+OK'
    # Simulate an expired lease after a process crash. A fresh turn must reclaim the slot.
    active='mall:guard:{ai}:active'
    for k in [active,active+':'+str(api('user/info',t2)['id'])]:
        assert cache('ZADD '+k+' 1 orphan')==b':1'
    assert '无线降噪耳机' in api('ai/chat',t2,dict(message='推荐耳机'))['content']
    assert cache('ZCARD '+active)==b':0'
    print('PASS guard: one remaining model slot admitted exactly one probe, expired leases reclaimed')


guard_checks()
