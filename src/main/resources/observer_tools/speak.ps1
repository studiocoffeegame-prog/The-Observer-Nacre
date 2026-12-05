$ErrorActionPreference = 'Stop'
[Console]::InputEncoding = [Text.UTF8Encoding]::new($false)
Add-Type -AssemblyName System.Speech
$speaker = [System.Speech.Synthesis.SpeechSynthesizer]::new()
$memory = [IO.MemoryStream]::new()
try {
    $speaker.Rate = -3
    $speaker.SetOutputToWaveStream($memory)
    $speaker.Speak([Console]::In.ReadToEnd())
    $speaker.SetOutputToNull()
    $bytes = $memory.ToArray()
    [Console]::OpenStandardOutput().Write($bytes, 0, $bytes.Length)
} finally { $speaker.Dispose(); $memory.Dispose() }
