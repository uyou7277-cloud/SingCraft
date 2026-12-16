$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)

Add-Type -AssemblyName System.Runtime.WindowsRuntime
$managerType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType=WindowsRuntime]
$mediaType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType=WindowsRuntime]
$asTask = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
    $_.Name -eq 'AsTask' -and $_.IsGenericMethod -and $_.GetParameters().Length -eq 1 -and
        $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
} | Select-Object -First 1

function Receive-Operation($operation, [Type]$type) {
    $task = $asTask.MakeGenericMethod($type).Invoke($null, @($operation))
    if (!$task.Wait(3000)) { throw 'Windows media session request timed out.' }
    $task.Result
}

$manager = Receive-Operation ($managerType::RequestAsync()) $managerType
while ($true) {
    try {
        $selected = $null
        foreach ($session in $manager.GetSessions()) {
            if ($session.SourceAppUserModelId -notmatch '^(Spotify(\.exe)?|SpotifyAB\.SpotifyMusic_[^!]+!Spotify)$') {
                continue
            }
            $info = $session.GetPlaybackInfo()
            $state = $info.PlaybackStatus.ToString()
            if ($state -notin @('Playing', 'Paused')) { continue }
            $media = Receive-Operation ($session.TryGetMediaPropertiesAsync()) $mediaType
            if ([string]::IsNullOrWhiteSpace($media.Title) -or [string]::IsNullOrWhiteSpace($media.Artist)) { continue }

            $timeline = $session.GetTimelineProperties()
            $duration = ($timeline.EndTime - $timeline.StartTime).TotalMilliseconds
            $position = ($timeline.Position - $timeline.StartTime).TotalMilliseconds
            $age = ([DateTimeOffset]::UtcNow - $timeline.LastUpdatedTime).TotalMilliseconds
            $rate = if ($info.PlaybackRate -ne $null -and $info.PlaybackRate -gt 0) { $info.PlaybackRate } else { 1.0 }
            if ($duration -gt 0 -and $state -eq 'Playing' -and $timeline.LastUpdatedTime.Year -gt 1970) {
                $position += [Math]::Max(0, $age) * $rate
            }

            $selected = @{
                state = $state; title = $media.Title; artist = $media.Artist; album = $media.AlbumTitle
                duration = [long][Math]::Max(0, $duration)
                position = [long][Math]::Max(0, [Math]::Min($duration, $position)); rate = $rate
            }
            if ($state -eq 'Playing') { break }
        }
        if ($null -eq $selected) { $selected = @{state = 'Idle'} }
        [Console]::WriteLine(($selected | ConvertTo-Json -Compress))
    } catch {
        [Console]::WriteLine('{"state":"Error"}')
    }
    Start-Sleep -Milliseconds 500
}
