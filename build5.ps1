$ErrorActionPreference="Stop"
$PSNativeCommandUseErrorActionPreference=$true
$env:JAVA_HOME=(Get-ChildItem -Directory jdk-* | Select-Object -First 1).FullName
$env:Path="$env:JAVA_HOME\bin;$PWD\android-15;$env:Path"
$lib="android-35\android.jar"
$cp="$lib;jmdns.jar;slf4j.jar;core.jar;qr.jar;ann.jar;pg.jar;vlc/classes.jar;androidx.jar;collection.jar;kotlin.jar"
jar cf observer.jar -C observer .
foreach($side in "player","host"){
 $opts=@();$addon=@()
 if($side -eq "player"){
  $src="Main.java";$sdk=23;$name="StreamShelf";$gen="vlcgen";$assets=@("-M","AndroidManifest.xml","-S","res");$dex="playdex";$extra=@();$extraDex=@()
 }else{
  $src="Host.java";$addon=@("Analytics.java");$sdk=26;$name="StreamShelfHost";$gen="hostgen";$assets=@("-M","host/AndroidManifest.xml","-S","hostres","-A","assets");$dex="host5dex";$extra=@("jmdns.jar","slf4j.jar","core.jar","qr.jar","ann.jar","pg.jar");$opts=@("--desugared-lib","META-INF/desugar/d8/desugar.json");Copy-Item libs4/classes.dex libs4/classes2.dex;$extraDex=@("-C","libs4","classes2.dex")
 }
 $classes=$side+"5"
 aapt package -f -m -J $gen @assets -S vlc/res -A baseassets --extra-packages org.videolan -I $lib -F "$name-base.apk"
 javac -encoding UTF-8 -source 17 -target 17 -classpath $cp -d $classes "$gen/org/videolan/R.java" LocalLinks.java Frame.java @addon $src Formats.java Viewer.java StreamProvider.java Preview.java
 jar cf "$classes.jar" -C $classes .
 java -cp android-15/lib/d8.jar com.android.tools.r8.D8 --min-api $sdk --lib $lib @opts --output $dex "$classes.jar" vlc/classes.jar collection.jar observer.jar @extra
 jar uf "$name-base.apk" -C $dex classes.dex @extraDex -C native lib/arm64-v8a -C native lib/armeabi-v7a
 zipalign -f 4 "$name-base.apk" "$name-ready.apk"
 java -jar android-15/lib/apksigner.jar sign --ks key.p12 --ks-pass file:pass --out "$name-5.apk" "$name-ready.apk"
}
