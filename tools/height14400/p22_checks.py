"""Run isolated C9 test phases in sequence. Each run gets a new output directory."""
import os
from pathlib import Path
import re
import subprocess
import sys

import c9
import verified_c9

def run(name,label,phases):
    candidate = c9.project/'build'/('c9-verified-p22-'+name)
    modules = verified_c9.verify(candidate)
    for phase in phases:
        task,_,seed=phase.partition(':')
        dest=task+'22'+label
        print('START',dest,seed,flush=True)
        if task=='geometry':
            c9.root=c9.project/'build'/('c9-verified-'+dest)
            c9.root.mkdir(exist_ok=False)
            c9.base=';'.join(map(str,modules.values()))
            audit=c9.src/'test/C9BranchExpeditionAudit.java'
            c9.compile_to(c9.root/'test',[audit])
            for test in ['C9DungeonPlan','C9ExpeditionChallenge','C9EcologyPlan','C9BranchExpeditionAudit']:
                args=c9.root/'check.args'
                c9.args(args,['-cp',f'{c9.root}/test;{c9.base};{c9.deps}','com.everterra.next.c9.'+test])
                subprocess.run([c9.jdk/'java.exe','@'+str(args)],check=True,cwd=c9.root)
        elif task=='old':
            subprocess.run([sys.executable,c9.height/'run_p22_oldsave.py',candidate,dest],check=True)
        else:
            env=os.environ.copy()
            env['C9_EXPEDITION_ONLY']=str(task=='expedition').lower()
            env['C9_NATIVE_ECO_ONLY']=str(task in ('ecology','pursuit')).lower()
            env['C9_PURSUIT_ONLY']=str(task=='pursuit').lower()
            mode={'frontier':'frontier-server','survey':'survey','server':'server','ecology':'server','pursuit':'server','expedition':'server'}[task]
            subprocess.run([sys.executable,'-u',c9.height/'verified_c9.py',mode,candidate,dest,'--seed',seed or '42'],check=True,env=env)
        print('PASS',dest,flush=True)

if __name__=='__main__':
    if len(sys.argv)<4 or not all(re.fullmatch('[a-z0-9-]+',a) for a in sys.argv[1:3]):raise ValueError('candidate suffix, unique label, phases')
    run(sys.argv[1],sys.argv[2],sys.argv[3:])
