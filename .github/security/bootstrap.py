#!/usr/bin/env python3
"""Install the pinned, checksum-verified secret scanner and verify the Gradle wrapper."""
import argparse, hashlib, os, pathlib, tarfile, tempfile, urllib.request

VERSION='8.30.1'
SHA256='551f6fc83ea457d62a0d98237cbad105af8d557003051f41f3e7ca7b3f2470eb'
WRAPPER='7d3a4ac4de1c32b59bc6a4eb8ecb8e612ccd0cf1ae1e99f66902da64df296172'

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--directory',type=pathlib.Path);args=parser.parse_args()
    root=pathlib.Path(__file__).resolve().parents[2]
    assert hashlib.sha256((root/'gradle/wrapper/gradle-wrapper.jar').read_bytes()).hexdigest()==WRAPPER,'Gradle wrapper checksum mismatch.'
    destination=args.directory or pathlib.Path(os.environ.get('RUNNER_TEMP',tempfile.gettempdir()))/'upekkha-security'
    destination.mkdir(parents=True,exist_ok=True)
    archive=destination/'gitleaks.tar.gz'
    if not archive.exists() or hashlib.sha256(archive.read_bytes()).hexdigest()!=SHA256:
        url=f'https://github.com/gitleaks/gitleaks/releases/download/v{VERSION}/gitleaks_{VERSION}_linux_x64.tar.gz'
        with urllib.request.urlopen(url,timeout=60) as r:archive.write_bytes(r.read())
    assert hashlib.sha256(archive.read_bytes()).hexdigest()==SHA256,'Gitleaks checksum mismatch.'
    with tarfile.open(archive) as t:
        member=t.getmember('gitleaks');assert member.isfile()
        with t.extractfile(member) as f:(destination/'gitleaks').write_bytes(f.read())
    (destination/'gitleaks').chmod(0o755)
    print('Verified the Gradle wrapper and installed checksum-verified Gitleaks.')

if __name__=='__main__':main()
