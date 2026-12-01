#!/usr/bin/env python3
"""Start a disposable local MariaDB and preview; never use project .env or shared DB.

Run on the host with local Podman, Java 21, npm dependencies and Maven cache.
The process owns its container and stops it on Ctrl-C. No existing DB is touched.
"""
import http.cookiejar
import json
import os
import secrets
import shutil
import signal
import socket
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
IMAGE = 'docker.io/library/mariadb:12.3.2'
DB = 'tallermeco_fixtures'
LABEL = 'mx.tallermeco.disposable-fixtures'


def command(args, *, env=None, input=None, check=True, capture=True, cwd=ROOT):
    return subprocess.run(args, cwd=cwd, env=env, input=input, text=True,
                          stdout=subprocess.PIPE if capture else None,
                          stderr=subprocess.PIPE if capture else None, check=check)


def port():
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        return sock.getsockname()[1]


class Browser:
    def __init__(self, base):
        self.base = base
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
        self.csrf = None

    def request(self, method, path, body=None, expected=200, form=False):
        headers = {}
        data = None
        if body is not None:
            data = (urllib.parse.urlencode(body) if form else json.dumps(body, ensure_ascii=False)).encode()
            headers['Content-Type'] = 'application/x-www-form-urlencoded' if form else 'application/json'
        if method != 'GET':
            if not self.csrf:
                self.refresh()
            headers[self.csrf['header']] = self.csrf['token']
        request = urllib.request.Request(self.base + '/api' + path, data=data, headers=headers, method=method)
        try:
            with self.opener.open(request, timeout=15) as response:
                status, result = response.status, response.read().decode()
        except urllib.error.HTTPError as error:
            status, result = error.code, error.read().decode()
        if status != expected:
            raise RuntimeError(f'{method} {path}: esperaba HTTP {expected}, recibió {status}: {result[:400]}')
        return json.loads(result) if result else None

    def refresh(self):
        self.csrf = self.request('GET', '/auth/csrf')

    def login(self, email, password):
        self.refresh()
        self.request('POST', '/auth/login', {'email': email, 'password': password}, form=True)
        self.refresh()
        return self.request('GET', '/auth/me')


