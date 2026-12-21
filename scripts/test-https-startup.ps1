#Requires -Version 7.0
# Offline checks: no DNS updates, task registration, process stops or database writes.
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
. (Join-Path $PSScriptRoot 'https-processes.ps1')
function Require([bool] $Condition, [string] $Message) {
    if (-not $Condition) { throw $Message }
}
$process = Get-Process -Id $PID
$current = [pscustomobject](Get-ProcessRecord $process)
$reused = [pscustomobject]@{Id=$PID;Path=$current.Path;StartTicks='0'}
$wrongPath = [pscustomobject]@{Id=$PID;Path='C:/unrelated.exe';StartTicks=$current.StartTicks}
Require ($null -ne (Get-ManagedProcess $current)) 'Actual process identity was rejected.'
Require ($null -eq (Get-ManagedProcess $reused)) 'A reused PID was accepted.'
Require ($null -eq (Get-ManagedProcess $wrongPath)) 'An unrelated executable was accepted.'
Require ((Get-HttpsRunMode $false $null) -eq 'Network') 'Omitted mode did not select DuckDNS network HTTPS.'
Require ((Get-HttpsRunMode $true 'Network') -eq 'Network') 'Explicit network mode changed.'
Require ((Get-HttpsRunMode $true 'Preview') -eq 'Preview') 'Explicit preview mode changed.'
$fixture = Join-Path $PSScriptRoot ("../build/https runtime " + [guid]::NewGuid().ToString('N'))
$source = Join-Path $fixture 'build/install/lift-trax-java/lib'
New-Item -ItemType Directory -Path $source -Force | Out-Null
$jar = Join-Path $source 'lift-trax-java-test.jar'
Set-Content -LiteralPath $jar 'first'
Set-Content -LiteralPath (Join-Path $source 'old.jar') 'dependency'
$live = Split-Path -Parent (Get-HttpsClasspath $fixture $true)
Set-Content -LiteralPath $jar 'second'
Remove-Item -LiteralPath (Join-Path $source 'old.jar')
Require ((Get-Content -LiteralPath (Join-Path $live 'lift-trax-java-test.jar')) -eq 'first') 'A rebuild changed live code.'
Require (Test-Path -LiteralPath (Join-Path $live 'old.jar')) 'A rebuild removed a live dependency.'
$recovered = Split-Path -Parent (Get-HttpsClasspath $fixture $true)
Require ((Get-Content -LiteralPath (Join-Path $recovered 'lift-trax-java-test.jar')) -eq 'first') 'Offline recovery picked up a different build.'
$updated = Split-Path -Parent (Get-HttpsClasspath $fixture $false)
Require ((Get-Content -LiteralPath (Join-Path $updated 'lift-trax-java-test.jar')) -eq 'second') 'Restart missed the new build.'
Require (-not (Test-Path -LiteralPath (Join-Path $updated 'old.jar'))) 'Restart retained a stale dependency.'

function curl.exe { $script:LASTEXITCODE = $script:curlExit; return $script:response }
$script:curlExit = 0
foreach ($response in @('200 1024', '303 0')) {
    Require (Test-HttpsLogin 'test.localhost' 443 @()) "Valid login response rejected: $response"
}
foreach ($response in @('200 0', '502 0', '500 1024')) {
    Require (-not (Test-HttpsLogin 'test.localhost' 443 @())) "Invalid login response accepted: $response"
}
$script:curlExit = 18
$script:response = '200 512'
Require (-not (Test-HttpsLogin 'test.localhost' 443 @())) 'An incomplete transfer was accepted.'

