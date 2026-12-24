param([switch]$Standalone,[switch]$Hosted)
$ErrorActionPreference='Stop'
if ($Hosted -and $Standalone) {throw 'Select one build type'}
Set-Location "$PSScriptRoot/../.."
$sdk = if ($env:ANDROID_HOME) {$env:ANDROID_HOME} else {"$pwd/.gradle/sdk"}
$tools="$sdk/build-tools/36.0.0"
$jar="$sdk/platforms/android-37.0/android.jar"
$out="$pwd/build/local"
$manifest="web/android/AndroidManifest.xml"
$apk="Raahi-Local.apk"
$sources=@("web/android/Campus.java")
$extra=@()
if ($Hosted) {
    $out="$pwd/build/hosted"
    $apk="Raahi.apk"
    $manifest="web/android/hosted/AndroidManifest.xml"
    $sources+="web/android/hosted/Raahi.java"
}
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
if ($Standalone -or $Hosted) {
    $sources+="web/android/RaahiActivity.java"
    if ($Standalone) {
        Invoke-BuildTool node web/standalone/pack.cjs
        $extra=@("-A","$out/assets")
    }
    New-Item -ItemType Directory -Force "$out/res/drawable" | Out-Null
    Copy-Item app/src/main/res/mipmap-xxxhdpi/ic_launcher.png "$out/res/drawable/raahi.png"
    Invoke-BuildTool "$tools/aapt2.exe" compile --dir "$out/res" -o "$out/resources.zip"
    $extra+="$out/resources.zip"
}
Invoke-BuildTool javac --release 8 -classpath $jar -d "$out/classes" @sources
Invoke-BuildTool jar cf "$out/app.jar" -C "$out/classes" .
Invoke-BuildTool "$tools/d8.bat" --lib $jar --min-api 24 --output $out "$out/app.jar"
Invoke-BuildTool "$tools/aapt2.exe" link -I $jar --manifest $manifest -o "$out/base.apk" @extra
Invoke-BuildTool jar uf "$out/base.apk" -C $out classes.dex
Invoke-BuildTool "$tools/zipalign.exe" -f 4 "$out/base.apk" "$out/aligned.apk"
if ($Hosted) {
    $key="$pwd/.gradle/raahi-release.p12"
    $secret="$pwd/.gradle/raahi-release.dpapi"
    New-Item -ItemType Directory -Force "$pwd/.gradle" | Out-Null
    if (!(Test-Path $secret) -and (Test-Path $key)) {throw 'Restore the signing password file.'}
    if (!(Test-Path $key) -and (Test-Path "$PSScriptRoot/Raahi.apk")) {throw 'Restore the existing signing key before updating this APK.'}
    try {
        if (!(Test-Path $secret)) {
            $random=New-Object byte[] 32
            $rng=[Security.Cryptography.RandomNumberGenerator]::Create()
            $rng.GetBytes($random)
            $rng.Dispose()
            $env:RAAHI_SIGN_PASS=[Convert]::ToBase64String($random)
            ConvertTo-SecureString $env:RAAHI_SIGN_PASS -AsPlainText -Force | ConvertFrom-SecureString | Set-Content -Path $secret
        } else {
            $password=Get-Content -Path $secret | ConvertTo-SecureString
            $env:RAAHI_SIGN_PASS=[Net.NetworkCredential]::new('raahi',$password).Password
        }
        if (!(Test-Path $key)) {
            Invoke-BuildTool keytool -genkeypair -keystore $key -storetype PKCS12 '-storepass:env' RAAHI_SIGN_PASS '-keypass:env' RAAHI_SIGN_PASS -alias raahi -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Raahi Campus"
        }
        Invoke-BuildTool "$tools/apksigner.bat" sign --ks $key --ks-pass env:RAAHI_SIGN_PASS --out "$out/$apk" "$out/aligned.apk"
        Invoke-BuildTool "$tools/apksigner.bat" verify --verbose "$out/$apk"
        Copy-Item "$out/$apk" "$PSScriptRoot/Raahi.apk"
    } finally {
        $env:RAAHI_SIGN_PASS=$null
    }
    return
}
$key="$pwd/.gradle/localdemo.keystore"
if (!(Test-Path $key)) {
    Invoke-BuildTool keytool -genkeypair -keystore $key -storepass android -keypass android -alias localdemo -keyalg RSA -validity 3650 -dname "CN=Raahi Local Demo"
}
Invoke-BuildTool "$tools/apksigner.bat" sign --ks $key --ks-pass pass:android --out "$out/$apk" "$out/aligned.apk"
Invoke-BuildTool "$tools/apksigner.bat" verify --verbose "$out/$apk"
