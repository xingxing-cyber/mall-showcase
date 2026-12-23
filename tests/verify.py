"""One entry point: fast source checks, or build and run the disposable integration suite."""
import argparse
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile

from check_layers import check_layers

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
from deploy.migrations import DB, upgrades


def check_config():
    files = [p.name for p in upgrades()]
    if set(files) != {p.name for p in DB.glob('phase*.sql')}:
        raise ValueError('SQL files differ from deploy/migrations.py')
    compose = (ROOT / 'compose.yaml').read_text(encoding='utf-8')
    mounts = re.findall(r'(?m)^\s*- \./mall/src/main/resources/db/(\w+\.sql):/docker-entrypoint-initdb.d/([^:]+):ro\s*$', compose)
    expected = [('schema.sql', '01-mall.sql')] + [(name, f'{i:02d}-{name}') for i, name in enumerate(files, 2)]
    if mounts != expected:
        raise ValueError('Compose database initialization order differs from deploy/migrations.py')
    setup = (ROOT / 'docs/setup.md').read_text(encoding='utf-8')
    manual = re.findall(r'(?m)^source mall/src/main/resources/db/(phase\w+\.sql)$', setup)
    if manual != files:
        raise ValueError('Manual upgrade instructions differ from deploy/migrations.py')
    template = (ROOT / '.env.example').read_text(encoding='utf-8')
    if 'MALL_DEMO_SEED_PRODUCTS: ${MALL_DEMO_SEED_PRODUCTS:-false}' not in compose:
        raise ValueError('Compose must expose the opt-in showcase product seed flag')
    compose += (ROOT / 'compose.rabbit.yaml').read_text(encoding='utf-8')
    keys = re.findall(r'(?m)^([A-Z_0-9]+)=', template)
    used = set(re.findall(r'\$\{([A-Z_0-9]+)[:}]', compose))
    if len(keys) != len(set(keys)) or set(keys) != used:
        raise ValueError(f'Check .env.example for duplicates or missing variables: {used ^ set(keys)}')
    for line in template.splitlines():
        key, _, value = line.partition('=')
        if key.endswith(('_KEY', '_PASSWORD', '_SECRET')) and value.strip():
            raise ValueError(f'Keep {key} blank in .env.example')
    print(f'PASS Compose and template: {len(files)} migrations, {len(keys)} variables', flush=True)


def check_docs():
    pages = [ROOT / folder / 'README.md' for folder in ('', 'mall', 'mall-shop', 'mall-admin')]
    for page in pages + list((ROOT / 'docs').glob('*.md')):
        for href in re.findall(r'\]\(([^)]+)\)', page.read_text(encoding='utf-8')):
            target = href.split('#', 1)[0]
            if target and '://' not in target and not (page.parent / target).exists():
                raise ValueError(f'Broken relative link in {page.relative_to(ROOT)}: {target}')
    print('PASS local documentation links', flush=True)


def execute(*args):
    print('>', *args, flush=True)
    subprocess.run(args, cwd=ROOT, check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--full', action='store_true', help='also build both UIs and run isolated backend tests')
    parser.add_argument('--offline', action='store_true', help='use only locally cached Maven dependencies')
    parser.add_argument('--rabbit', action='store_true', help='use an isolated RabbitMQ on 127.0.0.1:15683 (requires pika)')
    args = parser.parse_args()
    if args.rabbit and not args.full:
        parser.error('--rabbit requires --full')
    if not __debug__:
        sys.exit('Assertions must be enabled')
    check_layers()
    check_config()
    check_docs()
    tests = sorted(str(p.relative_to(ROOT)) for app in ('mall-shop', 'mall-admin')
                   for p in (ROOT / app / 'src').rglob('*.test.js'))
    if not tests:
        sys.exit('No frontend tests discovered')
    execute('node', '--test', *tests)
    if not args.full:
        return
    from run import run, JAR
    mvn, npm = ('mvn.cmd', 'npm.cmd') if os.name == 'nt' else ('mvn', 'npm')
    for program in (mvn, npm, 'java', 'mysql', 'mysqld', 'mysqladmin', 'redis-server'):
        if not shutil.which(program):
            sys.exit(f'Missing program: {program}')
    for app in ('mall-shop', 'mall-admin'):
        if not (ROOT / app / 'node_modules/vite/bin/vite.js').is_file():
            sys.exit(f'Install dependencies first: npm --prefix {app} ci')
    # Build outside the checkout so a running Windows demo never locks the target JAR.
    with tempfile.TemporaryDirectory(prefix='mall-build-') as directory:
        build = Path(directory)
        shutil.copytree(ROOT / 'mall/src', build / 'src')
        shutil.copyfile(ROOT / 'mall/pom.xml', build / 'pom.xml')
        execute(mvn, '-q', *(['-o'] if args.offline else []), '-f', str(build / 'pom.xml'), 'package')
        for app in ('mall-shop', 'mall-admin'):
            execute(npm, '--prefix', app, 'run', 'build', '--', '--outDir', str(build / app))
        with tempfile.TemporaryDirectory(prefix='mall-test-') as database:
            run(Path(database), build / 'target' / JAR.name, rabbit=args.rabbit)
    print('PASS full verification (temporary builds + isolated services)')


if __name__ == '__main__':
    try:
        main()
    except subprocess.CalledProcessError as error:
        sys.exit(error.returncode)
