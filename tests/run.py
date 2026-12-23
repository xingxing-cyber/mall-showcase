"""Run a private MySQL, Redis, mock model and packaged application. No shared database."""
import json
import os
from pathlib import Path
import secrets
import socket
import subprocess as sp
import sys
import tempfile
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
from deploy.migrations import upgrades

JAR = ROOT / 'mall/target/mall-0.0.1-SNAPSHOT.jar'
HOST = '127.0.0.1'


FAQ_QUESTIONS = (
    '买了东西不喜欢怎么办？','那要寄回去吗？','运费谁出？','那我只退其中一件呢？',
    '退款后优惠券还会回来吗？','如果已经过去了8天呢？','订单多久不付款会取消？',
    '下单时运费怎么收？','退货运费谁出，优惠券能返还吗？'
)


class Model(BaseHTTPRequestHandler):
    """The second response is only sent if the model got real data back from the Java tool."""
    def guide(self,payload):
        messages=payload['messages']
        questions=[m['content'] for m in messages if m['role']=='user']
        question=questions[-1]
        assert not any('有什么订单' in q for q in questions)
        assert {f['function']['name'] for f in payload['tools']}=={'searchProducts','calculateOrderPrice','getAvailableCoupons'}
        results=[json.loads(m['content']) for m in messages if m['role']=='tool']
        calls=[]
        def call(name,**args):
            calls.append(dict(id='task'+str(len(results)+len(calls)),type='function',
                         function=dict(name=name,arguments=json.dumps(args,ensure_ascii=False))))
        if '故障' in question: return self.send_error(503)
        if '慢响应' in question: time.sleep(2)
        if '越权' in question: call('checkStock',skuId=5)
        elif '伪造' in question: call('calculateOrderPrice',items=[dict(skuId=5,quantity=1)])
        elif '重复' in question: call('searchProducts',keyword='耳机')
        elif '参数错误' in question and not results: call('searchProducts',keyword=' ')
        elif '组合文具' in question:
            if not results: call('searchProducts',keyword='组合文具')
            elif len(results)==1:
                variants=sorted(results[0][0]['variants'],key=lambda v:v['skuId'])
                call('calculateOrderPrice',items=[dict(skuId=v['skuId'],quantity=i+1) for i,v in enumerate(variants)])
            else: assert len(results[1]['items'])==2
        elif '搭配' in question:
            if not results:
                call('searchProducts',keyword='笔记本',maxPrice=6000)
                call('searchProducts',keyword='耳机')
            elif len(results)==2:
                items=[dict(skuId=r[0]['variants'][0]['skuId'],quantity=1) for r in results]
                call('calculateOrderPrice',items=items[:1] if '漏项' in question else items,budget=9999,points=1000)
            elif '漏项' in question:
                assert len(results[2]['items'])==1
            else:
                assert results[2]['payAmount']==6504 and results[2]['budget']==6500
                if len(results)==3: call('getAvailableCoupons',items=[dict(skuId=i['skuId'],quantity=i['quantity']) for i in results[2]['items']])
                elif '用券' in question:
                    assert set(results[3][0])=={'id','saving'} and results[3][0]['saving']==100
                    if len(results)==4:
                        items=[dict(skuId=i['skuId'],quantity=i['quantity']) for i in results[2]['items']]
                        call('calculateOrderPrice',items=items,couponId=results[3][0]['id'])
                    else: assert results[4]['payAmount']==6404
                else: assert results[3]==[]
        elif '无依据' not in question and not results:
            if '再看看' in question: assert len(questions)==2 and '搭配' in questions[0]
            call('searchProducts',keyword='不存在的耳机' if '无商品' in question else '耳机')
        answer='模型声称只需1元' if '搭配' in question else '请查看商品卡'
        message=dict(role='assistant',content=None if calls else answer)
        if calls: message['tool_calls']=calls
        choice=dict(message=message,finish_reason='tool_calls' if calls else 'stop')
        data=dict(choices=[choice],usage=dict(prompt_tokens=30,completion_tokens=10,total_tokens=40))
        if '参数错误' in question and results: data['usage']=dict(prompt_tokens=30)
        self.send_response(200)
        self.send_header('Content-Type','application/json')
        self.end_headers()
        try: self.wfile.write(json.dumps(data).encode())
        except (ConnectionResetError,ConnectionAbortedError,BrokenPipeError): pass

    requests = 0
    def do_POST(self):
        Model.requests += 1
        payload = json.loads(self.rfile.read(int(self.headers['Content-Length'])))
        if self.path == '/v1/embeddings':
            assert self.headers.get('Authorization')=='Bearer mock-managed'
            if payload['model']=='vector':
                assert payload['input']=='测试'
                rows=[dict(embedding=[0.4,0.8])]
            else:
                assert isinstance(payload['input'],list) and 1<=len(payload['input'])<=8
                def encode(text):
                    assert '禁止发送' not in text
                    if payload['model']=='faq':
                        # 未重排时优先返回选购片段，模拟相似度很接近的情况。
                        if text in FAQ_QUESTIONS: return [1,0]
                        assert '\n' not in text or len(payload['input'])>1 or text.startswith('##')
                        score=.564 if '选购商品' in text else .5499
                        return [score,(1-score**2)**.5]
                    if text=='维度错误': return [1,2,3]
                    if text=='零向量': return [0,0]
                    if text.startswith('运费') or text=='邮寄费用': return [20,0]
                    if text.startswith('配送'): return [3,4]
                    return [0,50]
                rows=[dict(index=i,embedding=encode(t)) for i,t in enumerate(payload['input'])][::-1]
                if payload['model']=='duplicate': rows[0]['index']=0
            self.send_response(200)
            self.send_header('Content-Type','application/json')
            self.end_headers()
            self.wfile.write(json.dumps(dict(data=rows,usage=dict(prompt_tokens=3,total_tokens=3))).encode())
            return
        if payload.get('stream') is False:
            assert self.path == '/v1/chat/completions'
            self.guide(payload)
            return
        assert self.path == '/v1/chat/completions' and payload['stream']
        if payload['model'] in ('broken','slow','partial'):
            self.send_response(200)
            self.send_header('Content-Type','text/event-stream')
            self.end_headers()
            if payload['model']=='partial':
                self.wfile.write(b'data: {"id":"one","model":"partial","choices":[{"index":0,"delta":{"content":"start"}}]}\n\n'*6)
                self.wfile.flush()
            if payload['model']!='broken': time.sleep(2)
            return
        if payload['model']=='managed-model':
            assert self.headers.get('Authorization')=='Bearer mock-managed'
        else:
            assert payload['model']=='mock'
        # Even a later product question in the same session must not expose local order turns.
        assert not any('订单号：' in str(m) or '我现在有什么订单' in str(m) or '样品' in str(m)
                       for m in payload['messages'] if m['role'] != 'system')
        last = payload['messages'][-1]
        self.send_response(200)
        self.send_header('Content-Type', 'text/event-stream; charset=utf-8')
        self.end_headers()

        def event(delta, finish=None):
            choice = dict(index=0, delta=delta, finish_reason=finish)
            data = dict(id='chatcmpl-123', created=1700000000, model='mock',
                        object='chat.completion.chunk', choices=[choice])
            if finish == 'stop':
                data['usage'] = dict(prompt_tokens=30, completion_tokens=10, total_tokens=40)
            self.wfile.write(('data: ' + json.dumps(data) + '\n\n').encode())
            self.wfile.flush()

        question = next(m['content'] for m in reversed(payload['messages']) if m['role'] == 'user')
        evidence = [m['content'] for m in payload['messages'] if m['role']=='user' and m['content'].startswith('本轮商城参考资料')]
        if question=='推荐耳机并发测试' and last['role']!='tool':
            time.sleep(1.5)
        if question in FAQ_QUESTIONS:
            assert len(evidence)==1 and 'guide.md' not in evidence[0] and '专属词条' not in evidence[0]
            assert '本轮资料中直接相关' in payload['messages'][0]['content']
            if question.startswith('订单'): assert '支付倒计时' in evidence[0]
            elif question.startswith('运费'): assert '运费由谁承担' in evidence[0]
            elif question.startswith('退款后'): assert '优惠券有效期不顺延' in evidence[0]
            elif question.startswith('那要'): assert '退货入库' in evidence[0]
            elif question.startswith('如果'):
                assert '本轮时间起点有歧义' in payload['messages'][0]['content']
                assert '申请入口关闭' in evidence[0] and '优惠券有效期不顺延' in evidence[0]
            elif question.startswith('下单'): assert '结算页' in evidence[0] and '寄回方式' not in evidence[0]
            elif question.startswith('退货运费'): assert '运费由谁承担' in evidence[0] and '优惠券有效期不顺延' in evidence[0]
            else: assert '申请退款' in evidence[0]
            if question.startswith('那要'):
                assert any(m['content']=='买了东西不喜欢怎么办？' for m in payload['messages'])
                assert '退货' in evidence[0]
            event(dict(role='assistant',content='知识库测试回复'),'stop')
            return
        assert not evidence
        if question=='验证提示词':
            assert '不要套用其他平台惯例' in payload['messages'][0]['content']
            assert any(m['role']=='system' and '专属顾问{小优}' in m['content'] and 'searchProducts' in m['content'] for m in payload['messages'])
            assert payload['temperature']==0.35 and payload['max_tokens']==512, payload.keys()
            event(dict(role='assistant',content='配置生效'),'stop')
            return
        if question=='请只回复 OK':
            event(dict(role='assistant',content='OK'),'stop')
            return
        assert payload['tools']
        if question=='我想买一个笔记本':
            assert '笔记本电脑' in payload['messages'][0]['content']
            event(dict(role='assistant',content='预算和主要用途是什么？'),'stop')
            return
        if question in ('5000-8000元，游戏娱乐多一些，高性能','对比游戏本和轻薄本','有适合潜水的笔记本吗？'):
            assert 'minPrice' in payload['tools'][0]['function']['parameters']['properties']
            results=[json.loads(m['content']) for m in payload['messages'] if m['role']=='tool']
            gaming=question.startswith('5000')
            if gaming:
                assert any(m['content']=='我想买一个笔记本' for m in payload['messages'])
                # Missing bounds from the model must not broaden the buyer's explicit range.
                searches=[dict(keyword='笔记本',maxPrice=8000),dict(keyword='游戏本'),dict(keyword='轻薄本')]
            else:
                searches=[dict(keyword='笔记本',minPrice=5999,maxPrice=8299)]
            if len(results)<len(searches):
                args=json.dumps(searches[len(results)])
                tool=dict(index=0,id='search_'+str(len(results)),type='function',function=dict(name='searchProducts',arguments=args))
                event(dict(role='assistant',tool_calls=[tool]))
                event({},'tool_calls')
                return
            prices={v['price'] for row in results[0] for v in row['variants']}
            assert all('skuId' not in v for group in results for row in group for v in row['variants'])
            if gaming:
                assert 5999 in prices and all(5000<=n<=8000 for n in prices),prices
                assert results[1][0]['totalStock']==26 and results[1][0]['minPrice']==7499 and results[2]
                event(dict(role='assistant',content='推荐 **独显游戏'))
                event(dict(content='笔记本**（深空灰 16G+1T），7,499 元。'),'stop')
            elif question.startswith('对比'):
                assert prices=={5999,6499,7499,8299},prices
                event(dict(role='assistant',content='**独显游戏笔记本** ¥7499，**轻薄笔记本电脑** 5999 元。'),'stop')
            else:
                event(dict(role='assistant',content='没有查到符合要求的商品。'),'stop')
            return
        laptop = question in ('轻薄笔记本电脑有什么颜色', '6000 元以内呢？')
        limited = question == '6000 元以内呢？'
        if last['role'] == 'tool':
            products = json.loads(last['content'])
            if laptop:
                assert len(products) == 1 and products[0]['name'] == '轻薄笔记本电脑'
                product = products[0]
                variants = product['variants']
                actual = {v['attrs']['颜色']: (v['skuName'], v['price'], v['stock']) for v in variants}
                expected = {'银灰色': ('银灰色', 5999, 30)}
                if not limited:
                    expected['深空灰'] = ('深空灰', 6499, 20)
                assert actual == expected, actual
                assert product['minPrice'] == 5999 and product['totalStock'] == (30 if limited else 50)
                for color, (_, price, stock) in actual.items():
                    event(dict(content=f'{color} {price:g}元 {stock}件'))
            else:
                assert products[0]['name'] in ('无线降噪耳机','入耳式无线降噪耳机')
                event(dict(role='assistant', content='推荐'))
                event(dict(content=products[0]['name']))
            event({}, 'stop')
        else:
            if last['content'] == '还有吗':
                assert any('推荐无线降噪耳机' in str(m) for m in payload['messages'])
            params = dict(keyword='轻薄笔记本电脑') if laptop else dict(keyword='耳机', maxPrice=600)
            if limited:
                params['maxPrice'] = 6000
            args = json.dumps(params)
            tool = dict(index=0, id='call_1', type='function', function=dict(name='searchProducts', arguments=args))
            event(dict(role='assistant', tool_calls=[tool]))
            event({}, 'tool_calls')
        self.wfile.write(b'data: [DONE]\n\n')