Require (Test-LoopbackListenerAddress '127.0.0.1') 'IPv4 loopback was rejected.'
Require (Test-LoopbackListenerAddress '::1') 'IPv6 loopback was rejected.'
Require (-not (Test-LoopbackListenerAddress '0.0.0.0')) 'IPv4 wildcard was accepted as loopback.'
Require (-not (Test-LoopbackListenerAddress '192.168.1.42')) 'A LAN address was accepted as loopback.'
$script:listeners = @()
function Get-NetTCPConnection {
    param($State, $LocalPort, $ErrorAction)
    return @($script:listeners | Where-Object { $_.LocalPort -eq $LocalPort })
}
Assert-NoLanListener 8080 'Synthetic HTTP'
$script:listeners = @([pscustomobject]@{LocalAddress='0.0.0.0';LocalPort=8080;OwningProcess=100})
try {
    Assert-NoLanListener 8080 'Synthetic HTTP'
    throw 'A LAN-facing listener was accepted.'
} catch {
    Require ($_.Exception.Message.Contains('LAN-facing listener')) 'LAN-listener failure was not actionable.'
}
$syntheticProcess = [pscustomobject]@{Id=100}
$script:listeners = @([pscustomobject]@{LocalAddress='127.0.0.1';LocalPort=18080;OwningProcess=100})
Assert-ProcessListener $syntheticProcess 18080 'Loopback' 'Synthetic backend'
try {
    Assert-ProcessListener $syntheticProcess 18080 'Network' 'Synthetic proxy'
    throw 'A loopback proxy was accepted as network-facing.'
} catch {
    Require ($_.Exception.Message.Contains('not reachable')) 'Proxy-listener failure was not actionable.'
}
$script:listeners = @()
Require ((Get-HttpsRecoveryAction $null) -eq 'Start') 'First startup would not recover.'
$state = [pscustomobject]@{Mode='Network';Proxy=$current;Backend=$current}
Require ((Get-HttpsRecoveryAction $state) -eq 'KeepRunning') 'Healthy processes would be restarted.'
$state.Proxy=$reused
Require ((Get-HttpsRecoveryAction $state) -eq 'Restart') 'Dead proxy would not recover.'
$state.Proxy=$current
$state.Backend=$reused
Require ((Get-HttpsRecoveryAction $state) -eq 'Restart') 'Dead backend would not recover.'
$state.Proxy=$reused
Require ((Get-HttpsRecoveryAction $state) -eq 'Restart') 'Stale reboot state would not recover.'
$state.Mode='Preview'
Require ((Get-HttpsRecoveryAction $state) -eq 'LeavePreview') 'Automatic recovery would replace a preview.'
$script:startAttempts = 0
function Start-ScheduledTask { $script:startAttempts++ }
function Get-ScheduledTask {
    [pscustomobject]@{State=$(if ($script:startAttempts -ge 2) { 'Running' } else { 'Ready' })}
}
Start-HttpsRecoveryTask 'Synthetic LiftTrax Task' 2 1 0
Require ($script:startAttempts -eq 2) 'Recovery task start did not retry after a lost first start.'

function New-ScheduledTaskAction {
    param($Execute, $Argument, $WorkingDirectory)
    [pscustomobject]@{Execute=$Execute;Arguments=$Argument;WorkingDirectory=$WorkingDirectory}
}
$script:taskUpdates = 0
function Set-ScheduledTask {
    param($TaskName, $Action, $ErrorAction)
    $script:taskUpdates++
    $script:updatedAction = $Action
}
$startupScript = 'C:\checkout with spaces\scripts\https-startup.ps1'
$powerShellPath = 'C:\PowerShell with spaces\pwsh.exe'
$legacyAction = [pscustomobject]@{
    Execute=$powerShellPath
    Arguments='-NoProfile -NonInteractive -WindowStyle Hidden -File "' + $startupScript + '" -Action Run'
}
$task = [pscustomobject]@{TaskName='Synthetic LiftTrax Task';Actions=@($legacyAction)}
Require ((Get-HttpsRecoveryPowerShell $task $startupScript) -eq $powerShellPath) 'Legacy runtime discovery failed.'
Set-HttpsRecoveryTaskLauncher $task $startupScript
Require ($taskUpdates -eq 1) 'Legacy task was not upgraded.'
Require ($updatedAction.Execute -eq (Join-Path $env:SystemRoot 'System32/conhost.exe')) 'Recovery does not use the system console host.'
Require ($updatedAction.Arguments.StartsWith('--headless "' + $powerShellPath + '" ')) 'Recovery could create a visible console or lose a runtime path with spaces.'
Require ($updatedAction.WorkingDirectory -eq 'C:\checkout with spaces') 'Task working directory changed.'
$task.Actions = @($updatedAction)
Require ((Get-HttpsRecoveryPowerShell $task $startupScript) -eq $powerShellPath) 'Headless runtime discovery failed.'
Set-HttpsRecoveryTaskLauncher $task $startupScript
Require ($taskUpdates -eq 1) 'An already upgraded task was rewritten.'
Require ($null -eq (Get-HttpsRecoveryPowerShell $task 'C:\other checkout\scripts\https-startup.ps1')) 'Another checkout was accepted.'
try {
    Set-HttpsRecoveryTaskLauncher $task 'C:\other checkout\scripts\https-startup.ps1'
    throw 'An unrelated task was upgraded.'
} catch {
    Require ($_.Exception.Message.Contains('belongs to another checkout')) 'Unrelated task failure was not actionable.'
}
Require ($taskUpdates -eq 1) 'An unrelated task was modified.'
$task.Actions[0].Arguments += ' -ExtraCommand'
Require ($null -eq (Get-HttpsRecoveryPowerShell $task $startupScript)) 'Unexpected command arguments were accepted.'
$task.Actions = @($legacyAction, $legacyAction)
Require ($null -eq (Get-HttpsRecoveryPowerShell $task $startupScript)) 'Multiple task actions were accepted.'

