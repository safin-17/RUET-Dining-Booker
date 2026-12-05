$ErrorActionPreference = 'Stop'

$rawDir = 'D:\antigravityprojects\RUET-Dining-Booker\res\raw'
New-Item -ItemType Directory -Force $rawDir | Out-Null

$sampleRate = 22050

function Write-WavFile {
    param(
        [string]$Path,
        [double[]]$Samples,
        [int]$Rate = 22050
    )
    $numSamples = $Samples.Length
    $dataSize = $numSamples * 2
    $ms = New-Object System.IO.MemoryStream
    $bw = New-Object System.IO.BinaryWriter($ms)
    try {
        # RIFF header
        $bw.Write([Text.Encoding]::ASCII.GetBytes('RIFF'))
        $bw.Write([int](36 + $dataSize))
        $bw.Write([Text.Encoding]::ASCII.GetBytes('WAVE'))
        # fmt chunk
        $bw.Write([Text.Encoding]::ASCII.GetBytes('fmt '))
        $bw.Write([int]16)
        $bw.Write([int16]1) # PCM
        $bw.Write([int16]1) # Mono
        $bw.Write([int]$Rate)
        $bw.Write([int]($Rate * 2))
        $bw.Write([int16]2)
        $bw.Write([int16]16)
        # data chunk
        $bw.Write([Text.Encoding]::ASCII.GetBytes('data'))
        $bw.Write([int]$dataSize)

        for ($i = 0; $i -lt $numSamples; $i++) {
            $v = $Samples[$i]
            if ($v -gt 0.98) { $v = 0.98 }
            if ($v -lt -0.98) { $v = -0.98 }
            $bw.Write([int16][Math]::Round($v * 32767.0))
        }
        [IO.File]::WriteAllBytes($Path, $ms.ToArray())
    } finally {
        $bw.Dispose()
        $ms.Dispose()
    }
}

function Add-ToneNote {
    param(
        [double[]]$Buf,
        [double]$StartSec,
        [double]$DurSec,
        [double]$Freq,
        [double]$Amp,
        [double]$Decay,
        [double]$Harmonic2 = 0.25,
        [double]$Harmonic3 = 0.08
    )
    $startIdx = [int]($StartSec * $sampleRate)
    $lenIdx = [int]($DurSec * $sampleRate)
    $fadeIn = [int](0.012 * $sampleRate)
    for ($k = 0; $k -lt $lenIdx; $k++) {
        $idx = $startIdx + $k
        if ($idx -ge $Buf.Length) { break }
        $t = $k / [double]$sampleRate
        $env = [Math]::Exp(-$Decay * $t)
        if ($k -lt $fadeIn) {
            $env *= ($k / [double]$fadeIn)
        }
        $tail = $lenIdx - $k
        if ($tail -lt $fadeIn) {
            $env *= ($tail / [double]$fadeIn)
        }
        $sig = [Math]::Sin(2.0 * [Math]::PI * $Freq * $t)
        if ($Harmonic2 -gt 0) {
            $sig += $Harmonic2 * [Math]::Sin(2.0 * [Math]::PI * ($Freq * 2.0) * $t)
        }
        if ($Harmonic3 -gt 0) {
            $sig += $Harmonic3 * [Math]::Sin(2.0 * [Math]::PI * ($Freq * 3.0) * $t)
        }
        $Buf[$idx] += $Amp * $env * $sig
    }
}

# 1. Warm Chime (C5 - E5 - G5 - C6 ascending chime + gentle pause)
$chime = New-Object double[] ([int](2.4 * $sampleRate))
Add-ToneNote -Buf $chime -StartSec 0.05 -DurSec 0.85 -Freq 523.25 -Amp 0.38 -Decay 3.5 -Harmonic2 0.22 -Harmonic3 0.06
Add-ToneNote -Buf $chime -StartSec 0.22 -DurSec 0.85 -Freq 659.25 -Amp 0.36 -Decay 3.5 -Harmonic2 0.22 -Harmonic3 0.06
Add-ToneNote -Buf $chime -StartSec 0.39 -DurSec 0.85 -Freq 783.99 -Amp 0.36 -Decay 3.5 -Harmonic2 0.22 -Harmonic3 0.06
Add-ToneNote -Buf $chime -StartSec 0.56 -DurSec 1.15 -Freq 1046.50 -Amp 0.42 -Decay 2.8 -Harmonic2 0.18 -Harmonic3 0.05
Write-WavFile -Path (Join-Path $rawDir 'sound_chime.wav') -Samples $chime

# 2. Dining Bell (Bright double brass service bell "ding-ding ... ding-ding")
$bell = New-Object double[] ([int](2.3 * $sampleRate))
foreach ($t0 in @(0.05, 0.32, 0.95, 1.22)) {
    Add-ToneNote -Buf $bell -StartSec $t0 -DurSec 0.70 -Freq 1318.5 -Amp 0.42 -Decay 4.8 -Harmonic2 0.35 -Harmonic3 0.15
    Add-ToneNote -Buf $bell -StartSec $t0 -DurSec 0.50 -Freq 2093.0 -Amp 0.14 -Decay 7.5 -Harmonic2 0.0 -Harmonic3 0.0
}
Write-WavFile -Path (Join-Path $rawDir 'sound_dining_bell.wav') -Samples $bell

# 3. Morning Alarm (Rhythmic 4-beep smart alarm pulse)
$alarm = New-Object double[] ([int](2.2 * $sampleRate))
foreach ($t0 in @(0.05, 0.27, 0.49, 0.71)) {
    Add-ToneNote -Buf $alarm -StartSec $t0 -DurSec 0.14 -Freq 880.0 -Amp 0.48 -Decay 1.2 -Harmonic2 0.30 -Harmonic3 0.10
    Add-ToneNote -Buf $alarm -StartSec $t0 -DurSec 0.14 -Freq 1760.0 -Amp 0.18 -Decay 1.5 -Harmonic2 0.0 -Harmonic3 0.0
}
Write-WavFile -Path (Join-Path $rawDir 'sound_digital_alarm.wav') -Samples $alarm

# 4. Soft Marimba (Warm woody G4-B4-D5-G5-D5-B4 pattern)
$marimba = New-Object double[] ([int](2.5 * $sampleRate))
$notes = @(
    @{ t = 0.05; f = 392.00 },
    @{ t = 0.25; f = 493.88 },
    @{ t = 0.45; f = 587.33 },
    @{ t = 0.65; f = 783.99 },
    @{ t = 0.90; f = 587.33 },
    @{ t = 1.15; f = 493.88 }
)
foreach ($n in $notes) {
    Add-ToneNote -Buf $marimba -StartSec $n.t -DurSec 0.55 -Freq $n.f -Amp 0.48 -Decay 6.5 -Harmonic2 0.12 -Harmonic3 0.03
}
Write-WavFile -Path (Join-Path $rawDir 'sound_marimba.wav') -Samples $marimba

Write-Output 'Generated built-in WAV sounds:'
Get-ChildItem $rawDir -Filter '*.wav' | Select-Object FullName, Length
