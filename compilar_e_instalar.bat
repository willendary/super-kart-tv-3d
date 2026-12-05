@echo off
set "JAVA_HOME=C:\Program Files\Microsoft\jdk-17.0.20.101-hotspot"
set "ANDROID_HOME=C:\Users\willian.oliveira\AppData\Local\Android\Sdk"
set "GRADLE=C:\Users\willian.oliveira\.gradle\wrapper\dists\gradle-8.14.3-bin\cv11ve7ro1n3o1j4so8xd9n66\gradle-8.14.3\bin\gradle.bat"
set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"

pushd "%~dp0"
call "%GRADLE%" assembleDebug --offline
if errorlevel 1 (
    echo Erro ao compilar Super Kart TV 3D!
    popd
    exit /b 1
)

"%ADB%" connect 192.168.100.74:5555
"%ADB%" -s 192.168.100.74:5555 install -r "app\build\outputs\apk\debug\app-debug.apk"
"%ADB%" -s 192.168.100.74:5555 shell am start -n com.willian.superkart3d/.MainActivity
popd