# Reproduce a Ready task whose old PowerShell child survived conhost stopping.
$task.Actions = @($legacyAction)
$watcher = [pscustomobject]@{
    ProcessId=12345; ExecutablePath=$powerShellPath
    CommandLine='"' + $powerShellPath + '" -NoProfile -NonInteractive -WindowStyle Hidden -File "' + $startupScript + '" -Action Run'
}
Require (Test-HttpsRecoveryCommand $watcher $powerShellPath $startupScript) 'Quoted watcher command was rejected.'
$unquoted = [pscustomobject]@{
    ExecutablePath='C:\runtime\pwsh.exe'
    CommandLine='C:\runtime\pwsh.exe -NoProfile -NonInteractive -WindowStyle Hidden -File C:\checkout\scripts\https-startup.ps1 -Action Run'
}
Require (Test-HttpsRecoveryCommand $unquoted $unquoted.ExecutablePath 'C:\checkout\scripts\https-startup.ps1') 'Unquoted paths without spaces were rejected.'
$unrelatedCommands = @(
    ($watcher.CommandLine + ' -ExtraCommand')
    $watcher.CommandLine.Replace('-Action Run', '-Action Once')
    $watcher.CommandLine.Replace($startupScript, 'C:\other\scripts\https-startup.ps1')
    ('-Command "' + $watcher.CommandLine + '"')
)
foreach ($command in $unrelatedCommands) {
    $unrelated = [pscustomobject]@{ExecutablePath=$powerShellPath;CommandLine=$command}
    Require (-not (Test-HttpsRecoveryCommand $unrelated $powerShellPath $startupScript)) 'An unrelated shell command was accepted.'
}
$unrelated = [pscustomobject]@{ExecutablePath='C:\other\pwsh.exe';CommandLine=$watcher.CommandLine}
Require (-not (Test-HttpsRecoveryCommand $unrelated $powerShellPath $startupScript)) 'An unrelated runtime was accepted.'
$script:fakeProcess = [pscustomobject]@{Id=12345;Path=$powerShellPath;StartTime=[DateTime]::Now}
$fakeProcess | Add-Member -MemberType ScriptMethod -Name WaitForExit -Value { param($timeout) return $true }
$script:stopAttempts = 0
$script:taskStops = 0
$script:reusePid = $false
function Get-ScheduledTask { [pscustomobject]@{State='Ready'} }
function Stop-ScheduledTask { param($TaskName, $ErrorAction) $script:taskStops++ }
function Get-Process { param($Name, $Id, $ErrorAction) return $script:fakeProcess }
function Get-CimInstance {
    param($ClassName, $Filter, $ErrorAction)
    if ($script:reusePid) { $script:fakeProcess.StartTime = $script:fakeProcess.StartTime.AddSeconds(1) }
    return $watcher
}
function Stop-Process { param($InputObject, $ErrorAction) $script:stopAttempts++ }
Stop-HttpsRecoveryTask $task $startupScript
Require ($taskStops -eq 1 -and $stopAttempts -eq 1) 'A detached watcher was not stopped when its task was Ready.'
$watcher.CommandLine += ' -ExtraCommand'
Stop-HttpsRecoveryTask $task $startupScript
Require ($taskStops -eq 2 -and $stopAttempts -eq 1) 'An unrelated command was stopped by watcher cleanup.'
$watcher.CommandLine = $watcher.CommandLine.Replace(' -ExtraCommand', '')
$script:reusePid = $true
Stop-HttpsRecoveryTask $task $startupScript
Require ($taskStops -eq 3 -and $stopAttempts -eq 1) 'A reused PID was stopped during watcher discovery.'
try {
    Stop-HttpsRecoveryTask $task 'C:\other\scripts\https-startup.ps1'
    throw 'An unrelated checkout was stopped.'
} catch {
    Require ($_.Exception.Message.Contains('belongs to another checkout')) 'Unrelated checkout failure was not actionable.'
}
Require ($taskStops -eq 3 -and $stopAttempts -eq 1) 'An unrelated task or process was stopped.'
Write-Host 'HTTPS recovery, detached watcher cleanup, process identity, preview isolation, and headless task migration checks passed.'
