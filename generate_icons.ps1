$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$projectDir = 'D:\antigravityprojects\RUET-Dining-Booker'
$buildDir = Join-Path $projectDir 'build'
New-Item -ItemType Directory -Force $buildDir | Out-Null

function New-RoundedRectPath {
    param([float]$x, [float]$y, [float]$w, [float]$h, [float]$r)
    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $r * 2.0
    $path.AddArc($x, $y, $d, $d, 180, 90)
    $path.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
    $path.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
    $path.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
    $path.CloseFigure()
    return $path
}

function Draw-IconBackground {
    param([System.Drawing.Graphics]$g, [int]$s)

    $rect = New-Object System.Drawing.RectangleF(0, 0, $s, $s)
    $c1 = [System.Drawing.ColorTranslator]::FromHtml('#0F172A')
    $c2 = [System.Drawing.ColorTranslator]::FromHtml('#312E81')
    $c3 = [System.Drawing.ColorTranslator]::FromHtml('#4338CA')

    $grad = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        (New-Object System.Drawing.PointF(0, 0)),
        (New-Object System.Drawing.PointF($s, $s)),
        $c1, $c3
    )
    $blend = New-Object System.Drawing.Drawing2D.ColorBlend(3)
    $blend.Colors = @($c1, $c2, $c3)
    $blend.Positions = @(0.0, 0.55, 1.0)
    $grad.InterpolationColors = $blend
    $g.FillRectangle($grad, $rect)
    $grad.Dispose()

    # Soft centered radial indigo glow
    $glowPath = New-Object System.Drawing.Drawing2D.GraphicsPath
    $glowR = $s * 0.45
    $glowPath.AddEllipse([float]($s * 0.5 - $glowR), [float]($s * 0.5 - $glowR), [float]($glowR * 2), [float]($glowR * 2))
    $pgb = New-Object System.Drawing.Drawing2D.PathGradientBrush($glowPath)
    $pgb.CenterColor = [System.Drawing.Color]::FromArgb(115, 99, 102, 241)
    $pgb.SurroundColors = @([System.Drawing.Color]::FromArgb(0, 49, 46, 129))
    $g.FillPath($pgb, $glowPath)
    $pgb.Dispose()
    $glowPath.Dispose()
}