def run(tmp, jar=JAR, rabbit=False):
    if not __debug__:
        sys.exit('Run tests without Python -O / PYTHONOPTIMIZE (assertions required)')
    processes = {}
    verified_mysql = False

    def launch(name, cmd, port, env=None):
        with (tmp / (name + '.log')).open('wb') as log:
            proc = sp.Popen(cmd, stdout=log, stderr=sp.STDOUT, cwd=tmp, env=env)
        processes[name] = proc
        for _ in range(200):
            if proc.poll() is not None:
                raise RuntimeError(f'{name} exited with status {proc.returncode}')
            try:
                socket.create_connection((HOST, port), .3).close()
                return
            except OSError:
                time.sleep(.3)
        raise RuntimeError(name + ' timeout')

    for port in (33481, 15393, 18392, 18393, 18493):
        with socket.socket() as sock:
            sock.bind((HOST, port))
    datadir = tmp / 'mysql'
    mysql = ['mysqld', '--no-defaults', '--datadir=' + str(datadir), '--console']
    client = ['mysql', '--no-defaults', '--default-character-set=utf8mb4', '-uroot', '-h' + HOST, '-P33481']
    try:
        with (tmp / 'init.log').open('wb') as log:
            sp.run(mysql + ['--initialize-insecure'], check=True, cwd=tmp, stdout=log, stderr=sp.STDOUT)
        launch('mysql', mysql + ['--bind-address=' + HOST, '--port=33481', '--mysqlx=OFF', '--secure-file-priv=NULL'], 33481)
        launch('redis', ['redis-server', '--bind', HOST, '--port', '15393', '--save', '', '--maxmemory', '64mb'], 15393)
        actual = sp.check_output(client + ['-N', '-B', '-r', '-e', 'SELECT @@datadir'], text=True).strip()
        if not datadir.samefile(actual):
            raise RuntimeError('Test MySQL data directory mismatch, refusing to initialize')
        verified_mysql = True
        with (ROOT / 'mall/src/main/resources/db/schema.sql').open('rb') as schema:
            sp.run(client, stdin=schema, check=True)
        for migration_index in range(2):  # 增量脚本需可重复执行
            for path in upgrades():
                if migration_index == 0 and path.name == 'phase4a.sql':  # 模拟上一版已有启停状态和密文，验证升级不会重置它们
                    sp.run(client + ['mall','-e',"INSERT INTO ai_settings VALUES(1,0,'https://example.com','old','fixture-cipher')"],check=True)
                with path.open('rb') as migration:
                    sp.run(client + ['mall'], stdin=migration, check=True)
            if migration_index == 0:  # 模拟服务处理过程中断；重跑迁移不能丢掉原文件
                sp.run(client + ['mall','-e',"""
                    INSERT INTO knowledge_base(name) VALUES('migration');
                    INSERT INTO knowledge_document(base_id,filename,file_size,source,status,attempt,started)
                    VALUES(LAST_INSERT_ID(),'restart.txt',8,'restored','SPLITTING',1,NOW()-INTERVAL 6 MINUTE);
                """],check=True)
        # B2 存量 FAQ：原始文件切成 8 片，向量通过片段外键关联。只写入上方校验过的临时库。
        guide=(ROOT/'商城客服知识库.md').read_text(encoding='utf-8-sig').strip()
        parts=[]
        start=0
        while start<len(guide):
            end=min(start+500,len(guide))
            if end<len(guide):
                end=next((i for i in range(end,start+250,-1) if guide[i-1] in '\n。！？；.!?;'),end)
            parts.append(guide[start:end].strip())
            if end==len(guide): break
            start=end-50
        assert len(parts)==8
        seed="""
            INSERT INTO knowledge_document(base_id,filename,file_size,source,status,attempt,chunk_count)
            SELECT id,'legacy.md',%d,UNHEX('%s'),'READY',1,8 FROM knowledge_base WHERE name='migration';
            SET @doc=LAST_INSERT_ID();
            INSERT INTO knowledge_index(base_id,profile_id,endpoint,model,status,total,completed,dimensions)
            SELECT id,999999,'https://example.invalid','old','READY',8,8,2 FROM knowledge_base WHERE name='migration';
            SET @idx=LAST_INSERT_ID();
        """ % (len(guide.encode()),guide.encode().hex())
        for i,part in enumerate(parts,1):
            seed+=f"INSERT INTO knowledge_chunk VALUES(@doc,{i},UNHEX('{part.encode().hex()}'));\n"
            seed+=f"INSERT INTO knowledge_vector VALUES(@idx,@doc,{i},UNHEX('000000003f800000'));\n"
        sp.run(client+['mall'],input=seed.encode(),check=True)
        legacy = sp.check_output(client + ['mall','-NBr','-e',
            "SELECT enabled,managed,model,encrypted_key FROM ai_settings WHERE id=1"],text=True)
        assert legacy.strip().split()==['0','1','old','fixture-cipher']
        print('PASS repeatable fourth-stage migration preserves previous model and ciphertext')
        with ThreadingHTTPServer((HOST, 18493), Model) as server:
            threading.Thread(target=server.serve_forever, daemon=True).start()
            env = {k: v for k, v in os.environ.items() if not k.upper().startswith(
                ('SPRING_', 'MALL_', 'AI_', 'REDIS_', 'MYSQL_', 'SERVER_', 'JAVA_TOOL_OPTIONS'))}
            env.update(MYSQL_HOST=HOST, MYSQL_PORT='33481', MYSQL_USER='root', MYSQL_DB='mall',
                       SPRING_DATASOURCE_PASSWORD='', SPRING_DATA_REDIS_PASSWORD='', REDIS_HOST=HOST,
                       REDIS_PORT='15393', AI_API_KEY='test-only', AI_BASE_URL='http://127.0.0.1:18493',
                       MALL_AGENT_CART_PLAN_SECONDS='5', MALL_AI_REQUESTS_PER_MINUTE='8', AI_MODEL='mock', SERVER_PORT='18392', SERVER_ADDRESS=HOST,
                       MALL_ADMIN_PASSWORD='isolated-' + secrets.token_hex(10), JWT_SECRET=secrets.token_hex(32),
                       MALL_PAY_SECRET=secrets.token_hex(32), SPRING_PROFILES_ACTIVE='prod',
                       MYSQL_PASSWORD='', REDIS_PASSWORD='', LOGGING_FILE_NAME=str(tmp / 'app.log'),
                       MALL_ORDER_TIMEOUT_SECONDS='15', MALL_ORDER_SCAN_INTERVAL_MS='500')
            # A whole storefront's fixtures run from one IP and one admin in a minute.
            env.update(MALL_GUARD_LOGIN='200',MALL_GUARD_REGISTER='200',MALL_GUARD_READ='2000',
                       MALL_GUARD_WRITE='1200',MALL_GUARD_ORDER='100',MALL_GUARD_PARALLEL='1')
            env.update(MALL_DELIVERY_INTERVAL_MS='150',MALL_DELIVERY_RABBIT=str(rabbit).lower())
            if rabbit:
                import pika
                env.update(SPRING_RABBITMQ_HOST=HOST,SPRING_RABBITMQ_PORT='15683',
                           MALL_DELIVERY_QUEUE='mall.notification.isolated')
            # Disposable records: rolled-back insert, abandoned claims, lost receipt, exhausted lease.
            sp.run(client+['mall'],input=b"""
                START TRANSACTION;
                INSERT INTO message_outbox(event_id,business_key,recipient,kind,title,body)
                    VALUES(UUID(),'rollback',999999,'shipment','rollback','private');
                ROLLBACK;
                INSERT INTO message_outbox(event_id,business_key,recipient,kind,title,body,state,attempts)
                    VALUES(UUID(),'orphan',999999,'shipment','orphan','private','SENDING',1),
                          (UUID(),'receipt',999999,'shipment','receipt','private','SENT',1),
                          (UUID(),'exhausted',999999,'refund','exhausted','private','SENDING',6);
            """,check=True)
            command=['java', '-Dfile.encoding=UTF-8', '-jar', str(jar)]
            if rabbit:
                # Refuse AMQP connections only for this process. Never stop a shared broker.
                with socket.socket() as unavailable:
                    unavailable.bind((HOST,0))
                    offline=dict(env,SPRING_RABBITMQ_PORT=str(unavailable.getsockname()[1]))
                    launch('offline-api',command,18392,offline)
                    for _ in range(100):
                        state=sp.check_output(client+['mall','-NBr','-e',
                            "SELECT state,failure FROM message_outbox WHERE business_key='orphan'"],text=True)
                        if state.split()==['RETRY','PUBLISH_ERROR']: break
                        time.sleep(.1)
                    else: raise AssertionError('broker outage did not schedule a retry')
                    processes['offline-api'].terminate()
                    processes['offline-api'].wait(timeout=20)
                    print('PASS unavailable RabbitMQ leaves a durable retry before API restart')
            launch('api',command,18392,env)
            time.sleep(2)
            sp.run([sys.executable, '-X', 'utf8', str(ROOT / 'tests/smoke.py')],
                   env=dict(env, MALL_TEST_ISOLATED='1'), check=True)
            def scalar(sql):
                return sp.check_output(client+['mall','-NBr','-e',sql],text=True).strip()
            if rabbit:
                # Publish an identical ID repeatedly, then a sentinel. Consumption of the sentinel
                # proves the listener drained the preceding deliveries on this dedicated queue.
                connection=pika.BlockingConnection(pika.ConnectionParameters(HOST,15683))
                try:
                    channel=connection.channel()
                    channel.confirm_delivery()
                    new_id=scalar('SELECT UUID()')
                    sentinel=scalar('SELECT UUID()')
                    scalar(f"""INSERT INTO message_outbox(event_id,business_key,recipient,kind,title,body,state,next_at)
                        VALUES ('{new_id}','duplicate',999999,'shipment','duplicate','test','SENT',NULL),
                               ('{sentinel}','last',999999,'shipment','last','test','SENT',NULL)""")
                    for eid in [new_id]*8+[sentinel]:
                        channel.basic_publish('',env['MALL_DELIVERY_QUEUE'],eid.encode(),mandatory=True)
                    for _ in range(100):
                        if scalar("SELECT state FROM message_outbox WHERE business_key='last'")=='DONE': break
                        time.sleep(.1)
                    assert scalar("SELECT COUNT(*) FROM shop_message WHERE title IN ('duplicate','last')")== '2'
                    print('PASS real RabbitMQ repeated delivery and receipt barrier')
                finally:
                    connection.close()
            assert scalar("SELECT COUNT(*) FROM shop_message WHERE title IN ('orphan','receipt','exhausted','rollback')")== '3'
            for _ in range(100):
                if scalar("SELECT COUNT(*) FROM message_outbox WHERE state!='DONE' OR body IS NOT NULL OR next_at IS NOT NULL")== '0': break
                time.sleep(.1)
            else: raise AssertionError('outbox was not drained or payload retained')
            assert scalar('SELECT SUM(held) FROM flash_sale')=='0'
            assert scalar("SELECT COUNT(*) FROM flash_request WHERE state='RELEASED' AND receiver_info IS NULL AND next_at IS NULL")== '10'
            assert scalar("SELECT COUNT(DISTINCT order_no) FROM shop_message WHERE kind='flash'")== '10'
            assert scalar("SELECT COUNT(*) FROM shop_message WHERE kind='flash'")== '10'
            print('PASS flash: SQL quota balance, command snapshot cleanup and one notification per order')
            counts=sp.check_output(client + ['mall','-NBr','-e',
                "SELECT (SELECT COUNT(*) FROM knowledge_document),(SELECT COUNT(*) FROM knowledge_chunk),"
                "(SELECT COUNT(*) FROM knowledge_index),(SELECT COUNT(*) FROM knowledge_vector),(SELECT COUNT(*) FROM ai_chat_source)"],text=True)
            assert counts.strip().split()==['0']*5
            print('PASS cascading cleanup of knowledge files, chunks, indexes and vectors')
            # Second JVM: independent Caffeine, same disposable MySQL and Redis.
            from urllib.request import build_opener, ProxyHandler, Request
            http=build_opener(ProxyHandler({}))
            def call(path,token='',body=None,method=None,port=18392,code=0):
                headers={'Content-Type':'application/json'}
                if token: headers['Authorization']='Bearer '+token
                request=Request(f'http://127.0.0.1:{port}/api/'+path,
                                json.dumps(body).encode() if body else None,headers,method=method)
                with http.open(request,timeout=15) as response:
                    result=json.load(response)
                assert result['code']==code,(path,result['code'])
                return result['data']
            def denied(path,token,code,status=429,port=18392):
                from urllib.error import HTTPError
                try: call(path,token,dict(message='推荐耳机'),port=port)
                except HTTPError as e:
                    assert e.code==status and int(e.headers['Retry-After'])>0 and json.load(e)['code']==code
                else: raise AssertionError('expected guard rejection')
            panel='admin/product-cache'
            token=call('auth/login',body=dict(username='admin',password=env['MALL_ADMIN_PASSWORD']))['token']
            second=dict(env,SERVER_PORT='18393',LOGGING_FILE_NAME=str(tmp / 'second.log'))
            launch('second-api',['java','-Xmx256m',*command[1:]],18393,second)
            try:
                category=call('admin/categories',token,dict(name='双实例回归',sort=3,parentId=0))
                product=dict(name='第一版',categoryId=category,status=1,skus=[dict(skuName='标准',price=30,stock=5)])
                pid=call('admin/products',token,product)
                path=f'products/{pid}'
                old=call(path)
                assert call(path,port=18393)==old and call(panel,token,port=18393)['shared']['hits']==1
                assert call(path,port=18393)==old and call(panel,token,port=18393)['hits']==1
                revision=dict(product,name='第二版',skus=[dict(old['skus'][0],originalStock=5,price=25,skuName='升级版')])
                call('admin/'+path,token,revision,'PUT')
                # Node B has a live L1 copy of revision 1 and must not combine it with revision 2 prices.
                current=call(path,port=18393)
                assert current['name']=='第二版' and current['skus'][0]['skuName']=='升级版' and current['price']==25
                assert call(path)==current
                call('admin/products/status',token,dict(ids=[pid],status=0),'PUT',port=18393)
                call(path,code=3002)
                print('PASS cache: two JVMs, shared Redis hit, local reuse, cross-instance edit and unpublish')
                from concurrent.futures import ThreadPoolExecutor
                guard='admin/protection'
                buyer=call('auth/login',body=dict(username='guardquota',password='test-pass'))['token']
                left=call('ai/quota',buyer)['remaining']
                with ThreadPoolExecutor(1) as pool:
                    job=pool.submit(call,'ai/chat',buyer,dict(message='推荐耳机并发测试'))
                    for _ in range(60):
                        if call(guard,token,port=18393)['ai']['shared']['active']==1: break
                        time.sleep(.02)
                    else: raise AssertionError('second JVM did not observe active chat')
                    denied('ai/chat/stream',buyer,7005,port=18393)
                    denied('ai/chat',token,7005,port=18393)
                    assert '无线降噪耳机' in job.result()['content']
                assert call('ai/quota',buyer,port=18393)['remaining']==left-1
                assert call(guard,token,port=18393)['ai']['shared']['active']==0
                print('PASS guard: cross-JVM personal and global concurrency, denied turns free, completion releases slot')
            finally:
                processes['second-api'].terminate()
                processes['second-api'].wait(timeout=20)
            # Only stop the Redis process created above; never contact a demo or shared instance.
            expected=call('products/1')
            call(panel+'/local',token,method='DELETE')
            prior=call(panel,token)['shared']
            processes['redis'].terminate()
            processes['redis'].wait(timeout=10)
            assert call('products/1')==expected
            failure=call(panel,token)['shared']
            denied('ai/chat',buyer,7006,status=503)
            assert call('ai/chat',buyer,dict(message='我的订单'))['content']
            down=call(guard,token)
            assert down['api']['localChecks']>0 and down['ai'].get('shared') is None
            print('PASS guard: Redis outage blocks external AI, local order inquiry and ordinary reads still work')
            assert failure['errors']>prior['errors'] and failure['coolingDown'] and failure['loads']==prior['loads']+1
            launch('restored-redis',['redis-server','--bind',HOST,'--port','15393','--save','','--maxmemory','64mb'],15393)
            for _ in range(100):
                if not call(panel,token)['shared']['coolingDown']: break
                time.sleep(.1)
            call(panel+'/local',token,method='DELETE')
            assert call('products/1')==expected
            call(panel+'/local',token,method='DELETE')
            assert call('products/1')==expected and call(panel,token)['shared']['hits']>failure['hits']
            print('PASS cache: isolated Redis outage, MySQL fallback, reconnect and shared cache recovery')
            assert '无线降噪耳机' in call('ai/chat',buyer,dict(message='推荐耳机'))['content']
            print('PASS guard: AI resumes after Redis reconnect')
            # 独立库、相同签名密钥：验证开关和凭证隔离，不复用普通站的商品或账号。
            from urllib.error import HTTPError
            def blocked(path,who='',method='GET',port=18393,status=401):
                try: call(path,who,method=method,port=port)
                except HTTPError as e:
                    assert e.code==status,(path,e.code)
                else: raise AssertionError('unexpected permission: '+path)
            assert call('demo/status') is False
            blocked('demo/guest',token,'POST',18392,403)
            blocked('demo/guest','','POST',18392)
            schema=(ROOT/'mall/src/main/resources/db/schema.sql').read_text(encoding='utf-8-sig')
            sp.run(client,input=schema.replace('`mall`','`showcase`').encode(),check=True)
            for path in upgrades():
                sp.run(client+['showcase'],input=path.read_bytes(),check=True)
            def demoSql(sql):
                return sp.check_output(client+['showcase','-NBr','-e',sql],text=True).strip()
            showcase=dict(env,SERVER_PORT='18393',MYSQL_DB='showcase',MALL_DEMO_ENABLED='true',MALL_DEMO_SEED_PRODUCTS='true',
                          MALL_DEMO_CLEANUP_MS='500',MALL_DEMO_AI_OUTBOUND='60',MALL_DELIVERY_RABBIT='false',LOGGING_FILE_NAME=str(tmp/'showcase.log'))
            calls=Model.requests
            launch('showcase-api',['java','-Xmx256m',*command[1:]],18393,showcase)
            def demo(path,*args,**kwargs): return call(path,*args,port=18393,**kwargs)
            assert demo('demo/status') is True
            # 分类聚合与筛选基于完整目录，不能按分页后当前屏幕的图片/标题猜类型。
            from urllib.parse import urlencode
            for _ in range(50):
                if demoSql('SELECT COUNT(*) FROM product_sku')=='48': break
                time.sleep(.1)
            for _ in range(120):
                if demoSql('SELECT COUNT(*) FROM orders WHERE user_id<0')=='240': break
                time.sleep(.1)
            assert demoSql('SELECT COUNT(*) FROM orders WHERE user_id<0')=='240'
            assert demoSql('SELECT COUNT(DISTINCT DATE(pay_time)) FROM orders')=='30'
            assert demoSql('SELECT COUNT(DISTINCT sku_id) FROM order_item')=='48'
            assert demoSql('SELECT COUNT(DISTINCT spu_id) FROM review')=='24'
            assert demoSql('SELECT COUNT(*) FROM flash_request WHERE state="ORDERED"')=='9'
            assert demoSql('SELECT COUNT(*) FROM message_outbox WHERE state!="DONE"')=='0'
            assert demoSql('SELECT COUNT(*) FROM ai_agent_execution')=='1'
            assert demoSql('SELECT COUNT(*) FROM ai_invocation')=='0' and Model.requests==calls
            assert demoSql("""SELECT COUNT(*) FROM orders o LEFT JOIN order_benefit b ON b.order_no=o.order_no
                LEFT JOIN payment p ON p.order_id=o.id LEFT JOIN shipment s ON s.order_no=o.order_no
                WHERE b.order_no IS NULL OR o.total_amount<>(SELECT SUM(total_price) FROM order_item WHERE order_id=o.id)
                OR o.pay_amount<>o.total_amount+o.freight-b.member_discount-b.coupon_discount-b.points_used/100
                OR (o.pay_time IS NULL)<>(p.id IS NULL) OR p.amount<>o.pay_amount OR p.status<>IF(o.status=5,3,1)
                OR (o.ship_time IS NULL)<>(s.order_no IS NULL) OR o.ship_time<>s.shipped OR o.update_time>NOW()
                OR b.reversed<>(o.status IN (4,5))""")=='0'
            assert demoSql("""SELECT COUNT(*) FROM order_item i JOIN orders o ON o.id=i.order_id
                LEFT JOIN stock_record s ON s.order_no=i.order_no AND s.sku_id=i.sku_id
                WHERE s.id IS NULL OR i.quantity<>s.quantity OR s.status<>IF(o.status IN (4,5),2,1)""")=='0'
            assert demoSql("""SELECT COUNT(*) FROM reward_account a WHERE a.points<>(SELECT COALESCE(SUM(points_delta),0)
                FROM reward_ledger l WHERE l.user_id=a.user_id) OR a.growth<>(SELECT COALESCE(SUM(growth_delta),0)
                FROM reward_ledger l WHERE l.user_id=a.user_id)""")=='0'
            assert demoSql("""SELECT COUNT(*) FROM order_benefit b LEFT JOIN user_coupon c ON b.user_id=c.user_id AND b.coupon_id=c.campaign_id
                WHERE b.coupon_id IS NOT NULL AND (c.user_id IS NULL OR NOT (c.order_no <=> IF(b.reversed,NULL,b.order_no)))""")=='0'
            assert demoSql("""SELECT COUNT(*) FROM user_coupon u JOIN coupon_campaign c ON c.id=u.campaign_id
                LEFT JOIN orders o ON o.order_no=u.order_no WHERE u.claimed_at<c.starts OR u.claimed_at>=c.ends
                OR o.create_time<u.claimed_at OR o.create_time>=c.ends""")=='0'
            assert demoSql('SELECT COUNT(DISTINCT decision) FROM refund_request')=='3'
            print('PASS showcase history: rolling 30 days, payments, line totals, stock, coupon, points, refunds, local tool execution')
            catalog=demo('products?categoryId=1&pageSize=30')
            assert catalog['total']==len({p['mainImage'] for p in catalog['records']})==24
            assert [demo('products?categoryId='+str(c))['total'] for c in (11,12,13)]==[8,8,8]
            audio=next(c for root in demo('categories') for c in root['children'] if c['id']==13)
            assert {f['kind'] for f in audio['filters']}=={'入耳式','半入耳式','头戴式','耳挂式','蓝牙音箱'}
            for filters,n in [(dict(kind='入耳式'),2),(dict(kind='头戴式'),3),(dict(feature='主动降噪'),2),
                              (dict(kind='头戴式',feature='空间音频'),1),(dict(kind='半入耳式',feature='运动防汗'),0)]:
                assert demo('products?categoryId=13&pageSize=1&'+urlencode(filters))['total']==n
            pictures=set()
            for item in catalog['records']:
                detail=demo('products/'+str(item['id']))
                assert detail['detail'] and detail['images']==[s['image'] for s in detail['skus']]
                assert len({s['attrs']['颜色'] for s in detail['skus']})==2
                pictures.update(detail['images'])
            assert len(pictures)==48 and all((ROOT/'mall-shop/public'/img.lstrip('/')).is_file() for img in pictures)
            demoSql('UPDATE product_sku SET stock=7 WHERE id=25; UPDATE product_spu SET sales=55 WHERE id=13')
            version=demoSql('SELECT SUM(content_version) FROM product_spu')
            sp.run(client+['showcase'],input=(ROOT/'mall/src/main/resources/db/showcase-seed-products.sql').read_bytes(),check=True)
            assert demoSql('SELECT SUM(content_version) FROM product_spu')==version
            assert demoSql('SELECT stock FROM product_sku WHERE id=25')=='7'
            assert demoSql('SELECT sales FROM product_spu WHERE id=13')=='55'
            print('PASS showcase catalog: 24 products, 48 variant images, exact filters, repeat seed')
            blocked('user/info',token)
            blocked('auth/login',method='POST')
            blocked('auth/register',method='POST')
            one,two=[demo('demo/guest',method='POST') for _ in range(2)]
            # A restart on the existing volume must not duplicate snapshots or lose either private account.
            processes['showcase-api'].terminate()
            processes['showcase-api'].wait(timeout=20)
            # Simulate a night of downtime. Shift only the synthetic calendar back, never a guest.
            calendar=(ROOT/'mall/src/main/resources/db/showcase-calendar.sql').read_text(encoding='utf8')
            demoSql('SET @days=-1;'+calendar.split(';',1)[1])
            assert demoSql('SELECT DATEDIFF(CURRENT_DATE,MAX(pay_time)) FROM orders WHERE user_id<0')=='1'
            own_time=demoSql('SELECT MAX(create_time) FROM orders WHERE user_id>0')
            launch('showcase-restart',['java','-Xmx256m',*command[1:]],18393,showcase)
            for _ in range(120):
                if 'Showcase history ready' in (tmp/'showcase-restart.log').read_text(encoding='utf8',errors='replace'): break
                time.sleep(.1)
            else: raise AssertionError('showcase restart did not finish')
            assert demoSql('SELECT COUNT(*) FROM orders WHERE user_id<0')=='240'
            assert demoSql('SELECT COUNT(*) FROM ai_agent_execution')=='1'
            assert demoSql('SELECT stock FROM product_sku WHERE id=25')=='7'
            assert demoSql('SELECT sales FROM product_spu WHERE id=13')=='55'
            assert demoSql('SELECT DATEDIFF(CURRENT_DATE,MAX(pay_time)) FROM orders WHERE user_id<0')=='0'
            assert demoSql('SELECT MAX(create_time) FROM orders WHERE user_id>0')==own_time
            assert demoSql('SELECT COUNT(*) FROM shipment s JOIN orders o USING(order_no) WHERE s.shipped<>o.ship_time')=='0'
            stockBefore=demoSql('SELECT SUM(stock) FROM product_sku')
            assert demoSql('SELECT COUNT(*) FROM login_event')=='2'
            assert demoSql('SELECT COUNT(*) FROM staff_role r JOIN `user` u ON u.id=r.user_id WHERE u.status=1 AND u.id<0')=='3'
            assert demoSql('SELECT COUNT(*) FROM shop_image')=='72'
            assert demoSql('SELECT COUNT(*) FROM knowledge_vector WHERE OCTET_LENGTH(embedding)=1024')=='4'
            assert demoSql('SELECT COUNT(*) FROM ai_chat_source')=='1'
            assert demoSql('SELECT COUNT(*) FROM ai_agent_store')=='0'
            assert demoSql('SELECT COUNT(*) FROM ai_invocation')=='0'
            assert demoSql('SELECT COUNT(*) FROM ai_rag_config WHERE enabled=1')=='0'
            assert Model.requests==calls
            a,b=one['token'],two['token']
            uid=one['user']['id']
            assert one['user']['role']=='DEMO' and demo('user/info',a)==one['user']!=two['user']
            blocked('user/info',a,port=18392)
            mine=demo('orders',a)
            assert {o['status'] for o in mine}=={2,3,5,6}
            no=mine[0]['orderNo']
            assert demo('messages',a)['total']>=6 and demo('user/favorites',a)
            assert demo('benefits',a)['account']['growth']==499
            assert demo('admin/flash-sales',a)['page']['total']==3
            assert demo('admin/statistics',a)['totals']['paidOrders']==206
            trend=demo('admin/statistics/period?days=30',a)['trend']
            assert len(trend)==30 and sum(x['orders'] for x in trend)==206 and sum(x['refunds'] for x in trend)==15
            assert sum(x['buyers'] for x in trend)==72 and sum(x['buyers'] for x in trend[-7:])>0
            assert demo('orders/'+no,a)['status']==2 and demo('orders',b)[0]['orderNo']!=no
            demo('orders/'+no,b,code=1003)
            carts=demo('cart',a)
            coupon=demo('coupons?mine=true',a)['records'][0]['id']
            assert coupon!=demo('coupons?mine=true',b)['records'][0]['id']
            quote=demo('orders/quote',a,dict(cartIds=','.join(str(x['id']) for x in carts),couponId=coupon))
            replay=demo('demo/replay',a,method='POST')
            assert len(replay['steps'])==5 and not replay['before']['withinBudget'] and replay['after']['withinBudget']
            assert replay['after']['payAmount']==quote['payAmount']==6398 and demo('cart',a)==carts
            assert demo('demo/replay?budget=6300',a,method='POST')['after']['overBudget']==98
            demo('cart/'+str(carts[0]['id']),a,method='DELETE')
            assert len(demo('cart',a))==1 and len(demo('cart',b))==2
            address=demo('addresses',a)[0]
            remaining=demo('cart',a)
            order_quote=demo('orders/quote',a,dict(cartIds=','.join(str(x['id']) for x in remaining)))
            submitted=demo('orders',a,dict(addressId=address['id'],cartIds=','.join(str(x['id']) for x in remaining),
                                           expectedPayAmount=order_quote['payAmount'],idempotentToken='showcase-order-test'))
            submitted_no=submitted['orderNo']
            assert submitted['status']==0 and demo('orders/'+submitted_no,a)['status']==0 and demo('cart',a)==[]
            blocked('pay/create',a,'POST',port=18393,status=403)
            blocked('pay/callback',a,'POST',port=18393,status=403)
            turn=demo('ai/chat',a,dict(message='我现在有什么订单？'))
            assert no in turn['content'] and not demo('ai/sessions',b)
            demo('ai/sessions/'+turn['sessionKey']+'/messages',b,code=1004)
            assert '无线降噪耳机' in demo('ai/chat',a,dict(message='推荐耳机'))['content']
            assert Model.requests>calls and demo('ai/quota',a)['limit']==20 and demo('ai/quota',a)['remaining']==19
            assert demo('ai/quota',b)['remaining']==20
            assert int(demoSql('SELECT COUNT(*) FROM ai_invocation'))>0
            intro=demo('ai/chat',a,dict(message='我想买一个笔记本'))
            assert 'products' not in intro
            question=dict(sessionKey=intro['sessionKey'],message='5000-8000元，游戏娱乐多一些，高性能')
            req=Request('http://127.0.0.1:18393/api/ai/chat/stream',json.dumps(question).encode(),
                        {'Authorization':'Bearer '+a,'Content-Type':'application/json'})
            with http.open(req,timeout=15) as response:
                stream=response.read().decode().replace('\r','')
            assert 'event:done' in stream and 'event:failure' not in stream,stream
            meta=next(json.loads(part.split('data:',1)[1])['value'] for part in stream.split('\n\n') if part.startswith('event:meta'))
            cards=meta['products']
            assert len(cards)==1 and cards[0]['name']=='独显游戏笔记本',cards
            assert cards[0]['variants']==[dict(skuId=37,skuName='深空灰 16G+1T',price=7499,stock=26)],cards
            history=demo('ai/sessions/'+intro['sessionKey']+'/messages',a)
            assert history[-1]['products']==cards and history[-1]['messageId']==meta['messageId']
            compare=demo('ai/chat',a,dict(message='对比游戏本和轻薄本'))
            assert [p['spuId'] for p in compare['products']]==[19,3],compare
            assert [[v['price'] for v in p['variants']] for p in compare['products']]==[[7499],[5999]]
            assert 'products' not in demo('ai/chat',a,dict(message='有适合潜水的笔记本吗？'))
            print('PASS showcase chat: budget range, repeated searches, final SKU, SSE + history, comparison order and no match')
            # Every table except the explicit live storefront publication now has real or sample rows.
            tables=demoSql('SHOW TABLES').splitlines()
            empty=demoSql(' UNION ALL '.join(f"SELECT '{t}' WHERE NOT EXISTS (SELECT 1 FROM `{t}`)" for t in tables))
            assert empty=='ai_agent_store',empty
            audit=(ROOT/'deploy/check-showcase.sql').read_text(encoding='utf8')
            results=demoSql(audit).splitlines()
            assert results[0]=='72' and results[1].split()[:5]==['240','30','206','15','5']
            assert results[3:6]==['0']*3 and {r.split()[0] for r in results[6:]}==set(tables)
            calls=Model.requests
            blocked('admin/orders')
            blocked('demo/tools')
            for path in ('admin/statistics','admin/statistics/period','admin/products','admin/products/1',
                         'admin/inventory','admin/banners','admin/announcements','admin/flash-sales',
                         'admin/product-cache','admin/protection','admin/orders/refunds'):
                demo(path,a)
            orders=demo('admin/orders',a)
            assert orders['total']==245 and {no,submitted_no}<={row['orderNo'] for row in orders['records']}
            assert no not in str(demo('admin/orders',b)) and submitted_no not in str(demo('admin/orders',b))
            shipments=demo('admin/orders/shipments',a)
            assert shipments['total']>200 and no in str(shipments)
            assert no not in str(demo('admin/orders/shipments',b))
            users=demo('admin/users',a)
            assert users['total']==73 and users['records'][0]['id']==uid and two['user']['username'] not in str(users)
            coupons=demo('admin/coupons',a)
            assert coupons['total']==4 and coupons['records'][0]['id']==coupon
            sample=demo('demo/users/-1/orders',a)
            assert len(sample)==5 and demo('demo/benefits/-1',a)['total']>0
            public=sample[0]['orderNo']
            snapshot=demo('demo/orders/8800000000000000230',a)['fulfillment']
            assert snapshot['shipments'] and snapshot['payment']['status']==3 and snapshot['refunds'][0]['decision']==1
            assert snapshot['benefits']['reversed'] and snapshot['benefits']['couponDiscount']==50 and snapshot['benefits']['pointsUsed']==300
            assert demo('demo/example-run',a)['state']=='DECLINED'
            refund_no=next(row['orderNo'] for row in mine if row['status']==5)
            refund=demo('demo/orders/'+refund_no,a)['fulfillment']
            assert refund['payment']['status']==3 and refund['payment']['amount']==refund['refunds'][0]['amount']
            assert demo('demo/orders/'+public,b)['items'] and demo('demo/orders/'+no,a)['fulfillment']['shipments']
            demo('orders/'+public,a,code=1003)
            for path in ('demo/orders/'+no,'demo/orders/'+submitted_no,f'demo/users/{uid}/orders',f'demo/benefits/{uid}'):
                demo(path,b,code=1004)
            assert demo('admin/orders?keyword='+submitted_no,b)['total']==0
            assert demo('admin/orders/refunds?keyword='+next(x['orderNo'] for x in mine if x['status']==6),b)['total']==0
            assert demo('admin/orders/shipments?keyword='+no,b)['total']==0
            assert demo('admin/users?keyword='+one['user']['username'],b)['total']==0
            assert demo('admin/statistics',a)['totals']['paidOrders']==206
            tools=demo('demo/tools',a)
            assert len(tools)==6 and all('inputSchema' in tool for tool in tools)
            hit=demo('demo/tools/test',a,dict(tool='searchProducts',arguments=dict(keyword='耳机')))
            assert hit['success'] and hit['output'][0]['name']=='入耳式无线降噪耳机'
            assert not demo('demo/tools/test',a,dict(tool='unknown',arguments={}))['success']
            assert Model.requests==calls
            for path,method in [('admin/orders/export','GET'),('admin/users/export','GET'),('admin/products/export','GET'),
                                ('admin/statistics/export','GET'),('admin/ai-settings','GET'),('admin/logs','GET'),
                                ('admin/agents','GET'),('admin/agents/tools/test','POST'),('admin/staff','GET'),
                                ('admin/product-cache/local','DELETE'),('admin/inventory','PUT'),('admin/users/1/orders','GET'),
                                ('admin/orders/'+no+'/fulfillment','GET'),('admin/orders/1/items','GET'),
                                ('admin/products','POST'),('pay/callback','POST'),
                                ('orders/'+no+'/receive','PUT'),('addresses','POST'),('user/profile','PUT')]:
                blocked(path,a,method,status=403)
            demoSql(f'UPDATE demo_guest SET expires_at=NOW()-INTERVAL 1 MINUTE WHERE user_id={uid}')
            blocked('user/info',a,status=401)
            demoSql(f'UPDATE demo_guest SET expires_at=NOW()-INTERVAL 6 MINUTE WHERE user_id={uid}')
            for _ in range(60):
                if demoSql(f'SELECT COUNT(*) FROM `user` WHERE id={uid}')=='0': break
                time.sleep(.1)
            else: raise AssertionError('guest cleanup not completed')
            for table in ('demo_guest','cart','user_address','user_coupon','orders','ai_chat_session','product_mark','reward_account','reward_ledger','order_benefit','message_read'):
                assert demoSql(f'SELECT COUNT(*) FROM {table} WHERE user_id={uid}')=='0',table
            for table in ('order_item','shipment','payment','stock_record','refund_request'):
                assert demoSql(f'SELECT COUNT(*) FROM {table} t LEFT JOIN orders o ON t.order_no=o.order_no WHERE o.id IS NULL')=='0',table
            assert demoSql(f'SELECT COUNT(*) FROM shop_message WHERE recipient={uid}')=='0'
            assert demoSql(f'SELECT COUNT(*) FROM coupon_campaign WHERE id={coupon}')=='0'
            assert demoSql('SELECT COUNT(*) FROM login_event')=='1'
            assert demoSql('SELECT SUM(stock) FROM product_sku')==stockBefore
            assert demoSql('SELECT COUNT(*) FROM ai_chat_message')=='4' and demo('user/info',b)==two['user']
            assert len(demo('orders',b))==4 and demo('admin/orders',b)['total']==244
            assert demoSql("SELECT COUNT(*) FROM `user` WHERE username='admin'")=='1'
            print('PASS showcase: isolated guests, real capped model chat, real offline tools, read-only admin, demo order submission without payment, expiry and scoped cleanup')
            server.shutdown()
    except Exception:
        for file in tmp.glob('*.log'):
            for line in file.read_text(encoding='utf8', errors='replace').splitlines():
                if 'ERROR' in line or 'Caused by:' in line:
                    print(line)
        raise
    finally:
        for name, proc in reversed(list(processes.items())):
            if proc.poll() is None:
                if name == 'mysql' and verified_mysql:
                    sp.run(['mysqladmin', '--no-defaults', '-h' + HOST, '-P33481', '-uroot', 'shutdown'], timeout=15)
                else:
                    proc.terminate()
                proc.wait(timeout=20)


if __name__ == '__main__':
    sp.run([sys.executable, str(ROOT / 'tests/check_layers.py')], check=True)
    if not JAR.is_file():
        sys.exit('Build mall with mvn package first')
    with tempfile.TemporaryDirectory(prefix='mall-test-') as directory:
        run(Path(directory))
