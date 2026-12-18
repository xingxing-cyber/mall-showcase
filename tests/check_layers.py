"""Lightweight Java layer checks. No database or third-party tools required."""
from pathlib import Path
import re


MODULES = Path(__file__).resolve().parents[1] / 'mall/src/main/java/com/yourname/mall/module'


def check_layers():
    errors = []
    counts = {'controller': 0, 'service': 0, 'mapper': 0}
    for path in sorted(MODULES.rglob('*.java')):
        relative = path.relative_to(MODULES)
        source = path.read_text(encoding='utf-8')
        layer = relative.parts[1]

        def require(condition, reason):
            if not condition:
                errors.append(f'{relative}: {reason}')

        if re.search(r'@(RestController|Controller)\b', source):
            counts['controller'] += 1
            require(layer == 'controller', 'place HTTP handlers in controller/')
            require('.service.' in source, 'delegate to a service')
            require('com.baomidou.mybatisplus' not in source, 'do not use persistence APIs in controllers')
        if re.search(r'@Service\b', source):
            counts['service'] += 1
            require(layer == 'service', 'place business logic in service/')
        if re.search(r'@Mapper\b', source):
            counts['mapper'] += 1
            require(layer == 'mapper', 'place MyBatis mappers in mapper/')
        if layer == 'mapper':
            require('.service.' not in source and '.controller.' not in source, 'mapper depends on an upper layer')
        if layer == 'service':
            require('.controller.' not in source, 'service depends on a controller')
        if layer not in ('service', 'mapper'):
            require('.mapper.' not in source, 'only services should call mappers')
        if layer != 'service':
            require(not re.search(r'@Transactional\b|\bTransactionTemplate\b', source), 'transactions belong in services')
        require(not re.search(r'\b(?:JdbcTemplate|NamedParameterJdbcTemplate|SqlSession|DataSource)\b', source),
                'use the domain mapper instead of direct database access')
    if not all(counts.values()):
        errors.append('missing layer or incorrect Java source root')
    if errors:
        raise AssertionError('\n'.join(errors))
    print('PASS module boundaries:', counts)


if __name__ == '__main__':
    check_layers()
