#!/usr/bin/env python3
"""Local publication checks. Detailed redacted scan results stay outside Git."""
from pathlib import Path
import os, re, shutil, subprocess, sys, tempfile

def git(*args):
    return subprocess.check_output(['git', *args], stderr=subprocess.DEVNULL)

def main():
    root = Path(git('rev-parse', '--show-toplevel').decode().strip())
    os.chdir(root)
    private = Path(git('rev-parse', '--absolute-git-dir').decode().strip()) / 'privacy'
    private.mkdir(exist_ok=True)
    tool = private / 'bin/gitleaks'
    if not tool.is_file():
        candidate = os.environ.get('GITLEAKS_BIN') or shutil.which('gitleaks')
        if not candidate:
            raise RuntimeError('Install the pinned Gitleaks tool before publishing.')
        tool = Path(candidate).resolve()
    for kind in ('GIT_AUTHOR_IDENT', 'GIT_COMMITTER_IDENT'):
        identity = git('var', kind).decode()
        if not identity.startswith('Archetype444 <235738739+Archetype444@users.noreply.github.com> '):
            raise RuntimeError('Incorrect owner identity; run privacy/setup.py.')
    subprocess.run([sys.executable, str(private / 'guard.py'), 'all'], check=True)
    # Inspect every historical filename, including binary assets skipped by text scanners.
    listing = git('rev-list', '--objects', '--all').decode('utf-8', 'surrogateescape')
    for line in listing.splitlines():
        path = line.partition(' ')[2].lower()
        if re.search(r'\.(p12|pfx|jks|keystore|pem|key)$|(?:^|/)password\.txt$|signing.backup.*\.zip$', path):
            raise RuntimeError('Private signing or backup filename found in history.')
    subprocess.run([str(tool), 'git', '--redact', '--no-banner', '--log-level', 'error', '--log-opts=--all', '--gitleaks-ignore-path', str(private / 'gitleaksignore'), '--report-format', 'json', '--report-path', str(private / 'history-secrets.json')], check=True)
    # Export the exact index, with no build products or ignored/private files.
    with tempfile.TemporaryDirectory(prefix='publication-', dir=private) as temporary:
        target = Path(temporary)
        for raw in filter(None, git('ls-files', '-z').split(b'\0')):
            name = raw.decode('utf-8', 'surrogateescape')
            relative = Path(name)
            if relative.is_absolute() or '..' in relative.parts:
                raise RuntimeError('Unsafe tracked path.')
            destination = target / relative
            destination.parent.mkdir(exist_ok=True, parents=True)
            destination.write_bytes(git('show', ':' + name))
        subprocess.run([str(tool), 'dir', str(target), '--redact', '--no-banner', '--log-level', 'error', '--report-format', 'json', '--report-path', str(private / 'index-secrets.json')], check=True)
    print('Local identity, full-history privacy, secret and exact-index checks passed.')
    return 0

if __name__ == '__main__':
    try:
        sys.exit(main())
    except Exception:
        print('PUBLICATION BLOCK: a local security/privacy check failed. Review private redacted reports; nothing sensitive is printed.', file=sys.stderr)
        sys.exit(1)
