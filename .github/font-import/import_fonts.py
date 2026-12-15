from concurrent.futures import ThreadPoolExecutor, as_completed
from collections import Counter
from pathlib import Path
import csv, gzip, hashlib, json, re, subprocess, sys, time, urllib.request
from urllib.parse import quote

manifest=json.loads(gzip.decompress(Path(sys.argv[1]).read_bytes()))
target=Path(sys.argv[2]).resolve()
root=target/'Fonts/OFL'
assert manifest['repo']=='ichiyotsu/Tokifonts'
assert manifest['upstream']=='99c71a05dd6b9e1224bd42d3ecef52ad91f72f65'
assert subprocess.check_output(['git','-C',str(target),'rev-parse','HEAD'],text=True).strip()==manifest['base']
existing=sorted(p.name for p in (root/'SC').iterdir() if p.is_dir())
assert existing==manifest['existing'] and len(existing)==8
assert all(len(list((root/'SC'/d).glob('*.ttf')))==1 and (root/'SC'/d/'OFL.txt').is_file() for d in existing)
groups={'CJK':'东亚字体','Multiscript':'多文字字体','Sans':'无衬线 / UI','Serif':'衬线 / 阅读','Display':'展示 / 海报','Handwriting':'手写 / 书法','Mono':'等宽 / 编程'}
rows=manifest['rows']
assert 470 <= len(rows)+len(existing) <= 505
assert len({e['slug'] for e in rows})==len(rows) and not set(existing)&{e['slug'] for e in rows}
for group in groups: assert not (root/group).exists(), group
for name in ['INDEX.csv','README.md']: assert not (root/name).exists()
assert len({e['font_oid'] for e in rows})==len(rows)
assert len({e['family'].casefold() for e in rows})==len(rows)
revision=manifest['upstream']
def source_path(base,slug,name): return f'{base}/{revision}/ofl/{slug}/{quote(name,safe="")}'
def fetch(slug,name,oid,limit):
    url=source_path('https://raw.githubusercontent.com/google/fonts',slug,name)
    assert re.fullmatch('[0-9a-f]{40}',oid)
    for attempt in range(3):
        try:
            with urllib.request.urlopen(url,timeout=45) as response:
                signature=response.read(limit+1)
            assert len(signature)<=limit, f'{name}: too large'
            actual=hashlib.sha1(b'blob '+str(len(signature)).encode()+bytes([0])+signature).hexdigest()
            assert actual==oid, f'{name}: upstream blob hash mismatch'
            return signature
        except (OSError,urllib.error.URLError):
            if attempt==2: raise
            time.sleep(.5*(attempt+1))
def materialize(e):
    slug,group,font=e['slug'],e['group'],e['font']
    assert re.fullmatch('[a-z0-9]+',slug) and group in groups
    assert font==Path(font).name and font.lower().endswith('.ttf')
    licence=fetch(slug,'OFL.txt',e['license_oid'],100000)
    assert b'SIL OPEN FONT LICENSE' in licence.upper() and b'1.1' in licence and b'COPYRIGHT' in licence.upper(), 'license incomplete'
    description=fetch(slug,'METADATA.pb',e['meta_oid'],220000).decode('utf-8')
    assert re.search(r'^license:\s*"OFL"',description,re.M), 'license metadata mismatch'
    data=fetch(slug,font,e['font_oid'],30_000_000)
    assert data[:4] in (bytes((0,1,0,0)),b'true'), 'not an original TrueType file'
    n=int.from_bytes(data[4:6],'big')
    tags={data[12+16*i:16+16*i] for i in range(n)}
    assert n>0 and 12+16*n <= len(data) and {b'cmap',b'name',b'glyf'} <= tags, 'invalid TTF table directory'
    dest=root/group/slug
    dest.mkdir(parents=True,exist_ok=False)
    (dest/font).write_bytes(data)
    (dest/'OFL.txt').write_bytes(licence)
    return dict(family=e['family'],category=groups[group],path=f'{group}/{slug}/{font}',
                license_path=f'{group}/{slug}/OFL.txt',upstream=source_path('https://github.com/google/fonts/blob',slug,font),
                upstream_license=source_path('https://github.com/google/fonts/blob',slug,'OFL.txt'),
                subsets=e['subsets'],sha256=hashlib.sha256(data).hexdigest(),size=len(data))
ok=[]; errors=[]
with ThreadPoolExecutor(max_workers=12) as pool:
    futures={pool.submit(materialize,e):e for e in rows}
    for f in as_completed(futures):
        try: ok.append(f.result())
        except (AssertionError,OSError,ValueError) as exc: errors.append((futures[f]['slug'],str(exc)))
        if (len(ok)+len(errors)) % 50 == 0:
            print(f'Checked {len(ok)+len(errors)}/{len(rows)} families; {len(errors)} skipped',flush=True)
for entry in errors[:40]: print('Skipped',entry,flush=True)
assert len(ok)+len(existing)>=470, 'Verification did not produce enough families; will not push'
assert len({x['sha256'] for x in ok})==len(ok)
assert sum(x['size'] for x in ok)<1_400_000_000, 'Batch exceeds size guard; will not push'
assert len(list(root.glob('*/*/*.ttf')))==len(ok)+len(existing)
assert len(list(root.glob('*/*/OFL.txt')))==len(ok)+len(existing)
for slug in existing:
    dest=root/'SC'/slug
    font=next(dest.glob('*.ttf'))
    data=font.read_bytes()
    ok.append(dict(family=slug,category='首批简中',path=f'SC/{slug}/{font.name}',license_path=f'SC/{slug}/OFL.txt',
                   upstream=source_path('https://github.com/google/fonts/blob',slug,font.name),
                   upstream_license=source_path('https://github.com/google/fonts/blob',slug,'OFL.txt'),
                   subsets='GB2312 一级 3,755/3,755',sha256=hashlib.sha256(data).hexdigest(),size=len(data)))
with (root/'INDEX.csv').open('w',encoding='utf-8-sig',newline='') as f:
    writer=csv.DictWriter(f,fieldnames=list(ok[0].keys()))
    writer.writeheader()
    writer.writerows(sorted(ok,key=lambda e:(e['category'],e['family'].casefold())))
section_counts=Counter(row['path'].split('/')[0] for row in ok)
count=len(ok)
text=['# 开源字体收藏（OFL）','',
      f'这里共收录 **{count} 个字体家族**，包括此前已核验的 8 个简中家族。每个家族保留一份上游原版 TTF 及其版权和 OFL 1.1 文件。','',
      '[文件清单 INDEX.csv](INDEX.csv) 含原始出处、文字覆盖信息、文件大小及 SHA-256，可用 Excel 筛选。','',
      f'上游：[Google Fonts 固定提交](https://github.com/google/fonts/tree/{revision}/ofl)。没有把不同字重作为多个家族。文字子集来自上游目录数据，不表示每套东亚字体都支持简中。','',
      '| 分区 | 字体家族 |','| --- | ---: |']
for key,desc in [('SC','首批简中'),*groups.items()]:
    text.append(f'| [{desc}]({key}/) | {section_counts[key]} |')
text += ['', '本次只更新仓库的字体文件，不改变应用内置目录或发布版本。','']
(root/'README.md').write_text(chr(10).join(text),encoding='utf-8')
print('IMPORT_RESULT '+json.dumps(dict(total=count, added=count-len(existing), skipped=len(errors),
                                      bytes=sum(x['size'] for x in ok), groups=section_counts)),flush=True)
