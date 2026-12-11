# Runs the local TMail client acceptance checks and writes the test report.
# The Minecraft clients and Paper test server must already be running on the LAN test address.

$ErrorActionPreference = "Stop"
$serverDir = "S:\Minecraft-Server\26.3"
$report = Join-Path $serverDir "tmail-test-report.txt"
$full = Join-Path $serverDir "run-tmail-full.py"

if (-not (Test-Path $full)) {
    throw "Missing acceptance script: $full"
}

python $full
if ($LASTEXITCODE -ne 0) {
    throw "Acceptance script failed with exit code $LASTEXITCODE"
}

$resultsPath = Join-Path $serverDir "tmail-full-results.json"
$results = Get-Content $resultsPath -Raw -Encoding UTF8 | ConvertFrom-Json
$failed = @($results | Where-Object { -not $_.ok })
$lines = @(
    "TMail client acceptance report"
    "Time: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')"
    "Server: $serverDir"
    "Checks: $($results.Count)"
    "Failed: $($failed.Count)"
    ""
)
foreach ($item in $results) {
    $state = if ($item.ok) { "PASS" } else { "FAIL" }
    $lines += "$state $($item.name)"
}
$lines | Set-Content -Path $report -Encoding UTF8
if ($failed.Count -gt 0) {
    throw "Acceptance checks failed: $($failed.Count)"
}
Write-Output "Wrote $report"
