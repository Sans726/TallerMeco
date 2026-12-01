#!/usr/bin/env python3
"""P2.1: local-only, disposable MariaDB; no existing volume or database is touched."""
import os, secrets, socket, subprocess, sys, time
from pathlib import Path

root = Path(__file__).resolve().parents[1]
if socket.gethostname() != 'camerabox':
    raise SystemExit('This runner is restricted to camerabox')
name = 'tallermeco-p21-' + secrets.token_hex(6)
with socket.socket() as sock:
    sock.bind(('127.0.0.1', 0))
    port = sock.getsockname()[1]
env = os.environ.copy()
password = secrets.token_hex(24)
env.update(AUTH_TEST_URL=f'jdbc:mariadb://127.0.0.1:{port}/tallermeco_test',
           AUTH_TEST_USER='test_app', AUTH_TEST_PASSWORD=password,
           AUTH_TEST_OWNER='root', AUTH_TEST_OWNER_PASSWORD='',
           MIGRATION_TEST_URL=f'jdbc:mariadb://127.0.0.1:{port}/tallermeco_migration_test',
           ORDER_MIGRATION_TEST_URL=f'jdbc:mariadb://127.0.0.1:{port}/tallermeco_order_migration_test')
try:
    subprocess.run(['podman', 'run', '--detach', '--pull=never', '--name', name,
                    '--publish', f'127.0.0.1:{port}:3306', '--tmpfs', '/var/lib/mysql:rw',
                    '--env', 'MARIADB_ALLOW_EMPTY_ROOT_PASSWORD=1',
                    'docker.io/library/mariadb:12.3.2'], check=True, stdout=subprocess.DEVNULL)
    for attempt in range(90):
        ready = subprocess.run(['podman', 'exec', name, 'mariadb', '--no-defaults', '--protocol=TCP', '--host=127.0.0.1', '-uroot', '-e', 'SELECT 1'],
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        if ready.returncode == 0:
            break
        time.sleep(.5)
    else:
        raise RuntimeError('Disposable MariaDB did not become ready')
    sql = f"CREATE DATABASE tallermeco_order_migration_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; CREATE DATABASE tallermeco_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; CREATE DATABASE tallermeco_migration_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; CREATE USER 'test_app'@'%' IDENTIFIED BY '{password}'; GRANT SELECT,INSERT,UPDATE,DELETE ON tallermeco_test.* TO 'test_app'@'%';"
    subprocess.run(['podman', 'exec', '-i', name, 'mariadb', '--no-defaults', '--protocol=TCP', '--host=127.0.0.1', '-uroot'],
                   input=sql.encode(), check=True, stdout=subprocess.DEVNULL)
    print(f'Isolated local MariaDB: {name}, 127.0.0.1:{port}; disposable schemas only', flush=True)
    args = sys.argv[1:] or ['test']
    result = subprocess.run([str(root / '.local/apache-maven-3.9.11/bin/mvn'), '-o', '-B', '-f',
                             str(root / 'backend/pom.xml'), *args], cwd=root, env=env)
    sys.exit(result.returncode)
finally:
    subprocess.run(['podman', 'rm', '--force', '--volumes', name], stdout=subprocess.DEVNULL, check=False)
