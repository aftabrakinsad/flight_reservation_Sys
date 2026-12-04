param([string]$Jar = (Join-Path $PSScriptRoot 'flight-reservation-system.jar'))
$ErrorActionPreference = 'Stop'
$Jar = (Resolve-Path -LiteralPath $Jar).Path
$work = Join-Path $env:TEMP ("SkyBook Windows check " + [guid]::NewGuid())
$evidence = Join-Path $PSScriptRoot 'evidence'
New-Item -ItemType Directory -Path $work | Out-Null
New-Item -ItemType Directory -Path $evidence -Force | Out-Null
Start-Transcript -Path (Join-Path $evidence 'desktop.txt') -Force
try {
    Write-Host ([Environment]::OSVersion.VersionString)
    Write-Host "JAR SHA256 $((Get-FileHash $Jar).Hash)"
    $copy = Join-Path $work 'flight reservation system.jar'
    Copy-Item -LiteralPath $Jar -Destination $copy
    $java = (Get-Command java.exe).Source
    $javac = (Get-Command javac.exe).Source
    & $javac -encoding UTF-8 -cp $copy -d $work (Join-Path $PSScriptRoot 'WindowsDemo.java')
    if ($LASTEXITCODE -ne 0) { throw 'Desktop test compilation failed. Use JDK 17 or later.' }
    $launch = Join-Path $work 'launch'
    $proc = Start-Process -FilePath $java -ArgumentList ('"-Duser.home=' + $launch + '" -jar "' + $copy + '"') -WorkingDirectory $work -PassThru
    try {
        for ($i=0; $i -lt 90; $i++) {
            Start-Sleep -Milliseconds 500
            $proc.Refresh()
            if ($proc.HasExited) { throw 'Packaged app exited before login.' }
            if ($proc.MainWindowTitle -eq 'Flight Reservation System') { break }
        }
        if ($proc.MainWindowTitle -ne 'Flight Reservation System') { throw 'No login window from java -jar.' }
        if (!(Test-Path (Join-Path $launch '.flight-reservation-system\flightres.db'))) { throw 'Database was not created.' }
        Write-Host 'PASS java -jar opened the login window and created SQLite data from a path containing spaces'
    } finally {
        if (!$proc.HasExited) {
            [void]$proc.CloseMainWindow()
            if (!$proc.WaitForExit(4000)) { $proc.Kill() }
        }
    }
    New-Item -ItemType File -Path (Join-Path $work 'skybook-test-only') | Out-Null
    foreach ($mode in 'book','reopen') {
        & $java "-Duser.home=$work" -cp "$work;$copy" WindowsDemo $mode $work $evidence
        if ($LASTEXITCODE -ne 0) { throw "Desktop phase failed ($mode)." }
    }
    Write-Host "PASS both desktop phases. Evidence in $evidence"
} finally { Stop-Transcript }
