# Windows PowerShell 5: .\build.ps1 -Topic compose_home [-Install]
param(
    [string]$Task = 'clean assembleRelease',
    [ValidatePattern('^[a-zA-Z0-9][a-zA-Z0-9_-]*$')][string]$Topic,
    [switch]$Install
)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$project = Split-Path $root -Parent
$tasks = @($Task.Trim() -split '\s+')
$release = @($tasks | Where-Object { $_ -in 'assembleRelease', ':app:assembleRelease', 'app:assembleRelease' }).Count -gt 0
if ($release -and !$Topic) { throw '归档 release 必须指定 -Topic。' }
if ($Install -and !$release) { throw '-Install 仅用于 assembleRelease。' }
if ($tasks -notmatch '^[:\w-]+$' -or $tasks -match '^-') { throw '-Task 只接受 Gradle 任务名。' }

$env:JAVA_HOME = 'D:\Visual Studio\shared\Android\openjdk\jdk-17.0.14'
$env:ANDROID_HOME = 'D:\AndroidSDK'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
& 'F:\ykf\this_1\.gradle-dist\gradle-8.13\bin\gradle.bat' -p $root @tasks --console=plain
if ($LASTEXITCODE -ne 0) { throw "Gradle 构建失败：$LASTEXITCODE" }
if (!$release) { return }

$output = Join-Path $root 'app\build\outputs\apk\release'
$metadata = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $output 'output-metadata.json') | ConvertFrom-Json
if ($metadata.applicationId -ne 'com.ShiWen' -or $metadata.variantName -ne 'release' -or @($metadata.elements).Count -ne 1) { throw '不是预期的单 APK release。' }
$element = $metadata.elements[0]
if ($element.versionName -notmatch '-(v[0-9]+)$') { throw 'release versionName 缺少 -vNNN 后缀。' }
$version = $Matches[1]
if ($element.outputFile -ne [IO.Path]::GetFileName($element.outputFile) -or $element.outputFile -notlike '*.apk') { throw 'release 元数据中的 APK 文件名无效。' }
$apk = Join-Path $output $element.outputFile
$signature = & "$env:ANDROID_HOME\build-tools\36.1.0\apksigner.bat" verify --verbose --print-certs $apk
if ($LASTEXITCODE -ne 0 -or !($signature -match 'Verified using v1 scheme.*: true') -or !($signature -match 'Verified using v2 scheme.*: true') -or !($signature -match 'certificate SHA-256 digest: 7c3855e0a06e0dc6701a9fa72efb3692e48e05139fd91aad88ff1ee37a6279fa$')) { throw 'APK 签名或证书不符，未发包。' }
$apkHash = (Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash
$apkName = "诗文_$version.apk"
$deliveryDir = Join-Path $project '交付包'
$backupDir = Join-Path $project '备份'
[void][IO.Directory]::CreateDirectory($deliveryDir)
[void][IO.Directory]::CreateDirectory($backupDir)
$delivery = Join-Path $deliveryDir $apkName
$archive = Join-Path $backupDir "${version}_$Topic"
if (Get-ChildItem -LiteralPath $backupDir -Directory -Filter "${version}_*") { throw "$version 已归档；已有版本不会被覆盖。" }
if ((Test-Path -LiteralPath $delivery) -and (Get-FileHash -LiteralPath $delivery).Hash -ne $apkHash) { throw "同名交付 APK 内容不同：$delivery" }

$unique = [guid]::NewGuid().ToString('N')
$stage = Join-Path $backupDir ".stage-$unique"
$tempApk = Join-Path $deliveryDir ".stage-$unique.apk"
[void][IO.Directory]::CreateDirectory($stage)
try {
    foreach ($doc in 'README.md', '重写项目文档.MD') { [IO.File]::Copy((Join-Path $project $doc), (Join-Path $stage $doc)) }
    [IO.File]::Copy($apk, (Join-Path $stage $apkName))
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::Open((Join-Path $stage "${version}_source.zip"), 'Create')
    try {
        $files = @(foreach ($name in 'build.gradle.kts','settings.gradle.kts','gradle.properties','build.ps1','app\build.gradle.kts') { Get-Item -LiteralPath (Join-Path $root $name) })
        $files += @(Get-ChildItem -LiteralPath (Join-Path $root 'app\src') -File -Recurse -Force)
        foreach ($f in $files) {
            $entry = $f.FullName.Substring($root.TrimEnd('\').Length + 1).Replace('\','/')
            if ($entry -match '(?i)(^|/)(build|\.gradle|\.idea)/|\.(jks|keystore|pass|p12|pfx)$|(^|/)(local|key)\.properties$') { throw "不应归档的文件：$entry" }
            [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, $f.FullName, $entry, 'Optimal')
        }
    } finally { $zip.Dispose() }
    if ((Get-FileHash -LiteralPath (Join-Path $stage $apkName)).Hash -ne $apkHash) { throw '归档 APK 校验失败。' }
    if (!(Test-Path -LiteralPath $delivery)) {
        [IO.File]::Copy($apk, $tempApk)
        if ((Get-FileHash -LiteralPath $tempApk).Hash -ne $apkHash) { throw '交付 APK 校验失败。' }
        [IO.File]::Move($tempApk, $delivery)
    }
    [IO.Directory]::Move($stage, $archive)
} finally {
    if ([IO.File]::Exists($tempApk)) { [IO.File]::Delete($tempApk) }
    if ([IO.Directory]::Exists($stage)) { [IO.Directory]::Delete($stage, $true) }
}
Write-Host "交付：$delivery；归档：$archive；SHA-256：$apkHash"
if ($Install) {
    & "$env:ANDROID_HOME\platform-tools\adb.exe" install -r $delivery
    if ($LASTEXITCODE -ne 0) { throw "adb install -r 失败：$LASTEXITCODE" }
}
