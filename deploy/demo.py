"""Windows local demo: persistent, isolated data and loopback-only services."""
import json
import os
from pathlib import Path
import secrets
import socket
import subprocess as sp
import sys
import time
from urllib.request import build_opener, ProxyHandler
from urllib.error import URLError
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / '.mall-demo'
STOP = DATA / 'stop'
HOST = '127.0.0.1'
JAR = ROOT / 'mall/target/mall-0.0.1-SNAPSHOT.jar'
MYSQL = ['--no-defaults', '-h' + HOST, '-P33482', '-uroot']
HTTP = build_opener(ProxyHandler({}))


def load_ai_config(path):
    # Explicit opt-in only: do not inherit credentials from other projects.
    if not path.is_file():
        return {}
    try:
        raw = json.loads(path.read_text(encoding='utf-8-sig'))
        if not isinstance(raw, dict):
            raise ValueError
        values = {key: raw.get(key, '').strip() for key in ('AI_BASE_URL', 'AI_MODEL', 'AI_API_KEY')}
        if not any(values.values()):
            return {}
        if not all(values.values()):
            raise ValueError
        base = values['AI_BASE_URL'].rstrip('/')
        for suffix in ('/v1/chat/completions', '/v1'):
            if base.endswith(suffix):
                base = base[:-len(suffix)]
                break
        url = urlsplit(base)
        local = url.hostname in ('localhost', '127.0.0.1', '::1')
        if (not url.hostname or url.username is not None or url.query or url.fragment
                or (url.scheme != 'https' and not (local and url.scheme == 'http'))):
            raise ValueError
        values['AI_BASE_URL'] = base
        return values
    except (ValueError, AttributeError):
        sys.exit('请检查 .mall-demo/ai.json：三项需同时填写或同时留空，远程服务请使用 HTTPS 地址。')


