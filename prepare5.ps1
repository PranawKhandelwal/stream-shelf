$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
New-Item -ItemType Directory -Force core,app4,dex4,libs4 | Out-Null
$central='https://repo.maven.apache.org/maven2'
curl.exe -fsSL "$central/org/jmdns/jmdns/3.6.1/jmdns-3.6.1.jar" -o jmdns.jar
curl.exe -fsSL "$central/org/slf4j/slf4j-api/2.0.7/slf4j-api-2.0.7.jar" -o slf4j.jar
$google='https://dl.google.com/dl/android/maven2/com/android/tools'
curl.exe -fsSL "$central/org/jetbrains/annotations/26.0.2/annotations-26.0.2.jar" -o ann.jar
curl.exe -fsSL "$central/com/guardsquare/proguard-annotations/7.7.0/proguard-annotations-7.7.0.jar" -o pg.jar
curl.exe -fsSL "$central/org/json/json/20250517/json-20250517.jar" -o json.jar
curl.exe -fsSL "$central/com/google/zxing/core/3.5.3/core-3.5.3.jar" -o qr.jar
curl.exe -fsSL "$google/desugar_jdk_libs/2.1.5/desugar_jdk_libs-2.1.5.jar" -o des.jar
curl.exe -fsSL "$google/desugar_jdk_libs_configuration/2.1.5/desugar_jdk_libs_configuration-2.1.5.jar" -o conf.jar
tar -xf conf.jar META-INF/desugar/d8/desugar.json
. ./core.ps1
java -cp android-15/lib/d8.jar com.android.tools.r8.L8 --min-api 26 --lib android-35/android.jar --desugared-lib META-INF/desugar/d8/desugar.json --output libs4 des.jar
if(!(Test-Path key.p12)){[guid]::NewGuid().ToString() | Set-Content pass; keytool -genkeypair -alias shelf -keystore key.p12 -storepass:file pass -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Local Shelf"}
New-Item -ItemType Directory -Force vlc,livedata,observer,native/lib,vlcgen,hostgen,player5,host5,playdex,host5dex | Out-Null
if(!(Test-Path vlc.aar)){curl.exe -fsSL "$central/org/videolan/android/libvlc-all/3.7.8/libvlc-all-3.7.8.aar" -o vlc.aar}
tar -xf vlc.aar -C vlc
Copy-Item vlc/jni/* native/lib -Recurse -Force
curl.exe -fsSL "$central/org/jetbrains/kotlin/kotlin-stdlib/2.2.10/kotlin-stdlib-2.2.10.jar" -o kotlin.jar
$androidx='https://dl.google.com/dl/android/maven2/androidx'
curl.exe -fsSL "$androidx/annotation/annotation-jvm/1.7.1/annotation-jvm-1.7.1.jar" -o androidx.jar
curl.exe -fsSL "$androidx/collection/collection/1.2.0/collection-1.2.0.jar" -o collection.jar
curl.exe -fsSL "$androidx/lifecycle/lifecycle-livedata-core/2.6.2/lifecycle-livedata-core-2.6.2.aar" -o livedata.aar
tar -xf livedata.aar -C livedata classes.jar
tar -xf livedata/classes.jar -C observer androidx/lifecycle/Observer.class
. ./build5.ps1


