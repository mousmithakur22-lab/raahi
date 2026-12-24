param([switch]$Standalone)
$ErrorActionPreference='Stop'
Set-Location "$PSScriptRoot/../.."
$sdk = if ($env:ANDROID_HOME) {$env:ANDROID_HOME} else {"$pwd/.gradle/sdk"}
$tools="$sdk/build-tools/36.0.0"
$jar="$sdk/platforms/android-37.0/android.jar"
$out="$pwd/build/local"
$manifest="web/android/AndroidManifest.xml"
$apk="Raahi-Local.apk"
$sources=@("web/android/Campus.java")
$extra=@()
if ($Standalone) {
    $out="$pwd/build/standalone"
    $apk="Raahi.apk"
    $manifest="web/standalone/AndroidManifest.xml"
    $sources+="web/standalone/Raahi.java"
}
New-Item -ItemType Directory -Force "$out/classes" | Out-Null
function Invoke-BuildTool($exe) {
    & $exe @args
    if ($LASTEXITCODE) {throw "$exe failed"}
}
if ($Standalone) {
    Invoke-BuildTool node web/standalone/pack.cjs
    New-Item -ItemType Directory -Force "$out/res/drawable" | Out-Null
    Copy-Item app/src/main/res/mipmap-xxxhdpi/ic_launcher.png "$out/res/drawable/raahi.png"
    Invoke-BuildTool "$tools/aapt2.exe" compile --dir "$out/res" -o "$out/resources.zip"
    $extra=@("-A","$out/assets","$out/resources.zip")
}
Invoke-BuildTool javac --release 8 -classpath $jar -d "$out/classes" @sources
Invoke-BuildTool jar cf "$out/app.jar" -C "$out/classes" .
Invoke-BuildTool "$tools/d8.bat" --lib $jar --min-api 24 --output $out "$out/app.jar"
Invoke-BuildTool "$tools/aapt2.exe" link -I $jar --manifest $manifest -o "$out/base.apk" @extra
Invoke-BuildTool jar uf "$out/base.apk" -C $out classes.dex
Invoke-BuildTool "$tools/zipalign.exe" -f 4 "$out/base.apk" "$out/aligned.apk"
$key="$pwd/.gradle/localdemo.keystore"
if (!(Test-Path $key)) {
    Invoke-BuildTool keytool -genkeypair -keystore $key -storepass android -keypass android -alias localdemo -keyalg RSA -validity 3650 -dname "CN=Raahi Local Demo"
}
Invoke-BuildTool "$tools/apksigner.bat" sign --ks $key --ks-pass pass:android --out "$out/$apk" "$out/aligned.apk"
Invoke-BuildTool "$tools/apksigner.bat" verify --verbose "$out/$apk"
