"""Apply a reviewed overlay to a clean checkout at the supported Telegram revision."""
import argparse
from pathlib import Path
import shutil
import subprocess

REVISIONS = {
    'android': '4a0740dc2a41e53bbb563eee9dafdcf3999bb8d7',
    'ios': '4334a025cfdfcbf10ed5d98d5f07914797e7c19f',
}
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('platform', choices=REVISIONS)
parser.add_argument('checkout', type=Path)
parser.add_argument('--check', action='store_true', help='verify compatibility without writing files')
options = parser.parse_args()
target = options.checkout.resolve(strict=True)
source = Path(__file__).resolve().parent / options.platform
patch = source / 'integration.patch'

def git(*args):
    return subprocess.check_output(['git', '-C', str(target), *args], text=True).strip()

if Path(git('rev-parse', '--show-toplevel')).resolve() != target:
    raise SystemExit('Specify the root of the Telegram checkout.')
if git('rev-parse', 'HEAD') != REVISIONS[options.platform]:
    raise SystemExit('Expected ' + REVISIONS[options.platform])
if git('status', '--porcelain', '--untracked-files=no'):
    raise SystemExit('Please use a clean checkout.')
files = []
for local in source.rglob('*'):
    if local.is_file() and local.suffix in ('.java', '.swift'):
        destination = target / local.relative_to(source)
        if destination.exists() or destination.is_symlink() or target not in destination.resolve().parents:
            raise SystemExit('Unsafe or existing destination ' + str(destination))
        if not destination.parent.is_dir():
            raise SystemExit('Missing source directory ' + str(destination.parent))
        files.append((local, destination))
git('apply', '--check', str(patch))
if not options.check:
    git('apply', str(patch))
    for local, destination in files:
        shutil.copyfile(local, destination)
print(options.platform, 'compatible' if options.check else 'applied', len(files), 'source files')