def main():
    # Only our private temporary directory is used for generated builds and credentials.
    run_id = secrets.token_hex(6)
    name = f'tallermeco-fixtures-{run_id}'
    directory = Path(tempfile.mkdtemp(prefix='tallermeco-fixtures-'))
    build = directory / 'backend'
    build.mkdir()
    shutil.copy2(ROOT / 'backend/pom.xml', build / 'pom.xml')
    shutil.copytree(ROOT / 'backend/src', build / 'src', ignore=shutil.ignore_patterns('static'))
    os.environ['MARIADB_ROOT_PASSWORD'] = secrets.token_urlsafe(24)
    os.environ['MARIADB_PASSWORD'] = secrets.token_urlsafe(24)
    os.environ['MARIADB_USER'] = 'tm_fixture'
    os.environ['MARIADB_DATABASE'] = DB
    ui_password = secrets.token_urlsafe(20)
    log_path = directory / 'backend.log'
    container = None
    app = None
    stopping = False
    try:
        print('Compilando una copia aislada del frontend y backend...', flush=True)
        command(['npm', '--prefix', str(ROOT/'frontend'), 'run', 'build', '--', '--outDir', str(build/'src/main/resources/static'), '--emptyOutDir', 'false'], capture=False)
        command([str(ROOT/'.local/apache-maven-3.9.11/bin/mvn'), '-o', '-B', '-f', str(build/'pom.xml'), '-DskipTests', 'package'], capture=False)
        # No bind mounts, no existing volumes, only a private tmpfs and dynamically assigned localhost port.
        container = command(['podman', 'run', '-d', '--rm', '--pull=never', '--name', name,
                             '--label', f'{LABEL}={run_id}', '--tmpfs', '/var/lib/mysql:rw,size=512m',
                             '-p', '127.0.0.1::3306', '-e', 'MARIADB_ROOT_PASSWORD',
                             '-e', 'MARIADB_PASSWORD', '-e', 'MARIADB_USER', '-e', 'MARIADB_DATABASE', IMAGE]).stdout.strip()
        info = json.loads(command(['podman', 'inspect', container]).stdout)[0]
        labels = info.get('Config', {}).get('Labels') or {}
        mounts = info.get('Mounts') or []
        tmpfs = (info.get('HostConfig') or {}).get('Tmpfs') or {}
        if (not container or labels.get(LABEL) != run_id or info.get('Name', '').lstrip('/') != name
                or not (info.get('HostConfig') or {}).get('AutoRemove')
                or any(m.get('Type') in ('bind', 'volume') for m in mounts)
                or not ('/var/lib/mysql' in tmpfs or any(m.get('Destination') == '/var/lib/mysql' and m.get('Type') == 'tmpfs' for m in mounts))):
            raise RuntimeError('No se pudo demostrar aislamiento del contenedor; no se insertarán fixtures.')
        host_port = command(['podman', 'port', container, '3306/tcp']).stdout.strip().splitlines()[0]
        if not host_port.startswith('127.0.0.1:'):
            raise RuntimeError('La base de prueba no está limitada a localhost.')
        db_port = int(host_port.rsplit(':', 1)[1])
        print(f'Aislamiento comprobado: contenedor {name}, sin volúmenes persistentes, tmpfs /var/lib/mysql; MariaDB {host_port}.', flush=True)
        sql_env = os.environ.copy()
        sql_env['MYSQL_PWD'] = os.environ['MARIADB_ROOT_PASSWORD']
        def sql(text):
            return command(['podman', 'exec', '-i', '-e', 'MYSQL_PWD', container, 'mariadb', '--no-defaults', '-u', 'root', '--batch', '--skip-column-names'], env=sql_env, input=text).stdout.strip()
        for _ in range(90):
            try:
                if sql('SELECT 1;') == '1':
                    break
            except subprocess.CalledProcessError:
                time.sleep(1)
        else:
            raise RuntimeError('La base aislada no terminó de iniciar.')
        # These names and credentials exist only inside the verified disposable server.
        sql("CREATE DATABASE tallermeco_it CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
            "CREATE DATABASE tallermeco_mig CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
            "GRANT ALL PRIVILEGES ON tallermeco_it.* TO 'tm_fixture'@'%';"
            "GRANT ALL PRIVILEGES ON tallermeco_mig.* TO 'tm_fixture'@'%';")
        app_port = port()
        base = f'http://127.0.0.1:{app_port}'
        jdbc = f'jdbc:mariadb://127.0.0.1:{db_port}'
        env = os.environ.copy()
        env.update(SPRING_DATASOURCE_URL=f'{jdbc}/{DB}', SPRING_DATASOURCE_USERNAME='tm_fixture',
                   SPRING_DATASOURCE_PASSWORD=env['MARIADB_PASSWORD'], SPRING_FLYWAY_URL=f'{jdbc}/{DB}',
                   SPRING_FLYWAY_USER='tm_fixture', SPRING_FLYWAY_PASSWORD=env['MARIADB_PASSWORD'],
                   ADMIN_INITIAL_PASSWORD=ui_password, APP_PORT=str(app_port), APP_BIND='127.0.0.1',
                   APP_BASE_URL=base, MAIL_OUTBOX=str(directory/'mail'),
                   APP_CUSTOMER_PHOTO_DIR=str(directory/'customer-photos'),
                   APP_WORKSHOP_BANNER_DIR=str(directory/'workshop-banners'),
                   APP_PROFILE_PHOTO_DIR=str(directory/'profile-photos'))
        with log_path.open('w') as output:
            app = subprocess.Popen(['java', '-jar', str(build/'target/tallermeco-0.1.0.jar')], cwd=directory, env=env, stdout=output, stderr=subprocess.STDOUT)
        for _ in range(120):
            if app.poll() is not None:
                raise RuntimeError(f'La aplicación aislada terminó; revisar {log_path}')
            try:
                Browser(base).request('GET', '/auth/csrf')
                break
            except (OSError, urllib.error.URLError):
                time.sleep(1)
        else:
            raise RuntimeError(f'La aplicación aislada no inició; revisar {log_path}')
        admin = Browser(base)
        admin.login('cameraadmin@tallermeco.local', ui_password)
        reception_id = admin.request('POST', '/employees', {'email':'recepcion@example.invalid','password':ui_password,'name':'Recepcion Prueba','role':'RECEPTIONIST'})['id']
        mechanic_user = admin.request('POST', '/employees', {'email':'mecanico@example.invalid','password':ui_password,'name':'Mecanico Prueba','role':'MECHANIC'})['id']
        mechanic_id = int(sql(f'SELECT id FROM {DB}.employee WHERE user_id={int(mechanic_user)};'))
        workshops = []
        for i, (name_part, rfc) in enumerate([('Alfa','AAA900203A01'),('Beta','BBB900203B01'),('Gamma','CCC900203C01')]):
            item = {'name':f'Taller {name_part}','legalName':f'Taller {name_part} SA de CV','rfc':rfc,
                    'phone':'5512345678','email':f'taller{i+1}@example.invalid','street':'Calle 1',
                    'neighborhood':'Centro','municipality':'Mexico','state':'Mexico','postalCode':'01000'}
            payload = {'workshop':item}
            if workshops:
                payload['companyId'] = workshops[0]['companyId']
            workshops.append(admin.request('POST', '/workshops', payload))
        a,b,c = [w['id'] for w in workshops]
        admin.request('PUT', f'/workshops/{a}/users/{reception_id}', {'active':True})
        customers=[]
        for i, suffix in enumerate(['Alfa','Beta','Gamma','Delta','Epsilon']):
            email=f'cliente{i+1}@example.invalid'
            browser=Browser(base)
            user=browser.request('POST','/auth/register',{'email':email,'password':ui_password,'name':f'Cliente {suffix}','phone':''})['id']
            customer=int(sql(f'SELECT id FROM {DB}.customer WHERE user_id={int(user)};'))
            workshop=[a,a,b,c,a][i]
            admin.request('POST',f'/customers/{customer}/initial-workshop',{'workshopId':workshop})
            customers.append(customer)
        admin.request('POST',f'/customers/{customers[0]}/workshops',{'workshopId':a,'targetWorkshopId':b,'mode':'ASSOCIATE'})
        vehicles=[]
        for i, customer_index in enumerate([0,0,0,1,1,2,2,2,3,3,4,4],1):
            vin=f'1HGCM82633A{i:06d}'
            plate='DUP-123' if i in (1,6) else f'TST-{i:03d}'
            data={'vin':vin,'plate':plate,'make':'Honda','model':f'Prueba {i}', 'trim':'Base','color':'Azul','year':'2020','odometer':'10000'}
            target=[a,a,b,c,a][customer_index]
            row=admin.request('POST','/vehicles',{'customerId':customers[customer_index],'workshopId':target,'vehicle':data})
            vehicles.append(row)
        order=admin.request('POST','/orders',{'vehicleId':vehicles[0]['id'],'workshopId':a,'complaint':'Revision ficticia'})['id']
        admin.request('POST',f'/orders/{order}/assignments',{'employeeId':mechanic_id})
        admin.request('POST','/orders',{'vehicleId':vehicles[5]['id'],'workshopId':b,'complaint':'Orden sin asignar'})
        # Validate HTTP against the real app before presenting the instance to the user.
        receptionist=Browser(base);receptionist.login('recepcion@example.invalid',ui_password)
        client=Browser(base);client.login('cliente1@example.invalid',ui_password)
        mechanic=Browser(base);mechanic.login('mecanico@example.invalid',ui_password)
        query=lambda s: urllib.parse.quote(s,safe='')
        def require(condition, message):
            if not condition: raise RuntimeError('Verificación funcional fallida: '+message)
        require(admin.request('GET',f'/vehicles?workshopId={a}&query='+query('1hgcm82633a000001'))['totalItems']==1,'VIN minúsculas')
        require(admin.request('GET',f'/vehicles?workshopId={a}&query=DUP-123')['totalItems']==1,'placa en taller Alfa')
        require(admin.request('GET',f'/vehicles?workshopId={b}&query=DUP-123')['totalItems']==2,'placa repetida en Beta')
        require(admin.request('GET',f'/vehicles?workshopId={a}&query=NO-EXISTE')['totalItems']==0,'placa inexistente')
        require(admin.request('GET',f'/vehicles?workshopId={c}&query=1HGCM82633A000001')['totalItems']==0,'aislamiento por taller')
        receptionist.request('GET',f'/vehicles?workshopId={b}&query=DUP-123',expected=404)
        require(len(client.request('GET','/self/vehicles?query=1hgcm82633a000001'))==1,'cliente propio')
        require(len(client.request('GET','/self/vehicles?query=1HGCM82633A000006'))==0,'cliente ajeno')
        require(len(mechanic.request('GET','/self/vehicles?query=1HGCM82633A000001'))==1,'mecanico asignado')
        require(len(mechanic.request('GET','/self/vehicles?query=1HGCM82633A000006'))==0,'mecanico no asignado')
        Browser(base).request('GET',f'/vehicles?workshopId={a}',expected=401)
        credentials=directory/'credenciales.txt'
        fd=os.open(credentials,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600)
        with os.fdopen(fd,'w') as out:
            out.write(f'Instancia: {base}/#/login\nContrasena temporal para todas las cuentas: {ui_password}\n')
            out.write('ADMIN: cameraadmin@tallermeco.local\nRECEPTIONIST: recepcion@example.invalid\nMECHANIC: mecanico@example.invalid\n')
            out.write('CLIENT: cliente1@example.invalid (tambien cliente2 a cliente5)\n')
        print(f'Fixtures listos: {base}/#/login',flush=True)
        print(f'Credenciales temporales: {credentials}',flush=True)
        print('3 talleres, 5 clientes, 12 vehículos y 2 órdenes; controles HTTP de búsqueda y roles aprobados.',flush=True)
        print('Ejecutando integración Maven en esquemas exclusivos del mismo contenedor desechable...',flush=True)
        test_env=env.copy()
        test_env.update(AUTH_TEST_URL=f'{jdbc}/tallermeco_it',AUTH_TEST_USER='tm_fixture',AUTH_TEST_PASSWORD=env['MARIADB_PASSWORD'],
                        AUTH_TEST_OWNER='tm_fixture',AUTH_TEST_OWNER_PASSWORD=env['MARIADB_PASSWORD'],MIGRATION_TEST_URL=f'{jdbc}/tallermeco_mig')
        report=directory/'maven-integration.log'
        with report.open('w') as out:
            result=subprocess.run([str(ROOT/'.local/apache-maven-3.9.11/bin/mvn'),'-o','-B','-f',str(build/'pom.xml'),'test'],cwd=directory,env=test_env,stdout=out,stderr=subprocess.STDOUT)
        print(f'Integración Maven: {"aprobada" if result.returncode==0 else "falló"}; informe {report}',flush=True)
        print(f'Proceso de la instancia: {os.getpid()}. Para detenerla limpiamente: kill -INT {os.getpid()}',flush=True)
        print('El contenedor se elimina al detenerlo y sus datos residen solo en tmpfs.',flush=True)
        while app.poll() is None:
            time.sleep(1)
        raise RuntimeError('La aplicación aislada se detuvo inesperadamente.')
    except KeyboardInterrupt:
        stopping=True
        print('Deteniendo la instancia de prueba propia...',flush=True)
    finally:
        if app and app.poll() is None:
            app.terminate()
            try: app.wait(timeout=10)
            except subprocess.TimeoutExpired: app.kill();app.wait()
        if container:
            result=command(['podman','inspect',container],check=False)
            if result.returncode==0:
                info=json.loads(result.stdout)[0]
                if (info.get('Config',{}).get('Labels') or {}).get(LABEL)==run_id and info.get('Name','').lstrip('/')==name:
                    command(['podman','stop','--time','10',container],check=False)
        if stopping:
            print(f'Instancia detenida. Credenciales temporales y logs permanecen en {directory}.',flush=True)

if __name__=='__main__':
    try:
        main()
    except Exception as error:
        print(f'ERROR: {error}',file=sys.stderr)
        sys.exit(1)
