"""Compare isolated district flights, distinguishing server clock drift from arrivals."""
import argparse
import hashlib
import re
from pathlib import Path
from statistics import median

ROOT=Path(__file__).resolve().parents[2] / 'build'


def millis(line):
    h,m,s=map(int,line[1:9].split(':'))
    return (3600*h+60*m+s)*1000


def report(path):
    lines=(path/'stdout.txt').read_text(encoding='utf8',errors='replace').splitlines()
    jar,=(path/'mods').glob('everterra-c9-*.jar')
    print(path.name,hashlib.sha256(jar.read_bytes()).hexdigest())
    start=next(i for i,line in enumerate(lines) if 'C9 VISTA COMMAND PASS' in line)
    end=next(i for i,line in enumerate(lines) if 'C9 DISTRICTS PASS' in line)
    elapsed=(millis(lines[end])-millis(lines[start]))%86400000
    flight='\n'.join(lines[start:end+1])
    warnings=list(map(int,re.findall(r'Running (\d+)ms or',flight)))
    views=list(map(int,re.findall(r'C9 DISTRICT VIEW (\d+)',flight)))
    if sorted(views)!=list(range(10)):
        raise ValueError(f'Incomplete tour: {views}')
    for i in views:
        for prefix in ('district-','district-street-'):
            if not (path/f'{prefix}{i}.png').is_file():
                raise ValueError(f'Missing image: {prefix}{i}')
    print('vista to last view incl. test waits (s)', elapsed/1000,
          'max server drift (s)',max(warnings,default=0)/1000,'warnings (ms)',warnings)
    arrivals={int(realm):int(ms) for realm,ms in re.findall(r'C9 ARRIVAL realm=(\d+) centerVisibleMs=(\d+)',flight)}
    if arrivals:
        if set(arrivals)!=set(views):
            raise ValueError('Incomplete arrival measurements')
        print('command to visible center including teleport (ms)',arrivals,
              'median',median(arrivals.values()),'max',max(arrivals.values()))
    else:
        print('per-arrival timing unavailable')
    for line in lines[start:end]:
        if 'C9 STREET MARKET' in line:
            print(line.split('C9 STREET MARKET')[-1])


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('folders',nargs='+',type=Path,help='client directories under build or absolute paths')
    for folder in parser.parse_args().folders:
        report(ROOT/folder)
