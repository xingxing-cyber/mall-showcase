"""Ordered incremental upgrades for the Windows demo and disposable test DB.

schema.sql intentionally has no place here: it is only for a verified empty DB.
"""
from pathlib import Path

DB = Path(__file__).resolve().parents[1] / 'mall/src/main/resources/db'
MIGRATIONS = (
    'phase1.sql', 'phase2a.sql', 'phase2b.sql', 'phase3a.sql', 'phase3b.sql',
    'phase4a.sql', 'phase4b1.sql', 'phase4b2.sql', 'phase4b3.sql', 'phase4b5.sql', 'phase4c1.sql', 'phase4c3.sql', 'phase4c4.sql', 'phase4c5.sql', 'phase5e1.sql', 'phase5e2.sql', 'phase5e3.sql', 'phase5d1.sql',
)


def upgrades():
    # Never run arbitrary files found on disk (backups, schema.sql, experiments).
    if len(set(MIGRATIONS)) != len(MIGRATIONS):
        raise ValueError('Duplicate migration')
    paths = []
    for name in MIGRATIONS:
        path = DB / name
        if path.name != name or not name.startswith('phase') or path.suffix != '.sql' or not path.is_file():
            raise ValueError(f'Invalid migration: {name}')
        paths.append(path)
    return paths