def start():
    DATA.mkdir(exist_ok=True)
    if not JAR.is_file():
        sys.exit('请先运行 mvn -f mall/pom.xml package')
    for name in ('mall-shop', 'mall-admin'):
        if not (ROOT / name / 'node_modules/vite/bin/vite.js').exists():
            sys.exit(f'请先运行 npm --prefix {name} ci')
    for port in (5173, 5174, 8080, 33482, 15394):
        with socket.socket() as sock:
            try:
                sock.bind((HOST, port))
            except OSError:
                sys.exit(f'本机端口 {port} 已在使用。若商城已启动，直接访问 http://localhost:5173/ 即可。')
    STOP.unlink(missing_ok=True)
    ai_file = DATA / 'ai.json'
    if not ai_file.exists():
        ai_file.write_text(json.dumps(dict(AI_BASE_URL='', AI_MODEL='', AI_API_KEY=''), indent=2) + '\n', encoding='utf-8')
    ai = load_ai_config(ai_file)
    db = DATA / 'mysql'
    config = DATA / 'local.json'
    if not config.exists():
        if db.exists():
            sys.exit('演示库已存在但缺少 local.json，不会覆盖已有数据。')
        keys = {k: secrets.token_hex(24) for k in ('db', 'redis', 'jwt', 'pay')}
        config.write_text(json.dumps(keys), encoding='ascii')
    keys = json.loads(config.read_text(encoding='ascii'))
    admin = DATA / 'admin.txt'
    if not admin.exists():
        admin.write_text(secrets.token_hex(12), encoding='ascii')
    env = {k:v for k,v in os.environ.items() if not k.upper().startswith(
        ('SPRING_', 'MYSQL_', 'REDIS_', 'MALL_', 'AI_', 'SERVER_', 'JWT_', 'LOGGING_'))}
    env.update(MYSQL_HOST=HOST, MYSQL_PORT='33482', MYSQL_DB='mall', MYSQL_USER='mall_demo',
               MYSQL_PASSWORD=keys['db'], REDIS_HOST=HOST, REDIS_PORT='15394', REDIS_PASSWORD=keys['redis'],
               MALL_ADMIN_PASSWORD=admin.read_text(encoding='ascii').strip(), JWT_SECRET=keys['jwt'],
               MALL_PAY_SECRET=keys['pay'], SPRING_PROFILES_ACTIVE='prod', SERVER_ADDRESS=HOST,
               SERVER_PORT='8080', LOGGING_FILE_NAME=str(DATA / 'app.log'))
    children = {}

    def launch(name, cmd, port, cwd=DATA, child_env=None):
        with (DATA / (name + '.log')).open('wb') as log:
            proc = sp.Popen(cmd, cwd=cwd, stdout=log, stderr=sp.STDOUT, env=child_env,
                            creationflags=sp.CREATE_NO_WINDOW)
        children[name] = proc
        for _ in range(240):
            if proc.poll() is not None:
                raise RuntimeError(f'{name} 启动失败，请检查 {DATA / (name + ".log")}')
            with socket.socket() as sock:
                sock.settimeout(.2)
                if sock.connect_ex((HOST,port)) == 0:
                    return
            time.sleep(.2)
        raise RuntimeError(name + ' 启动超时')

    server = ['mysqld', '--no-defaults', '--datadir=' + str(db), '--console']
    first = not db.exists()
    # Only a newly created data directory is ever seeded, never the user's running MySQL.
    if first:
        print('首次启动：正在初始化独立演示库…')
        with (DATA / 'init.log').open('wb') as log:
            sp.run(server + ['--initialize-insecure'], cwd=DATA, stdout=log, stderr=sp.STDOUT, check=True)
    mysql_env = dict(env, MYSQL_PWD=keys['db'] if not first else '')
    owned = False
    try:
        launch('mysql', server + ['--bind-address='+HOST, '--port=33482', '--mysqlx=OFF', '--secure-file-priv=NULL'], 33482)
        client = ['mysql', *MYSQL, '--default-character-set=utf8mb4']
        actual = sp.check_output(client + ['-NBr', '-e', 'SELECT @@datadir'], env=mysql_env, text=True).strip()
        if not db.samefile(actual):
            raise RuntimeError('演示库目录不匹配，已停止。')
        owned = True
        if first:
            sql = (ROOT / 'mall/src/main/resources/db/schema.sql').read_text(encoding='utf-8-sig')
            sql = '\n'.join(line for line in sql.splitlines() if not line.strip().upper().startswith('DROP '))
            setup = f"""ALTER USER 'root'@'localhost' IDENTIFIED BY '{keys['db']}';
                CREATE USER 'mall_demo'@'127.0.0.1' IDENTIFIED BY '{keys['db']}';
                GRANT SELECT, INSERT, UPDATE, DELETE ON mall.* TO 'mall_demo'@'127.0.0.1';
                """
            sp.run(client, input=(setup + sql).encode('utf8'), env=mysql_env, check=True)
            mysql_env['MYSQL_PWD'] = keys['db']
        with (ROOT / 'mall/src/main/resources/db/phase1.sql').open('rb') as migration:
            sp.run(client + ['mall'], stdin=migration, env=mysql_env, check=True)
        with (ROOT / 'mall/src/main/resources/db/phase2a.sql').open('rb') as migration:
            sp.run(client + ['mall'], stdin=migration, env=mysql_env, check=True)
        with (ROOT / 'mall/src/main/resources/db/phase2b.sql').open('rb') as migration:
            sp.run(client + ['mall'], stdin=migration, env=mysql_env, check=True)
        with (ROOT / 'mall/src/main/resources/db/phase3a.sql').open('rb') as migration:
            sp.run(client + ['mall'], stdin=migration, env=mysql_env, check=True)
        with (ROOT / 'mall/src/main/resources/db/phase3b.sql').open('rb') as migration:
            sp.run(client + ['mall'], stdin=migration, env=mysql_env, check=True)
        with (ROOT / 'mall/src/main/resources/db/phase4a.sql').open('rb') as migration:
            sp.run(client + ['mall'], stdin=migration, env=mysql_env, check=True)
        with (ROOT / 'mall/src/main/resources/db/phase4b1.sql').open('rb') as migration:
            sp.run(client + ['mall'], stdin=migration, env=mysql_env, check=True)
        with (ROOT / 'mall/src/main/resources/db/phase4b2.sql').open('rb') as migration:
            sp.run(client + ['mall'], stdin=migration, env=mysql_env, check=True)
        with (ROOT / 'mall/src/main/resources/db/phase4b3.sql').open('rb') as migration:
            sp.run(client + ['mall'], stdin=migration, env=mysql_env, check=True)
        with (ROOT / 'mall/src/main/resources/db/phase4b5.sql').open('rb') as migration:
            sp.run(client + ['mall'], stdin=migration, env=mysql_env, check=True)
        redis = DATA / 'redis.conf'
        redis.write_text(f"bind {HOST}\nport 15394\nrequirepass {keys['redis']}\nsave \"\"\nmaxmemory 64mb\n",encoding='ascii')
        launch('redis', ['redis-server',str(redis)], 15394)
        print(('已读取客服启动配置。' if ai else '未提供客服启动配置。') + '如已在后台保存配置，以后台为准。')
        print('正在启动商城后端…')
        launch('api', ['java','-Dfile.encoding=UTF-8','-jar',str(JAR)],8080,child_env={**env, **ai})
        for folder,port in [('mall-shop',5173),('mall-admin',5174)]:
            launch(folder, ['node','node_modules/vite/bin/vite.js','--host',HOST,'--port',str(port),'--strictPort'],
                   port, cwd=ROOT / folder)
        for _ in range(30):
            try:
                with HTTP.open('http://127.0.0.1:5173/api/products', timeout=3) as response:
                    if json.load(response)['code'] == 0:
                        break
            except URLError:
                pass
            time.sleep(1)
        else:
            raise RuntimeError('商品接口未就绪，请查看 .mall-demo/app.log')
        print('商城 http://localhost:5173/     后台 http://localhost:5174/admin/')
        print('请保持此窗口运行。可双击“停止商城.cmd”结束演示。')
        while not STOP.exists():
            for name,proc in children.items():
                if proc.poll() is not None:
                    raise RuntimeError(name + ' 意外退出')
            time.sleep(1)
    finally:
        for name,proc in reversed(list(children.items())):
            if proc.poll() is None:
                if name == 'mysql' and owned:
                    sp.run(['mysqladmin',*MYSQL,'shutdown'],env=mysql_env,timeout=20)
                else:
                    proc.terminate()
                proc.wait(timeout=20)


if __name__ == '__main__':
    if '--stop' in sys.argv:
        if DATA.exists():
            STOP.touch()
    else:
        try:
            start()
        except KeyboardInterrupt:
            pass
