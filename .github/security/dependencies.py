#!/usr/bin/env python3
"""Query OSV using only public Maven coordinates; never upload source or user data."""
import argparse, concurrent.futures, datetime, json, pathlib, re, sys, urllib.request, xml.etree.ElementTree as ET

def request(url, data=None):
    body = None if data is None else json.dumps(data).encode()
    req = urllib.request.Request(url, data=body, headers={'Content-Type':'application/json'})
    with urllib.request.urlopen(req,timeout=60) as response:
        return json.load(response)

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('--output',type=pathlib.Path,required=True)
    args=parser.parse_args()
    root=pathlib.Path(__file__).resolve().parents[2]
    lock=root/'app/gradle.lockfile';verification=root/'gradle/verification-metadata.xml'
    assert lock.is_file() and verification.is_file(),'Dependency locks and verification metadata must be generated first.'
    packages={}
    for line in lock.read_text().splitlines():
        if line.startswith('#') or '=' not in line:continue
        coordinate,configs=line.split('=',1)
        if coordinate.count(':')==2:
            group,name,version=coordinate.split(':');packages[(group+':'+name,version)]=configs.split(',')
    tree=ET.parse(verification)
    for component in tree.getroot().iter():
        if component.tag.rsplit('}',1)[-1]=='component':
            packages.setdefault((component.attrib['group']+':'+component.attrib['name'],component.attrib['version']),['build tooling'])
    assert packages,'No dependencies inspected.'
    ordered=sorted(packages);matches=[]
    print(f'Checking {len(ordered)} locked Maven coordinates.',flush=True)
    for start in range(0,len(ordered),100):
        batch=ordered[start:start+100]
        result=request('https://api.osv.dev/v1/querybatch',{'queries':[{'package':{'ecosystem':'Maven','name':name},'version':version} for name,version in batch]})
        assert len(result['results'])==len(batch)
        for package,item in zip(batch,result['results']):
            for vulnerability in item.get('vulns',[]):
                matches.append((package,vulnerability['id']))
        print(f'Checked {min(start+100,len(ordered))}/{len(ordered)} coordinates.',flush=True)
    ids=sorted({vulnerability for _,vulnerability in matches})
    print(f'Reviewing {len(ids)} unique advisory records.',flush=True)
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as workers:
        details=dict(zip(ids,workers.map(lambda identifier:request('https://api.osv.dev/v1/vulns/'+identifier),ids)))
    findings=[]
    for package,identifier in matches:
        detail=details[identifier]
        if detail.get('withdrawn'):continue
        findings.append({'package':package[0],'version':package[1],'configurations':packages[package],'id':identifier,'summary':detail.get('summary'),'aliases':detail.get('aliases',[]),'references':detail.get('references',[])})
    # A review is exact to package/version/advisory and may never hide app-runtime
    # findings. Its stated reachability condition is checked again on every run.
    reviews=json.loads((root/'.github/security/advisory-reviews.json').read_text())
    unresolved=[];accepted=[]
    for finding in findings:
        match=next((r for r in reviews if all(r[k]==finding[k] for k in ('package','version','id'))),None)
        runtime=any('runtimeclasspath' in c.lower() and 'unittest' not in c.lower() for c in finding['configurations'])
        no_kapt=not any(re.search(r'kapt|annotationProcessor',p.read_text(),re.I) for p in root.rglob('*.gradle.kts') if not any(part.startswith('.') or part=='build' for part in p.relative_to(root).parts))
        allowed=match and not runtime and match['condition']=='no-kapt' and no_kapt and datetime.date.fromisoformat(match['expires'])>=datetime.datetime.now(datetime.timezone.utc).date()
        if allowed:accepted.append(dict(finding,review=match))
        else:unresolved.append(finding)
    report={'scannedAtUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'source':'https://api.osv.dev','packagesScanned':len(packages),'findings':unresolved,'reviewedNotApplicable':accepted}
    args.output.parent.mkdir(exist_ok=True,parents=True);args.output.write_text(json.dumps(report,indent=2)+'\n')
    print(f"Dependency advisories: {len(packages)} Maven coordinates checked; {len(unresolved)} unresolved, {len(accepted)} reviewed as not applicable.")
    return 1 if unresolved else 0

if __name__=='__main__':
    try:sys.exit(main())
    except Exception:
        print('Dependency verification could not complete; publication must remain pending.',file=sys.stderr)
        sys.exit(2)
