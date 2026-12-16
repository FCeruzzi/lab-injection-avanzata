param(
  [int[]]$Ports = @(8010, 8011),
  [int]$WaitSeconds = 2
)

foreach ($port in $Ports) {
  $pids = Get-NetTCPConnection -LocalPort $port -ErrorAction SilentlyContinue |
    Select-Object -ExpandProperty OwningProcess -Unique

  if ($pids) {
    foreach ($procId in $pids) {
      Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
      Write-Host "Killed PID $procId on port $port"
    }
  } else {
    Write-Host "No process found on port $port"
  }
}

Start-Sleep -Seconds $WaitSeconds

foreach ($port in $Ports) {
  $inUse = Get-NetTCPConnection -LocalPort $port -ErrorAction SilentlyContinue
  if ($inUse) {
    Write-Host "Port $port still in use"
  } else {
    Write-Host "Port $port is free"
  }
}