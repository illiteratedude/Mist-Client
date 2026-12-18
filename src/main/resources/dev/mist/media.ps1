$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$managerType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType=WindowsRuntime]
$propertiesType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType=WindowsRuntime]
$asTask = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
    $_.Name -eq 'AsTask' -and $_.IsGenericMethod -and $_.GetParameters().Length -eq 1 -and
    $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
} | Select-Object -First 1

function Wait-MistOperation($operation, [Type]$resultType) {
    $task = $asTask.MakeGenericMethod($resultType).Invoke($null, @($operation))
    if (-not $task.Wait(3000)) { throw 'Timeout' }
    return $task.Result
}

$manager = Wait-MistOperation ($managerType::RequestAsync()) $managerType
while ($null -ne ($line = [Console]::ReadLine())) {
    try {
        $session = $manager.GetCurrentSession()
        if ($null -eq $session) { [Console]::WriteLine('{}'); continue }
        $info = $session.GetPlaybackInfo()
        $timeline = $session.GetTimelineProperties()
        $controls = $info.Controls
        $playing = $info.PlaybackStatus.ToString() -eq 'Playing'
        $action, $value = $line.Split(' ')
        switch ($action) {
            'Read' {
                $meta = Wait-MistOperation ($session.TryGetMediaPropertiesAsync()) $propertiesType
                $result = @{
                    title = $meta.Title
                    artist = $meta.Artist
                    playing = $playing
                    length = [long](($timeline.EndTime.Ticks - $timeline.StartTime.Ticks) / 10)
                    position = [long](($timeline.Position.Ticks - $timeline.StartTime.Ticks) / 10)
                    previous = $controls.IsPreviousEnabled
                    next = $controls.IsNextEnabled
                    play = ($playing -and $controls.IsPauseEnabled) -or (!$playing -and $controls.IsPlayEnabled)
                    seek = $controls.IsPlaybackPositionEnabled
                }
            }
            'Previous' { $result = @{ ok = Wait-MistOperation ($session.TrySkipPreviousAsync()) ([bool]) } }
            'Next' { $result = @{ ok = Wait-MistOperation ($session.TrySkipNextAsync()) ([bool]) } }
            'PlayPause' {
                if ($playing) { $op = $session.TryPauseAsync() } else { $op = $session.TryPlayAsync() }
                $result = @{ ok = Wait-MistOperation $op ([bool]) }
            }
            'Seek' {
                $target = [long]($timeline.StartTime.Ticks + 10 * [long]$value)
                $result = @{ ok = Wait-MistOperation ($session.TryChangePlaybackPositionAsync($target)) ([bool]) }
            }
            default { throw 'Unknown media command' }
        }
        [Console]::WriteLine(($result | ConvertTo-Json -Compress))
    } catch { [Console]::WriteLine('{}') }
}
