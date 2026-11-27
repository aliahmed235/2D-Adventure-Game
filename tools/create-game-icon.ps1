$ErrorActionPreference = 'Stop'
$projectDir = Split-Path $PSScriptRoot -Parent
$sourcePath = Join-Path $projectDir 'res/Player/boy_down_1.png'
$iconDirectory = Join-Path $projectDir 'res/icons'
$sizes = @(16, 24, 32, 48, 64, 128, 256)

# Preserve the original player pixels and transparency; only the canvas size changes.
Add-Type -AssemblyName System.Drawing
New-Item -ItemType Directory -Path $iconDirectory -Force | Out-Null
$source = [Drawing.Bitmap]::FromFile($sourcePath)
$frames = [Collections.Generic.List[object]]::new()
try {
    foreach ($size in $sizes) {
        $bitmap = [Drawing.Bitmap]::new($size, $size, [Drawing.Imaging.PixelFormat]::Format32bppArgb)
        $graphics = [Drawing.Graphics]::FromImage($bitmap)
        $stream = [IO.MemoryStream]::new()
        try {
            $graphics.Clear([Drawing.Color]::Transparent)
            $graphics.CompositingMode = [Drawing.Drawing2D.CompositingMode]::SourceCopy
            $graphics.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
            $graphics.PixelOffsetMode = [Drawing.Drawing2D.PixelOffsetMode]::Half
            $scale = [Math]::Min($size / [double]$source.Width, $size / [double]$source.Height)
            $width = [Math]::Max(1, [int][Math]::Round($source.Width * $scale))
            $height = [Math]::Max(1, [int][Math]::Round($source.Height * $scale))
            $left = [int][Math]::Floor(($size - $width) / 2.0)
            $top = [int][Math]::Floor(($size - $height) / 2.0)
            $destination = [Drawing.Rectangle]::new($left, $top, $width, $height)
            $graphics.DrawImage($source, $destination, 0, 0, $source.Width, $source.Height, [Drawing.GraphicsUnit]::Pixel)
            $bitmap.Save($stream, [Drawing.Imaging.ImageFormat]::Png)
            $bytes = $stream.ToArray()
            $frames.Add([PSCustomObject]@{ Size = $size; Bytes = $bytes })
            if ($size -eq 256) {
                [IO.File]::WriteAllBytes((Join-Path $iconDirectory 'game-icon.png'), $bytes)
            }
        } finally {
            $stream.Dispose()
            $graphics.Dispose()
            $bitmap.Dispose()
        }
    }
} finally { $source.Dispose() }

# Windows 10/11 ICO files accept lossless PNG frames, including the 256px frame.
$iconStream = [IO.File]::Create((Join-Path $iconDirectory 'game-icon.ico'))
$writer = [IO.BinaryWriter]::new($iconStream)
try {
    $writer.Write([UInt16]0)
    $writer.Write([UInt16]1)
    $writer.Write([UInt16]$frames.Count)
    $offset = 6 + 16 * $frames.Count
    foreach ($frame in $frames) {
        $dimension = if ($frame.Size -eq 256) { 0 } else { $frame.Size }
        $writer.Write([byte]$dimension)
        $writer.Write([byte]$dimension)
        $writer.Write([byte]0)
        $writer.Write([byte]0)
        $writer.Write([UInt16]1)
        $writer.Write([UInt16]32)
        $writer.Write([UInt32]$frame.Bytes.Length)
        $writer.Write([UInt32]$offset)
        $offset += $frame.Bytes.Length
    }
    foreach ($frame in $frames) { $writer.Write([byte[]]$frame.Bytes) }
} finally {
    $writer.Dispose()
    $iconStream.Dispose()
}
Write-Output ('Created player icons in ' + $iconDirectory)
