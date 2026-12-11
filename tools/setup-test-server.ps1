$ErrorActionPreference = "Stop"

$serverDir = "S:\Minecraft-Server\26.3"
$pluginJar = "S:\MinecraftPlugin\TMail\build\libs\TMail-1.0.0.jar"
$java = "C:\Users\30724\.jdks\jdk-25\bin\java.exe"
$userAgent = "TMail-Setup/1.0 (local test)"

function Get-WlanAddress {
    $configs = Get-NetIPConfiguration | Where-Object {
        $_.NetAdapter.Status -eq "Up" -and
        $_.IPv4DefaultGateway -ne $null -and
        $_.InterfaceAlias -notmatch "VMware|Radmin|VPN" -and
        $_.NetAdapter.InterfaceDescription -notmatch "VMware|Radmin|VPN"
    }
    $wlan = $configs | Where-Object { $_.InterfaceAlias -eq "WLAN" -or $_.NetAdapter.InterfaceDescription -match "Wi-?Fi|Wireless|WLAN" } | Select-Object -First 1
    if (-not $wlan) {
        $wlan = $configs | Select-Object -First 1
    }
    if (-not $wlan) {
        throw "No connected wireless adapter with a default gateway was found."
    }
    return $wlan.IPv4Address.IPAddress
}

New-Item -ItemType Directory -Force -Path $serverDir | Out-Null

$buildsJson = Join-Path $env:TEMP "paper-26.3-builds.json"
curl.exe -sS -A $userAgent --max-time 60 "https://fill.papermc.io/v3/projects/paper/versions/26.3/builds" -o $buildsJson
$builds = Get-Content $buildsJson -Raw | ConvertFrom-Json
$latest = @($builds | Where-Object { $_.channel -eq "STABLE" } | Sort-Object id -Descending)[0]
if (-not $latest) {
    throw "No stable Paper 26.3 build was found."
}
$download = $latest.downloads."server:default"
$paperJar = Join-Path $serverDir "paper.jar"
$needDownload = $true
if (Test-Path $paperJar) {
    $existing = (Get-FileHash $paperJar -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($existing -eq $download.checksums.sha256.ToLowerInvariant()) {
        $needDownload = $false
    }
}
if ($needDownload) {
    $tmp = Join-Path $serverDir $download.name
    curl.exe -L -A $userAgent --retry 3 --connect-timeout 30 --max-time 300 -o $tmp $download.url
    $hash = (Get-FileHash $tmp -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($hash -ne $download.checksums.sha256.ToLowerInvariant()) {
        throw "Paper download checksum mismatch. Expected $($download.checksums.sha256), got $hash"
    }
    Copy-Item $tmp $paperJar -Force
}

$lan = Get-WlanAddress
Set-Content -Path (Join-Path $serverDir "eula.txt") -Value "eula=true" -Encoding ASCII

$rconPassword = "tmail-rcon-local"
$properties = @"
server-ip=$lan
server-port=25567
online-mode=true
enable-rcon=true
rcon.port=25575
rcon.password=$rconPassword
broadcast-rcon-to-ops=false
motd=TMail Test Server
spawn-protection=0
max-players=20
view-distance=6
simulation-distance=4
enforce-secure-profile=false
"@
Set-Content -Path (Join-Path $serverDir "server.properties") -Value $properties -Encoding ASCII

$ops = @"
[
  {
    "uuid": "e7580ed5-71e7-46dc-bc76-dbe7bb3a0901",
    "name": "SmerryBeta",
    "level": 4,
    "bypassesPlayerLimit": false
  }
]
"@
Set-Content -Path (Join-Path $serverDir "ops.json") -Value $ops -Encoding UTF8

New-Item -ItemType Directory -Force -Path (Join-Path $serverDir "plugins\TMail") | Out-Null
if (-not (Test-Path $pluginJar)) {
    throw "TMail jar is missing: $pluginJar"
}
Copy-Item $pluginJar (Join-Path $serverDir "plugins\TMail-1.0.0.jar") -Force

$config = @"
allow-self-send: false
send-cooldown-seconds: 0
title-max-length: 32
body-max-length: 1024
body-max-pages: 10
attachment-slots: 7
page-size: 28
mailbox-capacity: 200
draft-hours: 24
attachment-expire-days: 7
default-title: '未命名邮件'
server-signature: '服务器'
signature-presets:
  - '服务器'
  - 'ToiletMC 管理组'
  - '活动通知'
broadcast-blacklist:
  - ExcludedPlayer
test-seed: true

attachment-blacklist:
  materials:
    - BEDROCK
  display-name: []
  lore: []

icons:
  default: BOOK
  letter: PAPER
  gift: CHEST
  notice: BELL

sounds:
  open:
    enabled: true
    sound: UI_BUTTON_CLICK
    volume: 0.7
    pitch: 1.2
  click:
    enabled: true
    sound: UI_BUTTON_CLICK
    volume: 0.6
    pitch: 1.0
  page:
    enabled: true
    sound: ITEM_BOOK_PAGE_TURN
    volume: 0.8
    pitch: 1.0
  select:
    enabled: true
    sound: ENTITY_EXPERIENCE_ORB_PICKUP
    volume: 0.6
    pitch: 1.4
  search:
    enabled: true
    sound: BLOCK_NOTE_BLOCK_HAT
    volume: 0.7
    pitch: 1.2
  send-success:
    enabled: true
    sound: ENTITY_PLAYER_LEVELUP
    volume: 0.5
    pitch: 1.6
  send-fail:
    enabled: true
    sound: ENTITY_VILLAGER_NO
    volume: 0.8
    pitch: 1.0
  notify:
    enabled: true
    sound: BLOCK_NOTE_BLOCK_PLING
    volume: 0.8
    pitch: 1.4
  open-mail:
    enabled: true
    sound: ITEM_BOOK_PAGE_TURN
    volume: 0.8
    pitch: 0.9
  claim:
    enabled: true
    sound: ENTITY_ITEM_PICKUP
    volume: 0.8
    pitch: 1.1
  delete:
    enabled: true
    sound: BLOCK_WOOL_BREAK
    volume: 0.7
    pitch: 1.0
  reply:
    enabled: true
    sound: ENTITY_EXPERIENCE_ORB_PICKUP
    volume: 0.6
    pitch: 1.1
  error:
    enabled: true
    sound: ENTITY_VILLAGER_NO
    volume: 0.8
    pitch: 0.8
"@
Set-Content -Path (Join-Path $serverDir "plugins\TMail\config.yml") -Value $config -Encoding UTF8

Set-Content -Path (Join-Path $serverDir "tmail-bind.txt") -Value "$lan`:25567" -Encoding ASCII
Write-Output "Prepared $serverDir on $lan`:25567 using $($download.name)"
Write-Output "Java: $java"