function Draw-IconForeground {
    param([System.Drawing.Graphics]$g, [int]$s)

    $cx = $s * 0.50
    $cy = $s * 0.51

    # 1. Precision Engineering Gear Halo (12 teeth, safely inside adaptive safe zone)
    $outerR = $s * 0.285
    $innerR = $s * 0.240
    $holeR  = $s * 0.185

    $gearPath = New-Object System.Drawing.Drawing2D.GraphicsPath
    $teeth = 12
    $step = (2.0 * [Math]::PI) / $teeth
    $pts = New-Object System.Collections.Generic.List[System.Drawing.PointF]
    for ($i = 0; $i -lt $teeth; $i++) {
        $base = $i * $step - ([Math]::PI / 2.0)
        $a1 = $base - $step * 0.20
        $a2 = $base - $step * 0.12
        $a3 = $base + $step * 0.12
        $a4 = $base + $step * 0.20
        $a5 = $base + $step * 0.50
        $pts.Add((New-Object System.Drawing.PointF([float]($cx + $innerR * [Math]::Cos($a1)), [float]($cy + $innerR * [Math]::Sin($a1)))))
        $pts.Add((New-Object System.Drawing.PointF([float]($cx + $outerR * [Math]::Cos($a2)), [float]($cy + $outerR * [Math]::Sin($a2)))))
        $pts.Add((New-Object System.Drawing.PointF([float]($cx + $outerR * [Math]::Cos($a3)), [float]($cy + $outerR * [Math]::Sin($a3)))))
        $pts.Add((New-Object System.Drawing.PointF([float]($cx + $innerR * [Math]::Cos($a4)), [float]($cy + $innerR * [Math]::Sin($a4)))))
        $pts.Add((New-Object System.Drawing.PointF([float]($cx + $innerR * [Math]::Cos($a5)), [float]($cy + $innerR * [Math]::Sin($a5)))))
    }
    $gearPath.AddPolygon($pts.ToArray())
    $gearPath.AddEllipse([float]($cx - $holeR), [float]($cy - $holeR), [float]($holeR * 2), [float]($holeR * 2))

    # Gear drop shadow
    $shadowMatrix = New-Object System.Drawing.Drawing2D.Matrix
    $shadowMatrix.Translate(0, [float]($s * 0.015))
    $gearShadow = $gearPath.Clone()
    $gearShadow.Transform($shadowMatrix)
    $sbShadow = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(100, 15, 23, 42))
    $g.FillPath($sbShadow, $gearShadow)
    $sbShadow.Dispose()
    $gearShadow.Dispose()
    $shadowMatrix.Dispose()

    $gearGrad = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        (New-Object System.Drawing.PointF([float]($cx - $outerR), [float]($cy - $outerR))),
        (New-Object System.Drawing.PointF([float]($cx + $outerR), [float]($cy + $outerR))),
        [System.Drawing.ColorTranslator]::FromHtml('#A5B4FC'),
        [System.Drawing.ColorTranslator]::FromHtml('#4F46E5')
    )
    $g.FillPath($gearGrad, $gearPath)
    $gearGrad.Dispose()

    $gearStroke = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(130, 224, 231, 255), [float]($s * 0.005))
    $g.DrawPath($gearStroke, $gearPath)
    $gearStroke.Dispose()
    $gearPath.Dispose()

    # Dark inner backdrop disc behind cloche
    $discR = $s * 0.195
    $discBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(225, 15, 23, 42))
    $g.FillEllipse($discBrush, [float]($cx - $discR), [float]($cy - $discR), [float]($discR * 2), [float]($discR * 2))
    $discBrush.Dispose()

    # 2. Gentle Steam Curves above dome
    $steamPen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(150, 254, 243, 199), [float]($s * 0.009))
    $steamPen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $steamPen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round
    foreach ($sxOff in @(-0.045, 0.045)) {
        $sx = $cx + $s * $sxOff
        $sy = $cy - $s * 0.145
        $sp = New-Object System.Drawing.Drawing2D.GraphicsPath
        $sp.AddBezier(
            [float]$sx, [float]$sy,
            [float]($sx - $s * 0.018), [float]($sy - $s * 0.024),
            [float]($sx + $s * 0.018), [float]($sy - $s * 0.042),
            [float]$sx, [float]($sy - $s * 0.062)
        )
        $g.DrawPath($steamPen, $sp)
        $sp.Dispose()
    }
    $steamPen.Dispose()

    # 3. Golden-White Dining Cloche (Serving Dome) & Platter
    $domeW = $s * 0.285
    $domeH = $s * 0.255
    $domeLeft = $cx - $domeW / 2.0
    $domeBaseY = $cy + $s * 0.072

    # Dome knob
    $knobR = $s * 0.022
    $knobGrad = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        (New-Object System.Drawing.PointF([float]($cx - $knobR), [float]($domeBaseY - $domeH * 0.5 - $knobR * 2.2))),
        (New-Object System.Drawing.PointF([float]($cx + $knobR), [float]($domeBaseY - $domeH * 0.5))),
        [System.Drawing.ColorTranslator]::FromHtml('#FFFBEB'),
        [System.Drawing.ColorTranslator]::FromHtml('#D97706')
    )
    $g.FillEllipse($knobGrad, [float]($cx - $knobR), [float]($domeBaseY - $domeH * 0.5 - $knobR * 1.85), [float]($knobR * 2), [float]($knobR * 2))
    $knobGrad.Dispose()

    # Dome body (upper semicircle)
    $domePath = New-Object System.Drawing.Drawing2D.GraphicsPath
    $domePath.AddArc([float]$domeLeft, [float]($domeBaseY - $domeH / 2.0), [float]$domeW, [float]$domeH, 180, 180)
    $domePath.CloseFigure()

    $domeGrad = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        (New-Object System.Drawing.PointF([float]$domeLeft, [float]($domeBaseY - $domeH / 2.0))),
        (New-Object System.Drawing.PointF([float]($domeLeft + $domeW), [float]$domeBaseY)),
        [System.Drawing.ColorTranslator]::FromHtml('#FFFBEB'),
        [System.Drawing.ColorTranslator]::FromHtml('#F59E0B')
    )
    $dBlend = New-Object System.Drawing.Drawing2D.ColorBlend(3)
    $dBlend.Colors = @(
        [System.Drawing.ColorTranslator]::FromHtml('#FFFBEB'),
        [System.Drawing.ColorTranslator]::FromHtml('#FDE68A'),
        [System.Drawing.ColorTranslator]::FromHtml('#F59E0B')
    )
    $dBlend.Positions = @(0.0, 0.45, 1.0)
    $domeGrad.InterpolationColors = $dBlend
    $g.FillPath($domeGrad, $domePath)
    $domeGrad.Dispose()
    $domePath.Dispose()

    # Glossy highlight arc on left of dome
    $glossPen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(180, 255, 255, 255), [float]($s * 0.011))
    $glossPen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $glossPen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round
    $g.DrawArc($glossPen, [float]($domeLeft + $s * 0.022), [float]($domeBaseY - $domeH / 2.0 + $s * 0.020), [float]($domeW - $s * 0.044), [float]($domeH - $s * 0.040), 195, 58)
    $glossPen.Dispose()

    # Platter bar below dome
    $platW = $s * 0.330
    $platH = $s * 0.026
    $platPath = New-RoundedRectPath -x ($cx - $platW / 2.0) -y ($domeBaseY + $s * 0.012) -w $platW -h $platH -r ($platH / 2.0)
    $platGrad = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        (New-Object System.Drawing.PointF([float]($cx - $platW / 2.0), [float]$domeBaseY)),
        (New-Object System.Drawing.PointF([float]($cx + $platW / 2.0), [float]($domeBaseY + $platH))),
        [System.Drawing.ColorTranslator]::FromHtml('#FEF3C7'),
        [System.Drawing.ColorTranslator]::FromHtml('#D97706')
    )
    $g.FillPath($platGrad, $platPath)
    $platGrad.Dispose()
    $platPath.Dispose()

    # 4. Crisp Deep-Indigo Fork & Spoon Silhouette centered on the Cloche
    $utensilColor = [System.Drawing.ColorTranslator]::FromHtml('#1E1B4B')
    $utensilBrush = New-Object System.Drawing.SolidBrush($utensilColor)
    $utensilPen = New-Object System.Drawing.Pen($utensilColor, [float]($s * 0.011))
    $utensilPen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $utensilPen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round

    $uTop = $domeBaseY - $s * 0.095
    $uBot = $domeBaseY - $s * 0.014

    # Fork (left)
    $fx = $cx - $s * 0.036
    $g.DrawLine($utensilPen, [float]$fx, [float]($uTop + $s * 0.028), [float]$fx, [float]$uBot)
    $tinePen = New-Object System.Drawing.Pen($utensilColor, [float]($s * 0.0065))
    $tinePen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $tinePen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round
    foreach ($tx in @(-0.012, 0.0, 0.012)) {
        $g.DrawLine($tinePen, [float]($fx + $s * $tx), [float]$uTop, [float]($fx + $s * $tx), [float]($uTop + $s * 0.025))
    }
    $g.DrawLine($tinePen, [float]($fx - $s * 0.012), [float]($uTop + $s * 0.026), [float]($fx + $s * 0.012), [float]($uTop + $s * 0.026))
    $tinePen.Dispose()

    # Spoon (right)
    $spx = $cx + $s * 0.036
    $g.DrawLine($utensilPen, [float]$spx, [float]($uTop + $s * 0.032), [float]$spx, [float]$uBot)
    $g.FillEllipse($utensilBrush, [float]($spx - $s * 0.016), [float]($uTop - $s * 0.002), [float]($s * 0.032), [float]($s * 0.040))

    $utensilPen.Dispose()
    $utensilBrush.Dispose()

    # 5. Emerald Auto-Book Checkmark Badge (Top-Right)
    $bx = $cx + $s * 0.175
    $by = $cy - $s * 0.175
    $bR = $s * 0.072
    $cutR = $s * 0.088

    # Cutout separator ring
    $cutBrush = New-Object System.Drawing.SolidBrush([System.Drawing.ColorTranslator]::FromHtml('#0F172A'))
    $g.FillEllipse($cutBrush, [float]($bx - $cutR), [float]($by - $cutR), [float]($cutR * 2), [float]($cutR * 2))
    $cutBrush.Dispose()

    $badgeGrad = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        (New-Object System.Drawing.PointF([float]($bx - $bR), [float]($by - $bR))),
        (New-Object System.Drawing.PointF([float]($bx + $bR), [float]($by + $bR))),
        [System.Drawing.ColorTranslator]::FromHtml('#34D399'),
        [System.Drawing.ColorTranslator]::FromHtml('#059669')
    )
    $g.FillEllipse($badgeGrad, [float]($bx - $bR), [float]($by - $bR), [float]($bR * 2), [float]($bR * 2))
    $badgeGrad.Dispose()

    $chkPen = New-Object System.Drawing.Pen([System.Drawing.Color]::White, [float]($s * 0.019))
    $chkPen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $chkPen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round
    $chkPen.LineJoin = [System.Drawing.Drawing2D.LineJoin]::Round
    $chkPts = @(
        (New-Object System.Drawing.PointF([float]($bx - $bR * 0.42), [float]($by + $bR * 0.04))),
        (New-Object System.Drawing.PointF([float]($bx - $bR * 0.08), [float]($by + $bR * 0.38))),
        (New-Object System.Drawing.PointF([float]($bx + $bR * 0.46), [float]($by - $bR * 0.30)))
    )
    $g.DrawLines($chkPen, $chkPts)
    $chkPen.Dispose()

    # 6. Subtle 4-point Golden Sparkle (Top-Left)
    $kx = $cx - $s * 0.195
    $ky = $cy - $s * 0.190
    $kr = $s * 0.026
    $ki = $s * 0.007
    $sparkPath = New-Object System.Drawing.Drawing2D.GraphicsPath
    $sparkPts = @(
        (New-Object System.Drawing.PointF([float]$kx, [float]($ky - $kr))),
        (New-Object System.Drawing.PointF([float]($kx + $ki), [float]($ky - $ki))),
        (New-Object System.Drawing.PointF([float]($kx + $kr), [float]$ky)),
        (New-Object System.Drawing.PointF([float]($kx + $ki), [float]($ky + $ki))),
        (New-Object System.Drawing.PointF([float]$kx, [float]($ky + $kr))),
        (New-Object System.Drawing.PointF([float]($kx - $ki), [float]($ky + $ki))),
        (New-Object System.Drawing.PointF([float]($kx - $kr), [float]$ky)),
        (New-Object System.Drawing.PointF([float]($kx - $ki), [float]($ky - $ki)))
    )
    $sparkPath.AddPolygon($sparkPts)
    $sparkBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(230, 253, 224, 71))
    $g.FillPath($sparkBrush, $sparkPath)
    $sparkBrush.Dispose()
    $sparkPath.Dispose()
}

