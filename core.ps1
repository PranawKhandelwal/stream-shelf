$ErrorActionPreference="Stop"
$PSNativeCommandUseErrorActionPreference=$true
$env:JAVA_HOME=(Get-ChildItem -Directory jdk-* | Select-Object -First 1).FullName
$env:Path="$env:JAVA_HOME\bin;$PWD\android-15;$env:Path"
$lib="android-35\android.jar"
$modules="server-lib","shttps-common","shttps-android-common"
$modules | ForEach-Object {Get-ChildItem "shttps/$_/src/main/java" -Recurse -Filter *.java | ForEach-Object {'"'+$_.FullName.Replace('\','/')+'"'}} | Set-Content sources.txt
javac -encoding UTF-8 -source 17 -target 17 -classpath "json.jar;$lib;ann.jar;pg.jar" -d core '@sources.txt'
jar cf core.jar -C core .

