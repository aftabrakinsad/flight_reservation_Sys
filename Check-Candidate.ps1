# Validate the exact combined source revision without updating a repository branch.
$ErrorActionPreference = 'Stop'
$env:JAVA_HOME = $env:JAVA_HOME_17_X64
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:GIT_TERMINAL_PROMPT = '0'
$base = 'b712fa24293e4ed5eebc2809f4cf977ceaf6d680'
$routes = '230e415082ee47af5bb33feaea4b415951171df5'
$folder = Join-Path $env:RUNNER_TEMP 'SkyBook release candidate'
git fetch --no-tags origin refs/pull/14/head
if ($LASTEXITCODE -ne 0) { throw 'Cannot fetch routes' }
$plan = @(git -c core.autocrlf=false merge-tree --write-tree $base $routes)
# The README differs across the two development lines. Only export the verified code and build descriptor.
$tree = $plan[0]
if ((git rev-parse "${tree}:src") -ne '81d420809937178665747887a38b893c518bc60a') { throw 'Unexpected source tree' }
if ((git rev-parse "${tree}:pom.xml") -ne 'e25ac1a10c3c4f24e6a3c6ba04be67743111cf38') { throw 'Unexpected build descriptor' }
git -c core.autocrlf=false archive --format=zip -o candidate.zip $tree src pom.xml
if ($LASTEXITCODE -ne 0) { throw 'Source export failed' }
Expand-Archive candidate.zip -DestinationPath $folder
Push-Location $folder
try {
    mvn.cmd -B -ntp clean package
    if ($LASTEXITCODE -ne 0) { throw 'Build or tests failed' }
    $tests = 0
    foreach ($file in Get-ChildItem target/surefire-reports/TEST-*.xml) {
        $suite = ([xml](Get-Content -Raw $file.FullName)).testsuite
        $tests += [int]$suite.tests
        if ([int]$suite.skipped -ne 0) { throw 'Skipped tests' }
    }
    if ($tests -ne 67) { throw "Unexpected test count $tests" }
    $jar = (Resolve-Path 'target/flight-reservation-system.jar').Path
    & "$PSScriptRoot\Run-WindowsDemo.ps1" -Jar $jar
    $env:QA_EVIDENCE = Join-Path $PSScriptRoot 'evidence'
    @'
import os
import hashlib, zipfile
with zipfile.ZipFile('target/flight-reservation-system.jar') as z:
    names = sorted(n for n in z.namelist() if not n.endswith('/') and not n.startswith('META-INF/maven/') and n != 'META-INF/MANIFEST.MF')
    assert b'Main-Class: frs.Main' in z.read('META-INF/MANIFEST.MF')
    digest = hashlib.sha256(b''.join(n.encode() + bytes(1) + hashlib.sha256(z.read(n)).digest() for n in names)).hexdigest()
    with open(os.path.join(os.environ['QA_EVIDENCE'],'entries.txt'),'w') as out:
        for n in names:
            print(hashlib.sha256(z.read(n)).hexdigest(),n,file=out)
    print('Runtime entries',len(names),'SHA256',digest)
    if digest != 'dd2ce9a8f2f68c7e43238c4bd82d61eea3c8e77a07f858bc7d88f9862ad0e6c2':
        raise SystemExit('Runtime content differs from the packaged candidate. Compare entry hashes in evidence.')
'@ | python -
    if ($LASTEXITCODE -ne 0) { throw 'Runtime comparison failed' }
} finally { Pop-Location }
