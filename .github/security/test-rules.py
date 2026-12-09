#!/usr/bin/env python3
"""Check that each local Android security rule detects a synthetic unsafe example."""
import argparse, json, os, pathlib, subprocess, tempfile

parser=argparse.ArgumentParser();parser.add_argument('--semgrep',default='semgrep');args=parser.parse_args()
root=pathlib.Path(__file__).resolve().parents[2]
expected={'android-dynamic-sql','android-shell-execution','android-unsafe-deserialization','android-mutable-pending-intent','android-weak-cryptography','android-webview-javascript','android-logging-private-input','android-cleartext-network','android-release-debuggable'}
with tempfile.TemporaryDirectory(prefix='android-rule-tests-') as temporary:
    fixture=pathlib.Path(temporary)
    (fixture/'Unsafe.kt').write_text('''package synthetic
fun probe() {
    db.rawQuery("SELECT " + userInput, null)
    Runtime.getRuntime().exec(command)
    stream.readObject()
    ObjectInputStream(stream)
    val flags = PendingIntent.FLAG_MUTABLE
    Cipher.getInstance("DES")
    settings.javaScriptEnabled = true
    Log.d("synthetic", password)
}
''')
    (fixture/'AndroidManifest.xml').write_text('<application xmlns:android="http://schemas.android.com/apk/res/android" android:usesCleartextTraffic="true" android:debuggable="true"/>')
    environment=dict(os.environ,SEMGREP_SEND_METRICS='off',SEMGREP_SEND_VERSION_CHECK='0')
    result=subprocess.run([args.semgrep,'scan','--config',str(root/'.github/security/rules.yml'),'--metrics','off','--disable-version-check','--quiet','--json',str(fixture)],capture_output=True,text=True,env=environment,check=True)
    report=json.loads(result.stdout)
    assert not report['errors'],'A security rule failed to parse.'
    detected={item['check_id'].split('.')[-1] for item in report['results']}
    assert detected==expected,f'Rule coverage mismatch: {sorted(expected-detected)}'
print('All nine local Android security rules detected their synthetic unsafe examples.')
