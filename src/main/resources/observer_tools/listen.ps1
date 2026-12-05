$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)
Add-Type -AssemblyName System.Speech
$recognizer = [System.Speech.Recognition.SpeechRecognitionEngine]::new()
try {
    $recognizer.LoadGrammar([System.Speech.Recognition.DictationGrammar]::new())
    $samples = [IO.MemoryStream]::new()
    [Console]::OpenStandardInput().CopyTo($samples)
    $samples.Position = 0
    $format = [System.Speech.AudioFormat.SpeechAudioFormatInfo]::new(16000, [System.Speech.AudioFormat.AudioBitsPerSample]::Sixteen, [System.Speech.AudioFormat.AudioChannel]::Mono)
    $recognizer.SetInputToAudioStream($samples, $format)
    $recognizer.InitialSilenceTimeout = [TimeSpan]::FromSeconds(5)
    $result = $recognizer.Recognize([TimeSpan]::FromSeconds(8))
    if ($null -ne $result -and $result.Confidence -ge 0.45) {
        [Console]::Write($result.Text)
    }
} finally { $recognizer.Dispose() }
