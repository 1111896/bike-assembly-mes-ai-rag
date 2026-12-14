param([switch]$Force)

$repoRoot = Resolve-Path (Join-Path $PSScriptRoot '..')
$modelRoot = Join-Path $repoRoot 'models/face'
New-Item -ItemType Directory -Path $modelRoot -Force | Out-Null

$models = @(
    [PSCustomObject]@{
        Name = 'face_detection_yunet_2023mar.onnx'
        Url = 'https://media.githubusercontent.com/media/opencv/opencv_zoo/main/models/face_detection_yunet/face_detection_yunet_2023mar.onnx'
        MinimumBytes = 100000
        SHA256 = '8F2383E4DD3CFBB4553EA8718107FC0423210DC964F9F4280604804ED2552FA4'
    },
    [PSCustomObject]@{
        Name = 'face_recognition_sface_2021dec.onnx'
        Url = 'https://media.githubusercontent.com/media/opencv/opencv_zoo/main/models/face_recognition_sface/face_recognition_sface_2021dec.onnx'
        MinimumBytes = 30000000
        SHA256 = '0BA9FBFA01B5270C96627C4EF784DA859931E02F04419C829E83484087C34E79'
    },
    [PSCustomObject]@{
        Name = 'minifasnet_v2.onnx'
        Url = 'https://github.com/yakhyo/face-anti-spoofing/releases/download/weights/MiniFASNetV2.onnx'
        MinimumBytes = 100000
        SHA256 = 'B32929ADC2D9C34B9486F8C4C7BC97C1B69BC0EA9BEFEFC380E4FAAE4E463907'
    }
)

foreach ($model in $models) {
    $destination = Join-Path $modelRoot $model.Name
    $temporary = "$destination.download"
    if ((Test-Path $destination) -and -not $Force) {
        $existingHash = (Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash
        if ($existingHash -ne $model.SHA256) {
            throw "Existing model checksum does not match: $($model.Name). Re-download with -Force."
        }
        Write-Output "Keeping existing model: $($model.Name)"
        continue
    }

    try {
        Invoke-WebRequest -Uri $model.Url -OutFile $temporary -MaximumRedirection 10 -TimeoutSec 300
        $download = Get-Item -LiteralPath $temporary
        if ($download.Length -lt $model.MinimumBytes) {
            throw "Downloaded model is incomplete: $($model.Name)"
        }
        $downloadHash = (Get-FileHash -LiteralPath $temporary -Algorithm SHA256).Hash
        if ($downloadHash -ne $model.SHA256) {
            throw "Downloaded model checksum does not match: $($model.Name)"
        }
        Move-Item -LiteralPath $temporary -Destination $destination -Force
        Write-Output ("Downloaded {0} ({1:N1} MB)" -f $model.Name, ($download.Length / 1MB))
    }
    finally {
        Remove-Item -LiteralPath $temporary -Force -ErrorAction SilentlyContinue
    }
}
