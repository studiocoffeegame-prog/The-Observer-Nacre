[Console]::Error.WriteLine("[Observer] MIRROR V342")

# Windows PowerShell 5.1
# The Observer - Local mirror

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$selection = [Console]::ReadLine()
$index = 0

if ($selection -ne 'list') {
    $index = [int]$selection
}

if ($index -lt 0 -or $index -gt 7) {
    exit 2
}

Add-Type -AssemblyName System.Runtime.WindowsRuntime

$null = [Windows.Media.Capture.MediaCapture,Windows.Media.Capture,ContentType=WindowsRuntime]
$null = [Windows.Media.Capture.Frames.MediaFrameSourceGroup,Windows.Media.Capture,ContentType=WindowsRuntime]
$null = [Windows.Media.Capture.Frames.MediaFrameReader,Windows.Media.Capture,ContentType=WindowsRuntime]
$null = [Windows.Media.Capture.MediaCaptureInitializationSettings,Windows.Media.Capture,ContentType=WindowsRuntime]
$null = [Windows.Graphics.Imaging.SoftwareBitmap,Windows.Graphics.Imaging,ContentType=WindowsRuntime]
$null = [Windows.Foundation.IAsyncAction,Windows.Foundation,ContentType=WindowsRuntime]

$groupListType = [System.Collections.Generic.IReadOnlyList`1].MakeGenericType(
    [Windows.Media.Capture.Frames.MediaFrameSourceGroup]
)

$asTask = [System.WindowsRuntimeSystemExtensions].GetMethods() |
    Where-Object {
        $_.Name -eq 'AsTask' -and
        $_.IsGenericMethodDefinition -and
        $_.GetGenericArguments().Length -eq 1 -and
        $_.GetParameters().Length -eq 1 -and
        $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
    } |
    Select-Object -First 1

$asAction = [System.WindowsRuntimeSystemExtensions].GetMethods() |
    Where-Object {
        $_.Name -eq 'AsTask' -and
        -not $_.IsGenericMethod -and
        $_.GetParameters().Length -eq 1 -and
        $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncAction'
    } |
    Select-Object -First 1

function Wait-Checked($task, [string]$stage) {
    try {
        if (-not $task.Wait(5000)) {
            throw "Timeout: $stage"
        }
    } catch {
        [Console]::Error.WriteLine("[Observer] Failed: $stage")

        $err = $_.Exception

        while ($null -ne $err) {
            [Console]::Error.WriteLine(
                ('{0}: {1} (HRESULT 0x{2:X8})' -f
                    $err.GetType().FullName,
                    $err.Message,
                    $err.HResult)
            )

            $err = $err.InnerException
        }

        throw
    }
}

function Await-Result($operation, [Type]$kind, [string]$stage) {
    $task = $asTask.MakeGenericMethod($kind).Invoke(
        $null,
        (,[object]$operation)
    )

    Wait-Checked $task $stage

    return ,$task.Result
}

function Await-Action($operation, [string]$stage) {
    $task = $asAction.Invoke(
        $null,
        (,[object]$operation)
    )

    Wait-Checked $task $stage
}

$groups = Await-Result `
    ([Windows.Media.Capture.Frames.MediaFrameSourceGroup]::FindAllAsync()) `
    $groupListType `
    'FindAllAsync'

$candidates = @()

foreach ($group in $groups) {
    foreach ($info in $group.SourceInfos) {
        if (
            $info.SourceKind.ToString() -eq 'Color' -and
            $info.MediaStreamType.ToString() -in @(
                'VideoPreview',
                'VideoRecord'
            )
        ) {
            $candidates += [PSCustomObject]@{
                Group = $group
                Id = $info.Id
            }

            break
        }
    }
}

if ($selection -eq 'list') {
    [Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)

    foreach ($candidate in $candidates) {
        [Console]::WriteLine($candidate.Group.DisplayName)
    }

    exit 0
}

if ($index -ge $candidates.Length) {
    exit 3
}

# Pixel conversion helper

if (-not ('NacrePixels' -as [type])) {
    Add-Type -TypeDefinition @'
public static class NacrePixels {
    public static void Resize(
        byte[] source,
        int w,
        int h,
        byte[] destination
    ) {
        for (int y = 0; y < 192; y++) {
            int row = y * h / 192 * w;

            for (int x = 0; x < 256; x++) {
                int src = (row + x * w / 256) * 4;
                int dst = (y * 256 + x) * 4;

                destination[dst] = source[src];
                destination[dst + 1] = source[src + 1];
                destination[dst + 2] = source[src + 2];
                destination[dst + 3] = 255;
            }
        }
    }
}
'@
}

$cap = [Windows.Media.Capture.MediaCapture]::new()
$reader = $null
$started = $false

try {
    $settings = [Windows.Media.Capture.MediaCaptureInitializationSettings]::new()

    $settings.SourceGroup = $candidates[$index].Group
    $settings.StreamingCaptureMode = 'Video'
    $settings.MemoryPreference = 'Cpu'
    $settings.SharingMode = 'SharedReadOnly'

    Await-Action ($cap.InitializeAsync($settings)) 'InitializeAsync'

    # Corrected WinRT source selection

    $source = $null
    $expectedId = [string]$candidates[$index].Id

    [Console]::Error.WriteLine(
        "[Observer] Expected source: " + $expectedId
    )

    foreach ($entry in $cap.FrameSources) {
        [Console]::Error.WriteLine(
            "[Observer] Available source: " + $entry.Key
        )

        if ([string]$entry.Key -eq $expectedId) {
            $source = $entry.Value
            break
        }
    }

    if ($null -eq $source) {
        throw 'Color frame source unavailable'
    }

    [Console]::Error.WriteLine('[Observer] Source selected')

    # Native video format

    $kind = [Windows.Media.Capture.Frames.MediaFrameReader]

    $reader = Await-Result `
        ($cap.CreateFrameReaderAsync($source)) `
        $kind `
        'CreateFrameReaderAsync(native)'

    $startStatus = Await-Result `
        ($reader.StartAsync()) `
        ([Windows.Media.Capture.Frames.MediaFrameReaderStartStatus,Windows.Media.Capture,ContentType=WindowsRuntime]) `
        'StartAsync'

    if ($startStatus.ToString() -ne 'Success') {
        throw "Reader start failed: $startStatus"
    }

    $started = $true

    [Console]::Error.WriteLine('[Observer] Local camera active')

    $bytes = [byte[]]::new(256 * 192 * 4)
    $native = $null
    $nativeBuffer = $null

    $out = [Console]::OpenStandardOutput()

    $header = [Text.Encoding]::ASCII.GetBytes('NSM1')

    $out.Write($header, 0, 4)
    $out.Flush()

    $time = [Diagnostics.Stopwatch]::StartNew()

    while ($time.Elapsed.TotalSeconds -lt 30) {

        $frame = $reader.TryAcquireLatestFrame()

        if ($null -ne $frame) {

            $bitmap = $null
            $converted = $null

            try {
                $bitmap = $frame.VideoMediaFrame.SoftwareBitmap

                if ($null -ne $bitmap) {

                    $view = $bitmap

                    if ($view.BitmapPixelFormat.ToString() -ne 'Bgra8') {

                        $converted = [Windows.Graphics.Imaging.SoftwareBitmap]::Convert(
                            $bitmap,
                            [Windows.Graphics.Imaging.BitmapPixelFormat,Windows.Graphics.Imaging,ContentType=WindowsRuntime]::Bgra8
                        )

                        $view = $converted
                    }

                    $w = $view.PixelWidth
                    $h = $view.PixelHeight

                    if (
                        $w -lt 1 -or
                        $h -lt 1 -or
                        ([long]$w * $h) -gt 16777216
                    ) {
                        throw 'Frame dimensions invalid'
                    }

                    $length = $w * $h * 4

                    if (
                        $null -eq $native -or
                        $native.Length -ne $length
                    ) {
                        $native = [byte[]]::new($length)

                        $nativeBuffer = [System.Runtime.InteropServices.WindowsRuntime.WindowsRuntimeBufferExtensions]::AsBuffer(
                            $native
                        )
                    }

                    $view.CopyToBuffer($nativeBuffer)

                    [NacrePixels]::Resize(
                        $native,
                        $w,
                        $h,
                        $bytes
                    )

                    $out.Write(
                        $bytes,
                        0,
                        $bytes.Length
                    )

                    $out.Flush()
                }
            } finally {

                if ($null -ne $converted) {
                    $converted.Dispose()
                }

                if ($null -ne $bitmap) {
                    $bitmap.Dispose()
                }

                $frame.Dispose()
            }
        }

        Start-Sleep -Milliseconds 100
    }

} finally {

    try {
        if ($null -ne $reader) {

            try {
                if ($started) {
                    Await-Action ($reader.StopAsync()) 'StopAsync'
                }
            } finally {
                $reader.Dispose()
            }
        }
    } finally {
        $cap.Dispose()

        [Console]::Error.WriteLine('[Observer] Local camera closed')
    }
}
