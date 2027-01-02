<#
  Ancient Warfare 2 verification: one run per milestone checkpoint. Results in verification\<stamp>\summary.md, every log and
  picture next to it, and the tested jar under release\. Nothing is pushed or published, and no launcher instance is read or changed.

  It fetches the branch from GitHub into a temporary folder and tests that, so nothing has to be applied or committed first.

  Checks
    V0-jdk     a JDK 21
    V1-build   gradlew build from a fresh clone
    V2-tests   all game tests on a development server
    V2-create  the same with Create
    V2-spells  the same with Spell Engine
    V2-combat  the same with Better Combat
    V3-server  the finished jar alone on a real NeoForge server: starts, no errors, stops
    V3-tests   the finished jar on that server with all game tests
    V3-claims  parties and claims of Open Parties and Claims, which is downloaded for it
    V3-restart a quarry that keeps its chunk loaded, storage, a flywheel, mail under way, and hired people asleep, packed up and fallen, before and after the server was stopped and started again
    V4-client  scripted client with JEI: benches, building tools, examples, trade, settings, digging, gates, fighting
    V4-people  scripted client: hired people, their window, the baton, orders, town hall
    V4-create  scripted client with Create: machines, warehouse, mail, backpacks, orders, a trader and his customer
    V4-books   scripted client: manual, research book, choosing between recipes, keys, construction and info tool, skins
    V4-siege   scripted client: all siege engines, their windows, driving, aiming, firing, engineers
    V5-combat  scripted client with Better Combat: stances, and a duel with sword and shield

  V3 needs -AcceptMinecraftEula: it writes eula=true for the test server, which accepts https://aka.ms/MinecraftEULA.
  V4 and V5 open a game window for a few minutes each. The game does not take the mouse, so you can go on working in other
  windows; only do not close it, and do not type or click into it.

  Usage:
    powershell -ExecutionPolicy Bypass -File tools\verify\verify-aw2.ps1 -AcceptMinecraftEula
      [-SkipClient]  without V4 and V5, so that no window opens     [-KeepClone]  leave the temporary folder
      [-Only V4-client,V4-books]  only these parts, after V0 and V1, for a second look at what failed
      [-JavaHome <JDK 21>] [-Source <repository>] [-Branch <name>]