function Set-HighQualityGraphics {
    param([System.Drawing.Graphics]$g)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
}

function Save-ResizedBitmap {
    param([System.Drawing.Image]$src, [int]$targetSize, [string]$outPath)
    $dir = Split-Path $outPath -Parent
    New-Item -ItemType Directory -Force $dir | Out-Null
    $bmp = New-Object System.Drawing.Bitmap($targetSize, $targetSize, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    try {
        Set-HighQualityGraphics $g
        $g.Clear([System.Drawing.Color]::Transparent)
        $g.DrawImage($src, 0, 0, $targetSize, $targetSize)
        $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    } finally {
        $g.Dispose()
        $bmp.Dispose()
    }
}

# Render 1024x1024 combined master preview
$masterSize = 1024
$masterBmp = New-Object System.Drawing.Bitmap($masterSize, $masterSize, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$mg = [System.Drawing.Graphics]::FromImage($masterBmp)
try {
    Set-HighQualityGraphics $mg
    Draw-IconBackground -g $mg -s $masterSize
    Draw-IconForeground -g $mg -s $masterSize
    $previewPath = Join-Path $buildDir 'creative_icon.png'
    $masterBmp.Save($previewPath, [System.Drawing.Imaging.ImageFormat]::Png)

    # Export legacy mipmaps from combined master
    $mipmaps = @{
        'mipmap-mdpi'    = 48
        'mipmap-hdpi'    = 72
        'mipmap-xhdpi'   = 96
        'mipmap-xxhdpi'  = 144
        'mipmap-xxxhdpi' = 192
    }
    foreach ($entry in $mipmaps.GetEnumerator()) {
        $outPath = Join-Path $projectDir "res\$($entry.Key)\ic_launcher.png"
        Save-ResizedBitmap -src $masterBmp -targetSize $entry.Value -outPath $outPath
    }
} finally {
    $mg.Dispose()
    $masterBmp.Dispose()
}

# Export 432x432 Adaptive Background Layer
$bgBmp = New-Object System.Drawing.Bitmap(432, 432, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$bgg = [System.Drawing.Graphics]::FromImage($bgBmp)
try {
    Set-HighQualityGraphics $bgg
    Draw-IconBackground -g $bgg -s 432
    $bgOut = Join-Path $projectDir 'res\drawable-nodpi\ic_launcher_background.png'
    New-Item -ItemType Directory -Force (Split-Path $bgOut -Parent) | Out-Null
    $bgBmp.Save($bgOut, [System.Drawing.Imaging.ImageFormat]::Png)
} finally {
    $bgg.Dispose()
    $bgBmp.Dispose()
}

# Export 432x432 Adaptive Foreground Layer (transparent background)
$fgBmp = New-Object System.Drawing.Bitmap(432, 432, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$fgg = [System.Drawing.Graphics]::FromImage($fgBmp)
try {
    Set-HighQualityGraphics $fgg
    $fgg.Clear([System.Drawing.Color]::Transparent)
    Draw-IconForeground -g $fgg -s 432
    $fgOut = Join-Path $projectDir 'res\drawable-nodpi\ic_launcher_foreground.png'
    New-Item -ItemType Directory -Force (Split-Path $fgOut -Parent) | Out-Null
    $fgBmp.Save($fgOut, [System.Drawing.Imaging.ImageFormat]::Png)
} finally {
    $fgg.Dispose()
    $fgBmp.Dispose()
}

Write-Output 'Creative layered icons generated successfully.'
Get-ChildItem (Join-Path $projectDir 'res') -Recurse -Filter '*.png' | Select-Object FullName, Length
Get-Item (Join-Path $buildDir 'creative_icon.png') | Select-Object FullName, Length
