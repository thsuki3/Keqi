$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
$jdk=((java -XshowSettings:properties -version 2>&1 | Select-String 'java.home = ').ToString() -split ' = ')[1].Trim()
$bt=".sdk/android-15"
$jar=".sdk/android-35/android.jar"
function Invoke-CheckedTool($exe) {
    & $exe @args
    if ($LASTEXITCODE -ne 0) {throw "$exe failed"}
}
New-Item -ItemType Directory -Force .sdk | Out-Null
if (!(Test-Path $jar)) { Invoke-CheckedTool tar -xf sdk.zip -C .sdk }
if (!(Test-Path $bt)) { Invoke-CheckedTool tar -xf tools.zip -C .sdk }
$dir="build/"+[guid]::NewGuid().ToString("N")
New-Item -ItemType Directory -Force "$dir/classes","$dir/gen" | Out-Null
Invoke-CheckedTool "$bt/aapt2.exe" compile --dir res -o "$dir/res.zip"
Invoke-CheckedTool "$bt/aapt2.exe" link -I $jar --manifest AndroidManifest.xml -A assets --version-code 8 --version-name 0.8 --java "$dir/gen" -o "$dir/base.apk" "$dir/res.zip"
$files=(Get-ChildItem src,"$dir/gen" -Recurse -Filter *.java).FullName
Invoke-CheckedTool "$jdk/bin/javac.exe" --release 8 -encoding UTF-8 -cp $jar -d "$dir/classes" @files
Invoke-CheckedTool "$jdk/bin/jar.exe" cf "$dir/app.jar" -C "$dir/classes" .
Invoke-CheckedTool java -cp "$bt/lib/d8.jar" com.android.tools.r8.D8 --min-api 26 --lib $jar --output $dir "$dir/app.jar"
Invoke-CheckedTool "$jdk/bin/jar.exe" uf "$dir/base.apk" -C $dir classes.dex
Invoke-CheckedTool "$bt/zipalign.exe" -f 4 "$dir/base.apk" "$dir/aligned.apk"
if (!(Test-Path debug.jks)) {
 Invoke-CheckedTool "$jdk/bin/keytool.exe" -genkeypair -keystore debug.jks -alias debug -storepass android -keypass android -keyalg RSA -validity 10000 -dname "CN=Android Debug"
}
Invoke-CheckedTool java -jar "$bt/lib/apksigner.jar" sign --ks debug.jks --ks-pass pass:android --out Keqi.apk "$dir/aligned.apk"
Invoke-CheckedTool java -jar "$bt/lib/apksigner.jar" verify --verbose Keqi.apk








