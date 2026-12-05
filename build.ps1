$ErrorActionPreference = 'Stop'

$toolchain  = 'D:\antigravityprojects\toolchain'
$project    = 'D:\antigravityprojects\RUET-Dining-Booker'
$jdkHome    = (Get-ChildItem "$toolchain\jdk" -Directory | Select-Object -First 1).FullName
$buildTools = "$toolchain\sdk\build-tools\34.0.0"
$androidJar = "$toolchain\sdk\platforms\android-34\android.jar"
$keystore   = if ($env:KEYSTORE_PATH) { $env:KEYSTORE_PATH } else { "$toolchain\ruet-dining-booker.jks" }
$ksPass     = if ($env:KEYSTORE_PASS) { $env:KEYSTORE_PASS } else { 'ruetbooker123' }
$keyAlias   = if ($env:KEY_ALIAS) { $env:KEY_ALIAS } else { 'ruetbooker' }
$apkOut     = "$project\RUET-Dining-Booker.apk"

$env:Path = "$jdkHome\bin;$env:Path"
$env:JAVA_HOME = $jdkHome
Set-Location $project

$classesDir = "$project\build\classes"
$genDir     = "$project\build\gen"
Remove-Item $classesDir -Recurse -Force -ErrorAction SilentlyContinue
Remove-Item $genDir -Recurse -Force -ErrorAction SilentlyContinue
Remove-Item "$project\build\classes.dex" -Force -ErrorAction SilentlyContinue
Remove-Item "$project\build\res.zip" -Force -ErrorAction SilentlyContinue
Remove-Item "$project\build\unsigned.apk" -Force -ErrorAction SilentlyContinue
Remove-Item "$project\build\aligned.apk" -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $classesDir | Out-Null
New-Item -ItemType Directory -Force $genDir | Out-Null

Write-Output '1/6 Compiling resources with aapt2...'
& "$buildTools\aapt2.exe" compile --dir "$project\res" -o "$project\build\res.zip"
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile failed' }

Write-Output '2/6 Linking APK & generating R.java...'
& "$buildTools\aapt2.exe" link "$project\build\res.zip" -o "$project\build\unsigned.apk" -I $androidJar --manifest "$project\AndroidManifest.xml" --java $genDir -0 wav --min-sdk-version 24 --target-sdk-version 34
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link failed' }

$srcFiles = @()
$srcFiles += Get-ChildItem "$project\src" -Recurse -Filter '*.java' | ForEach-Object FullName
$srcFiles += Get-ChildItem $genDir -Recurse -Filter '*.java' | ForEach-Object FullName
if (!$srcFiles) { throw 'No Java source files found' }

Write-Output '3/6 Compiling Java sources...'
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -classpath $androidJar -d $classesDir $srcFiles
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

Write-Output '4/6 Converting classes to DEX...'
$classFiles = Get-ChildItem $classesDir -Recurse -Filter '*.class' | ForEach-Object FullName
& "$buildTools\d8.bat" --release --min-api 24 --lib $androidJar --output "$project\build" $classFiles
if ($LASTEXITCODE -ne 0) { throw 'd8 failed' }

Write-Output '5/6 Packaging classes.dex and aligning...'
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::Open("$project\build\unsigned.apk", [IO.Compression.ZipArchiveMode]::Update)
try {
    [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$project\build\classes.dex", 'classes.dex', [IO.Compression.CompressionLevel]::Optimal) | Out-Null
} finally {
    $zip.Dispose()
}

& "$buildTools\zipalign.exe" -p -f 4 "$project\build\unsigned.apk" "$project\build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

Write-Output '6/6 Signing APK...'
if (!(Test-Path $keystore)) {
    keytool -genkeypair -keystore $keystore -storepass $ksPass -keypass $ksPass -alias $keyAlias -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=RUET Dining Booker, O=RUET"
    if ($LASTEXITCODE -ne 0) { throw 'keytool failed' }
}

& "$buildTools\apksigner.bat" sign --ks $keystore --ks-pass "pass:$ksPass" --key-pass "pass:$ksPass" --out $apkOut "$project\build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'apksigner failed' }

Get-Item $apkOut | Select-Object FullName, Length
