"""Create once; never overwrite the distribution identity. Passwords stay off command lines."""
from pathlib import Path
import os, secrets, subprocess

folder = Path(__file__).resolve().parent / 'signing-private'
folder.mkdir(exist_ok=True)
key = folder / 'fmna-release.p12'
properties = folder / 'release.properties'
if key.exists() or properties.exists():
    if not (key.exists() and properties.exists()):
        raise SystemExit('Incomplete signing setup: restore the missing file from backup.')
    print('Existing release signing identity preserved.')
else:
    password = secrets.token_hex(32)
    env = dict(os.environ, FMNA_KEY_PASSWORD=password)
    subprocess.run([
        r'C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe',
        '-genkeypair', '-keystore', str(key), '-storetype', 'PKCS12',
        '-alias', 'fmna-release', '-keyalg', 'RSA', '-keysize', '3072',
        '-validity', '10000', '-dname', 'CN=FMNA Mobile, O=FMNA',
        '-storepass:env', 'FMNA_KEY_PASSWORD', '-keypass:env', 'FMNA_KEY_PASSWORD'
    ], check=True, env=env, capture_output=True)
    properties.write_text(f'storePassword={password}\nkeyPassword={password}\n', encoding='ascii')
    print('Release signing identity created. Back up signing-private securely; never upload it.')
