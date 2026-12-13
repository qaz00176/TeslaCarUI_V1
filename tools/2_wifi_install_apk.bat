@echo off
chcp 65001 >nul
echo ===================================================
echo   Mazda CX-5 車機 Wi-Fi 一鍵安裝 APK 工具
echo ===================================================
echo.

set ADB_CMD=adb
where adb >nul 2>&1
if %errorlevel% neq 0 (
    if exist "platform-tools\adb.exe" (
        set ADB_CMD=platform-tools\adb.exe
    ) else (
        echo 正在自動下載 Google 官方 ADB 工具...
        powershell -Command "Invoke-WebRequest -Uri 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile 'platform-tools.zip'; Expand-Archive -Path 'platform-tools.zip' -DestinationPath '.' -Force; Remove-Item 'platform-tools.zip'"
        set ADB_CMD=platform-tools\adb.exe
    )
)

set APK_PATH=app-debug.apk
if not exist "%APK_PATH%" (
    if exist "..\app\build\outputs\apk\debug\app-debug.apk" (
        set APK_PATH=..\app\build\outputs\apk\debug\app-debug.apk
    ) else (
        set /p APK_PATH=請將編譯好的 .apk 檔案拖曳到此視窗並按 Enter: 
    )
)

set /p CAR_IP=請輸入車機的 Wi-Fi IP 位址 (例如 192.168.1.105): 
%ADB_CMD% connect %CAR_IP%:5555
echo.
echo 正在透過 Wi-Fi 安裝 %APK_PATH% 到車機...
%ADB_CMD% install -r -d "%APK_PATH%"
echo.
echo 正在自動啟動 TeslaCarUI CX-5...
%ADB_CMD% shell am start -n com.carui.tesla13/.MainActivity
echo 完成！
pause
