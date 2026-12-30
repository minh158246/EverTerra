from pathlib import Path
import importlib.util,shutil,json
root=Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location('c9build',root/'tools/height14400/c9.py')
c9=importlib.util.module_from_spec(spec);spec.loader.exec_module(c9)
assert c9.revision=='144.14'
source=root/'build/c9-p144.13/modules';c9.out.mkdir(parents=True,exist_ok=True)
for p in source.glob('*.jar'):
    if p.name.startswith('everterra-c9-'):continue
    shutil.copy2(p,c9.out/p.name);assert c9.digest(p)==c9.digest(c9.out/p.name)
c9.compile_to(c9.root/'classes',sorted((c9.src/'java').rglob('*.java')))
c9.jar(c9.out/c9.addon,c9.root/'classes',c9.src/'resources')
(c9.root/'everterra-height14400.profile').write_text(c9.profile+'\n',encoding='ascii')
c9.audit()
(c9.root/'SHA256.txt').write_text(''.join(c9.digest(p)+'  '+p.name+'\n' for p in sorted(c9.out.glob('*.jar'))))
shutil.copy2(source.parent/'module-changes.json',c9.root/'module-changes.json')
print('FINAL C9 P144.14 BUILD PASS; four 132.1 base modules and height engine byte-identical to tested candidates')
