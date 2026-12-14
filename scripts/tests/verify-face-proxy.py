"""Exercise face upload limits in an isolated nginx container; no running backend needed."""
import http.client
import json
from pathlib import Path
import subprocess
import time

ROOT = Path(__file__).resolve().parents[2]


def docker(*args):
    return subprocess.check_output(['docker', *args], text=True).strip()


def main():
    container = docker('run', '--rm', '-d', '-p', '127.0.0.1::80',
                       '--add-host', 'backend:127.0.0.1',
                       '--mount', f'type=bind,source={ROOT / "bike-assembly-mes-web/nginx.conf"},target=/etc/nginx/conf.d/default.conf,readonly',
                       'nginx:1.27-alpine')
    try:
        port = int(docker('port', container, '80/tcp').rsplit(':', 1)[1])
        for attempt in range(30):
            try:
                connection = http.client.HTTPConnection('127.0.0.1', port, timeout=10)
                connection.request('GET', '/')
                connection.getresponse().read()
                connection.close()
                break
            except OSError:
                if attempt == 29:
                    raise
                time.sleep(.2)
        docker('exec', container, 'nginx', '-t')
        checks = []
        for path in ['/admin/user/face-template', '/admin/user/9871/face-template',
                     '/admin/user/face-login', '/app/user/face-template', '/app/user/face-detection']:
            connection = http.client.HTTPConnection('127.0.0.1', port, timeout=20)
            connection.request('POST', path, body=b'x' * (19 * 1024 * 1024), headers={'Content-Type': 'application/json'})
            response = connection.getresponse()
            response.read()
            # Backend deliberately absent: 502 proves the large body passed nginx's limit.
            assert response.status == 502, (path, response.status)
            connection.close()
            connection = http.client.HTTPConnection('127.0.0.1', port, timeout=10)
            # Reject an oversized declared body immediately, without transmitting biometric data.
            connection.request('POST', path, body=b'{}', headers={'Content-Length': str(21 * 1024 * 1024)})
            response = connection.getresponse()
            payload = json.loads(response.read())
            assert response.status == 413 and '20 MiB' in payload['msg'], (path, response.status, payload)
            connection.close()
            checks.append(dict(path=path, acceptedMiB=19, rejectedMiB=21, errorStatus=413))
        connection = http.client.HTTPConnection('127.0.0.1', port, timeout=10)
        connection.request('POST', '/admin/user/login', body=b'{}', headers={'Content-Length': str(2 * 1024 * 1024)})
        response = connection.getresponse()
        assert response.status == 413, response.status
        response.read()
        connection.close()
        result = dict(checks=checks, unrelatedEndpointRetainsDefaultLimit=True, usesIsolatedContainer=True)
        output = ROOT / '.cache' / 'face-qa' / 'proxy-results.json'
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding='utf-8')
        print(json.dumps(result, ensure_ascii=False, indent=2))
    finally:
        subprocess.run(['docker', 'rm', '-f', container], check=False, capture_output=True)


if __name__ == '__main__':
    main()