#>
param(
  [string] $JavaHome = '',
  [switch] $AcceptMinecraftEula,
  [switch] $SkipClient,
  [switch] $KeepClone,
  [string] $Only = '',
  [string] $Source = 'https://github.com/KuroNeko87/AncientWarfare2.git',
  [string] $Branch = 'port/1.21.1'
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$windows = $env:OS -eq 'Windows_NT'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$began = Get-Date
$stamp = $began.ToString('yyyyMMdd-HHmmss')
$out = Join-Path (Join-Path $root 'verification') $stamp
$cache = Join-Path (Join-Path $root 'verification') 'cache'
$clone = Join-Path ([IO.Path]::GetTempPath()) "aw2-verify-$stamp"
New-Item -ItemType Directory -Force -Path $out | Out-Null
$results = New-Object System.Collections.Generic.List[object]
$facts = [ordered]@{}
$script:running = $null
$parts = 'V2-tests', 'V2-create', 'V2-spells', 'V2-combat', 'V3-server', 'V3-tests', 'V3-claims', 'V3-restart', 'V4-client', 'V4-people', 'V4-create', 'V4-books', 'V4-siege', 'V5-combat'
$chosen = @($Only -split '[,; ]+' | Where-Object { $_ })
foreach ($c in $chosen) { if ($parts -notcontains $c) { Write-Host "no part is called $c. There are: $($parts -join ', ')" -ForegroundColor Red; exit 2 } }
function Test-Wanted([string] $id) { return -not $chosen.Count -or $chosen -contains $id }

function Write-Log([string] $text, [string] $color = 'Gray') {
  Write-Host $text -ForegroundColor $color
  Add-Content -LiteralPath (Join-Path $out 'console.log') -Value $text -Encoding UTF8
}
function Add-Result([string] $id, [string] $status, [string] $detail) {
  $results.Add([pscustomobject]@{ Id = $id; Status = $status; Detail = $detail })
  $c = 'Green'; if ($status -eq 'FAIL') { $c = 'Red' } elseif ($status -ne 'PASS') { $c = 'Yellow' }
  Write-Log "[$id] $status - $detail" $c
}
function Stop-Tree($p) {
  if (-not $p -or $p.HasExited) { return }
  if ($windows) { Start-Process taskkill.exe -ArgumentList "/T /F /PID $($p.Id)" -NoNewWindow -Wait -RedirectStandardOutput (Join-Path $out 'taskkill.txt') -RedirectStandardError (Join-Path $out 'taskkill.err') }
  else { $p.Kill($true) }
}
# Runs a program with its output in a file. Returns the exit code, or -1 if it had to be stopped.
function Invoke-Logged([string] $exe, [string] $arguments, [string] $folder, [string] $log, [int] $minutes, [string] $stdin = '') {
  $file = Join-Path $out $log
  $more = @{}
  if ($stdin) { $more['RedirectStandardInput'] = $stdin }
  $p = Start-Process -FilePath $exe -ArgumentList $arguments -WorkingDirectory $folder -NoNewWindow -PassThru -RedirectStandardOutput $file -RedirectStandardError "$file.err" @more
  $null = $p.Handle # otherwise Windows PowerShell forgets the exit code
  $script:running = $p
  if (-not $p.WaitForExit($minutes * 60000)) { Write-Log "$log : still running after $minutes minutes, stopping it" 'Yellow'; Stop-Tree $p; return -1 }
  $p.WaitForExit()
  $script:running = $null
  return $p.ExitCode
}
function Invoke-Gradle([string] $tasks, [string] $log, [int] $minutes) {
  if ($windows) { return Invoke-Logged 'cmd.exe' "/c gradlew.bat --no-daemon --console=plain $tasks" $clone $log $minutes }
  return Invoke-Logged 'bash' "gradlew --no-daemon --console=plain $tasks" $clone $log $minutes
}
function Read-Log([string] $log) {
  $file = Join-Path $out $log
  if (Test-Path -LiteralPath $file) { return @(Get-Content -LiteralPath $file -Encoding UTF8) }
  return @()
}
# What Gradle says went wrong, for the summary
function Get-Cause([string] $log) {
  $lines = @(Read-Log "$log.err") + @(Read-Log $log)
  for ($i = 0; $i -lt $lines.Count - 1; $i++) { if ($lines[$i] -match 'What went wrong') { return "$(($lines[($i + 1)..([Math]::Min($i + 3, $lines.Count - 1))] | ForEach-Object { $_.Trim() }) -join ' ')" } }
  return ''
}
function Get-Failures([string[]] $lines) {
  return @($lines | Where-Object { $_ -match 'LogTestReporter' -and $_ -match ' failed( at |! )' } | ForEach-Object { ($_ -replace '^.*LogTestReporter\S*\s*', '').Trim() })
}
function Add-Tests([string] $id, [string] $log, [int] $code, [string] $where) {
  $lines = Read-Log $log
  $passed = @($lines | Where-Object { $_ -match 'All (\d+) required tests passed' }) | Select-Object -Last 1
  $failed = Get-Failures $lines
  if ($code -eq 0 -and $passed) { $null = $passed -match 'All (\d+) required'; Add-Result $id 'PASS' "$($Matches[1]) of $($Matches[1]) game tests $where" }
  elseif ($failed.Count) { Add-Result $id 'FAIL' "$($failed.Count) game tests failed $where : $($failed -join ' | ')" }
  else { Add-Result $id 'FAIL' "the tests did not finish (exit code $code, see $log) $(Get-Cause $log)" }
}
function Add-Client([string] $id, [string] $log, [string] $arguments, [string] $what) {
  $run = Join-Path $clone 'run/client'
  New-Item -ItemType Directory -Force -Path $run | Out-Null
  [IO.File]::WriteAllText((Join-Path $run 'options.txt'), "onboardAccessibility:false`npauseOnLostFocus:false`ntutorialStep:none`nguiScale:2`nfullscreen:false`nsoundCategory_master:0.0`n")
  if (Test-Path -LiteralPath (Join-Path $run 'screenshots')) { Remove-Item -Recurse -Force -LiteralPath (Join-Path $run 'screenshots') }
  Write-Log "[$id] a game window opens now. Work on in other windows, it does not take the mouse; just do not close it" 'Cyan'
  $code = Invoke-Gradle "runClient $arguments" $log 20
  $lines = Read-Log $log
  $ok = @($lines | Where-Object { $_ -match 'AW SMOKE ok ' }).Count
  $bad = @($lines | Where-Object { $_ -match 'AW SMOKE FAIL' } | ForEach-Object { ($_ -replace '^.*AW SMOKE FAIL', '').Trim() })
  $done = @($lines | Where-Object { $_ -match 'AW SMOKE DONE' }).Count
  if (Test-Path -LiteralPath (Join-Path $run 'screenshots')) { Copy-Item -Recurse -LiteralPath (Join-Path $run 'screenshots') -Destination (Join-Path $out "$id-pictures") }
  foreach ($sub in 'logs', 'crash-reports') { if (Test-Path -LiteralPath (Join-Path $run $sub)) { Copy-Item -Recurse -Force -LiteralPath (Join-Path $run $sub) -Destination (Join-Path $out "$id-$sub"); Remove-Item -Recurse -Force -LiteralPath (Join-Path $run $sub) } }
  if ($bad.Count) { Add-Result $id 'FAIL' "$ok checks passed, $($bad.Count) failed ($what): $($bad -join ' | ')" }
  elseif (-not $done) { Add-Result $id 'FAIL' "the client stopped after $ok checks, before the end (exit code $code, see $log) $(Get-Cause $log)" }
  else { Add-Result $id 'PASS' "$ok checks ($what)" }
}
function New-Server([string] $name, [string[]] $mods, [string] $forge) {
  $dir = Join-Path $out $name
  New-Item -ItemType Directory -Force -Path (Join-Path $dir 'mods') | Out-Null
  if ($windows) { New-Item -ItemType Junction -Path (Join-Path $dir 'libraries') -Target (Join-Path $forge 'libraries') | Out-Null }
  else { New-Item -ItemType SymbolicLink -Path (Join-Path $dir 'libraries') -Target (Join-Path $forge 'libraries') | Out-Null }
  foreach ($m in $mods) { Copy-Item -LiteralPath $m -Destination (Join-Path $dir 'mods') }
  [IO.File]::WriteAllText((Join-Path $dir 'eula.txt'), "eula=true`n")
  [IO.File]::WriteAllText((Join-Path $dir 'server.properties'), "server-port=25621`nserver-ip=127.0.0.1`nonline-mode=false`nlevel-type=minecraft\:flat`nlevel-seed=12345`ngenerate-structures=false`nspawn-protection=0`nview-distance=8`nsimulation-distance=8`nmax-tick-time=-1`nsync-chunk-writes=false`n")
  return $dir
}
function Get-LogErrors([string] $file) {
  if (-not (Test-Path -LiteralPath $file)) { return @("no $file") }
  # Minecraft's own: no answer from Mojang or NeoForge, a frame without a wall, a flat world without a recipe for its layers.
  return @(Get-Content -LiteralPath $file -Encoding UTF8 | Where-Object { $_ -match '/(ERROR|FATAL)\]' -and $_ -notmatch 'Yggdrasil|VersionChecker|HangingEntity|No key layers in MapLike' })
}

try {
  # ---- V0: the newest JDK 21 beside the project, if none was named
  if (-not $JavaHome) {
    $near = Join-Path $root '..'
    $JavaHome = @($near, (Join-Path $near 'java')) | Where-Object { Test-Path -LiteralPath $_ } | ForEach-Object { Get-ChildItem -LiteralPath $_ -Directory } | Where-Object {
      $file = Join-Path $_.FullName 'release'
      (Test-Path -LiteralPath (Join-Path $_.FullName $(if ($windows) { 'bin/javac.exe' } else { 'bin/javac' }))) -and (Test-Path -LiteralPath $file) -and (@(Get-Content -LiteralPath $file) -match '^JAVA_VERSION="?21\.')
    } | Sort-Object { [int] ((@(Get-Content -LiteralPath (Join-Path $_.FullName 'release')) -match '^JAVA_VERSION=')[0] -replace '^JAVA_VERSION="?21\.\d+\.(\d+).*$', '$1' -replace '\D.*$', '') } | Select-Object -Last 1 -ExpandProperty FullName
    if (-not $JavaHome) { Add-Result 'V0-jdk' 'FAIL' 'no JDK 21 beside the project folder (use -JavaHome)'; throw 'stopped' }
  }
  $java = Join-Path $JavaHome $(if ($windows) { 'bin/java.exe' } else { 'bin/java' })
  $release = Join-Path $JavaHome 'release'
  $version = if (Test-Path -LiteralPath $release) { (@(Get-Content -LiteralPath $release) -match '^JAVA_VERSION=') -replace '[^0-9._]', '' | Select-Object -First 1 } else { '' }
  if ("$version" -notmatch '^_?21(\.|$)') { Add-Result 'V0-jdk' 'FAIL' "no JDK 21 at $JavaHome (use -JavaHome)"; throw 'stopped' }
  $JavaHome = (Resolve-Path -LiteralPath $JavaHome).Path; $java = (Resolve-Path -LiteralPath $java).Path
  $env:JAVA_HOME = $JavaHome
  Add-Result 'V0-jdk' 'PASS' "JDK $("$version".TrimStart('_'))"
  if (-not (Get-Command git -ErrorAction SilentlyContinue)) { Add-Result 'V1-build' 'FAIL' 'git is not on PATH'; throw 'stopped' }

  # ---- V1
  Write-Log "fetching $Branch (about 200 MB)"
  $code = Invoke-Logged 'git' "-c core.longpaths=true clone --quiet --depth 1 --single-branch --branch $Branch `"$Source`" `"$clone`"" $out 'V1-clone.log' 30
  if ($code -ne 0) { Add-Result 'V1-build' 'FAIL' 'the branch could not be fetched (V1-clone.log.err)'; throw 'stopped' }
  $facts['Commit'] = "$(& git -C $clone log -1 --format='%h %s')"
  $facts['Branch'] = $Branch
  Write-Log "testing $($facts['Commit'])"
  $newest = Join-Path $clone 'tools/verify/verify-aw2.ps1'
  if ((Test-Path -LiteralPath $newest) -and ((Get-Content -Raw -LiteralPath $newest) -replace "`r", '') -ne ((Get-Content -Raw -LiteralPath $PSCommandPath) -replace "`r", '')) {
    $facts['Note'] = 'this script differs from the one in the branch'
    Write-Log $facts['Note'] 'Yellow'
  }
  $code = Invoke-Gradle 'build gametestJar' 'V1-build.log' 40
  $jar = @(Get-ChildItem -Path (Join-Path $clone 'build/libs') -Filter '*.jar' -ErrorAction SilentlyContinue) | Select-Object -First 1
  $testJar = @(Get-ChildItem -Path (Join-Path $clone 'build/testlibs') -Filter '*.jar' -ErrorAction SilentlyContinue) | Select-Object -First 1
  if ($code -ne 0 -or -not $jar -or -not $testJar) { Add-Result 'V1-build' 'FAIL' "the build failed (exit code $code, V1-build.log) $(Get-Cause 'V1-build.log')"; throw 'stopped' }
  New-Item -ItemType Directory -Force -Path (Join-Path $out 'release') | Out-Null
  Copy-Item -LiteralPath $jar.FullName -Destination (Join-Path $out 'release')
  $facts['Jar'] = "release/$($jar.Name)"
  $facts['SHA-256'] = (Get-FileHash -LiteralPath $jar.FullName -Algorithm SHA256).Hash.ToLower()
  Add-Result 'V1-build' 'PASS' "$($jar.Name), $([math]::Round($jar.Length / 1MB, 1)) MB"

  # ---- V2
  if (Test-Wanted 'V2-tests') { Add-Tests 'V2-tests' 'V2-tests.log' (Invoke-Gradle 'runGameTestServer' 'V2-tests.log' 20) 'on a development server' }
  if (Test-Wanted 'V2-create') { Add-Tests 'V2-create' 'V2-create.log' (Invoke-Gradle 'runGameTestServer -PwithCreate' 'V2-create.log' 20) 'with Create' }
  if (Test-Wanted 'V2-spells') { Add-Tests 'V2-spells' 'V2-spells.log' (Invoke-Gradle 'runGameTestServer -PwithSpellEngine' 'V2-spells.log' 20) 'with Spell Engine' }
  if (Test-Wanted 'V2-combat') { Add-Tests 'V2-combat' 'V2-combat.log' (Invoke-Gradle 'runGameTestServer -PwithBetterCombat' 'V2-combat.log' 20) 'with Better Combat' }

  # ---- V3
  $servers = @($parts | Where-Object { $_ -like 'V3-*' -and (Test-Wanted $_) })
  if (-not $servers.Count) { }
  elseif (-not $AcceptMinecraftEula) { foreach ($id in $servers) { Add-Result $id 'SKIP' 'needs -AcceptMinecraftEula' } }
  else {
    $forgeVersion = "$((@(Get-Content (Join-Path $clone 'gradle.properties')) -match '^neoforge_version=') -replace '^neoforge_version=', '')".Trim()
    $forge = Join-Path $cache "neoforge-$forgeVersion"
    $list = "libraries/net/neoforged/neoforge/$forgeVersion/$(if ($windows) { 'win_args.txt' } else { 'unix_args.txt' })"
    $free = $true
    try { $l = New-Object Net.Sockets.TcpListener([Net.IPAddress]::Loopback, 25621); $l.Start(); $l.Stop() } catch { $free = $false }
    if (-not (Test-Path -LiteralPath (Join-Path $forge $list))) {
      Write-Log "installing the NeoForge $forgeVersion server (once)"
      New-Item -ItemType Directory -Force -Path $forge | Out-Null
      $installer = Join-Path $forge 'installer.jar'
      try {
        [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
        Invoke-WebRequest -UseBasicParsing -Uri "https://maven.neoforged.net/releases/net/neoforged/neoforge/$forgeVersion/neoforge-$forgeVersion-installer.jar" -OutFile $installer
        $null = Invoke-Logged $java "-jar `"$installer`" --installServer `"$forge`"" $forge 'V3-neoforge-install.log' 15
      } catch { Write-Log "$_" 'Red' }
    }
    if (-not $free) { foreach ($id in $servers) { Add-Result $id 'FAIL' 'port 25621 is in use: is another test still running?' } }
    elseif (-not (Test-Path -LiteralPath (Join-Path $forge $list))) { foreach ($id in $servers) { Add-Result $id 'FAIL' 'the NeoForge server could not be installed (V3-neoforge-install.log)' } }
    else {
      if (Test-Wanted 'V3-server') {
        $dir = New-Server 'V3-server' @($jar.FullName) $forge
        [IO.File]::WriteAllText((Join-Path $dir 'commands.txt'), "stop`n")
        $code = Invoke-Logged $java "-Xmx3G @$list nogui" $dir 'V3-server.log' 10 (Join-Path $dir 'commands.txt')
        $log = Join-Path $out 'V3-server.log' # not logs/latest.log: Minecraft starts a new one at midnight
        $errors = Get-LogErrors $log
        $up = (Test-Path -LiteralPath $log) -and (Select-String -LiteralPath $log -Pattern 'Done \(' -Quiet)
        if (-not $up) { Add-Result 'V3-server' 'FAIL' "the server did not start (exit code $code, V3-server.log)" }
        elseif ($errors.Count) { Add-Result 'V3-server' 'FAIL' "started, but with $($errors.Count) errors: $(($errors | Select-Object -First 3) -join ' | ')" }
        else { Add-Result 'V3-server' 'PASS' "started on NeoForge $forgeVersion without errors" }
      }

      if (Test-Wanted 'V3-tests') {
        $dir = New-Server 'V3-tests' @($jar.FullName, $testJar.FullName) $forge
        $code = Invoke-Logged $java "-Xmx3G -Dawtest.auto=true @$list nogui" $dir 'V3-tests.log' 15
        $lines = Read-Log 'V3-tests.log'
        $line = @($lines | Where-Object { $_ -match 'AWTEST DONE: (\d+) tests, (\d+) failed' }) | Select-Object -Last 1
        if (-not $line) { Add-Result 'V3-tests' 'FAIL' "the tests did not finish (exit code $code, V3-tests.log)" }
        else {
          $null = $line -match 'AWTEST DONE: (\d+) tests, (\d+) failed'; $all = [int] $Matches[1]; $lost = [int] $Matches[2]
          if ($lost -eq 0 -and $all -gt 0) { Add-Result 'V3-tests' 'PASS' "$all of $all game tests with the finished jar" }
          else { Add-Result 'V3-tests' 'FAIL' "$lost of $all failed: $((Get-Failures $lines) -join ' | ')" }
        }
      }

      if (Test-Wanted 'V3-claims') {
        # Whose land is whose, asked of a real claim mod. It cannot run on the development server.
        $pac = "$((@(Get-Content (Join-Path $clone 'gradle.properties')) -match '^open_pac_version=') -replace '^open_pac_version=', '')".Trim()
        $pacJar = Join-Path $cache "open-parties-and-claims-$pac.jar"
        if (-not (Test-Path -LiteralPath $pacJar)) {
          try {
            [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
            Invoke-WebRequest -UseBasicParsing -Uri "https://api.modrinth.com/maven/maven/modrinth/open-parties-and-claims/$pac/open-parties-and-claims-$pac.jar" -OutFile $pacJar
          } catch { Write-Log "$_" 'Red'; Remove-Item -LiteralPath $pacJar -ErrorAction SilentlyContinue }
        }
        if (-not (Test-Path -LiteralPath $pacJar)) { Add-Result 'V3-claims' 'FAIL' 'Open Parties and Claims could not be downloaded from Modrinth' }
        else {
          $dir = New-Server 'V3-claims' @($jar.FullName, $testJar.FullName, $pacJar) $forge
          $code = Invoke-Logged $java "-Xmx3G -Dawtest.auto=true -Dawtest.only=claims @$list nogui" $dir 'V3-claims.log' 10
          $lines = Read-Log 'V3-claims.log'
          $line = @($lines | Where-Object { $_ -match 'AWTEST DONE: (\d+) tests, (\d+) failed' }) | Select-Object -Last 1
          if (-not $line) { Add-Result 'V3-claims' 'FAIL' "the tests did not finish (exit code $code, V3-claims.log)" }
          else {
            $null = $line -match 'AWTEST DONE: (\d+) tests, (\d+) failed'
            if ([int] $Matches[2] -eq 0 -and [int] $Matches[1] -gt 0) { Add-Result 'V3-claims' 'PASS' "parties, allies and borders of Open Parties and Claims $($pac -replace '^neoforge-1\.21\.1-', '')" }
            else { Add-Result 'V3-claims' 'FAIL' "$((Get-Failures $lines) -join ' | ')" }
          }
        }
      }

      if (Test-Wanted 'V3-restart') {
        # The same world twice. Hired people have to be the same afterwards, wherever they were.
        $dir = New-Server 'V3-restart' @($jar.FullName, $testJar.FullName) $forge
        $good = 0
        foreach ($part in 1, 2) {
          $code = Invoke-Logged $java "-Xmx3G -Dawtest.auto=true -Dawtest.only=restart @$list nogui" $dir "V3-restart-$part.log" 10
          $lines = Read-Log "V3-restart-$part.log"
          if (@($lines | Where-Object { $_ -match $(if ($part -eq 1) { 'AWRESTART prepared' } else { 'AWRESTART found everybody' }) }).Count) { $good = $part } else { break }
        }
        if ($good -eq 2) { Add-Result 'V3-restart' 'PASS' 'people asleep, packed up and fallen, storage, flywheel, courier and mail under way are the same after a restart, and a quarry digs on' }
        else { Add-Result 'V3-restart' 'FAIL' "part $($good + 1) (V3-restart-$($good + 1).log, exit code $code): $((@($lines | Where-Object { $_ -match 'restart failed!' }) -replace '^.*restart failed! ', '') -join ' | ')" }
      }
    }
  }

  # ---- V4, V5
  if ($SkipClient) { foreach ($id in @($parts | Where-Object { $_ -match '^V[45]-' -and (Test-Wanted $_) })) { Add-Result $id 'SKIP' '-SkipClient' } }
  else {
    if (Test-Wanted 'V4-client') { Add-Client 'V4-client' 'V4-client.log' '-PwithJei -Psmoke' 'the whole tour' }
    if (Test-Wanted 'V4-people') { Add-Client 'V4-people' 'V4-people.log' '-Psmoke=people' 'hired people and the town hall' }
    if (Test-Wanted 'V4-create') { Add-Client 'V4-create' 'V4-create.log' '-PwithCreate -Psmoke=machines' 'machines, storage and traders, with Create' }
    if (Test-Wanted 'V4-books') { Add-Client 'V4-books' 'V4-books.log' '-Psmoke=books' 'manual, research book, choosing recipes, keys, tools of creative mode' }
    if (Test-Wanted 'V4-siege') { Add-Client 'V4-siege' 'V4-siege.log' '-Psmoke=vehicles' 'siege engines: windows, driving, aiming, firing, engineers' }
    if (Test-Wanted 'V5-combat') { Add-Client 'V5-combat' 'V5-combat.log' '-PwithBetterCombat -Psmoke=combat' 'fighting with Better Combat' }
  }
} catch {
  if ("$_" -ne 'stopped') { Add-Result 'script' 'FAIL' "$_ ($($_.InvocationInfo.ScriptLineNumber))" }
} finally {
  Stop-Tree $script:running
  foreach ($s in 'V3-server', 'V3-tests', 'V3-claims', 'V3-restart') { # only the link; what it points to stays
    $link = Join-Path (Join-Path $out $s) 'libraries'
    if (Test-Path -LiteralPath $link) { (Get-Item -LiteralPath $link -Force).Delete() }
  }
  if ((Test-Path -LiteralPath $clone) -and -not $KeepClone) {
    try { Remove-Item -Recurse -Force -LiteralPath $clone } catch { Write-Log "the temporary folder could not be removed: $clone" 'Yellow' }
  }
  $failed = @($results | Where-Object { $_.Status -eq 'FAIL' }).Count
  $skipped = @($results | Where-Object { $_.Status -eq 'SKIP' }).Count
  $verdict = if ($failed) { "$failed FAILED" } elseif ($skipped) { "passed, $skipped skipped" } elseif ($chosen.Count) { "passed, only $($chosen -join ', ')" } else { 'ALL PASSED' }
  $md = New-Object System.Collections.Generic.List[string]
  $md.Add('# Ancient Warfare 2 verification'); $md.Add(''); $md.Add("**$verdict** on $($began.ToString('yyyy-MM-dd HH:mm')), $([math]::Round(((Get-Date) - $began).TotalMinutes)) minutes"); $md.Add('')
  $md.Add('| | |'); $md.Add('|---|---|')
  foreach ($k in $facts.Keys) { $md.Add("| $k | $($facts[$k]) |") }
  $md.Add(''); $md.Add('| Check | Result | Detail |'); $md.Add('|---|---|---|')
  foreach ($r in $results) { $md.Add("| $($r.Id) | $($r.Status) | $($r.Detail -replace '\|', '/') |") }
  [IO.File]::WriteAllText((Join-Path $out 'summary.md'), ($md -join "`n") + "`n")
  Write-Log ''
  Write-Log "$verdict - $(Join-Path $out 'summary.md')" $(if ($failed) { 'Red' } else { 'Green' })
  if ($facts['Jar']) { Write-Log "jar to play with: $(Join-Path $out $facts['Jar'])" }
}
exit $(if ($failed) { 1 } else { 0 })
