@echo off
chcp 65001 >nul
echo ===================================================
echo   Mazda CX-5 車機 Wi-Fi 一鍵抓取 CANbus 訊號工具
echo ===================================================
echo.

set ADB_CMD=adb
where adb >nul 2>&1
if %errorlevel% neq 0 (
    if exist "platform-tools\adb.exe" (
        set ADB_CMD=platform-tools\adb.exe
    ) else (
        echo [1/4] 偵測到電腦尚未安裝 ADB，正在自動下載 Google 官方工具...
        powershell -Command "Invoke-WebRequest -Uri 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile 'platform-tools.zip'; Expand-Archive -Path 'platform-tools.zip' -DestinationPath '.' -Force; Remove-Item 'platform-tools.zip'"
        set ADB_CMD=platform-tools\adb.exe
    )
)

set /p CAR_IP=請輸入車機的 Wi-Fi IP 位址 (例如 192.168.1.105): 
echo.
echo [2/4] 正在透過 Wi-Fi 連線至車機 %CAR_IP%:5555 ...
%ADB_CMD% connect %CAR_IP%:5555
echo.
echo 若車機螢幕跳出「允許 USB/Wi-Fi 偵錯」，請勾選「一律允許」並點確定。
pause

echo [3/4] 清除舊紀錄並開始錄製車機訊號...
%ADB_CMD% logcat -c
echo.
echo >>> 請現在去操作 CX-5：開關車門、大燈、左右方向燈、雙黃燈、調整冷氣溫度 <<<
echo >>> 操作完成後，請回到這個視窗按任意鍵停止錄製 (建議操作約 15~20 秒) <<<
start /b "" cmd /c "%ADB_CMD% logcat -v time | findstr /i "canbus door light turn hazard ac mcu syu ts intent" > canbus_capture.txt"
pause >nul
taskkill /f /im adb.exe >nul 2>&1

echo.
echo [4/4] 抓取完成！已儲存為 canbus_capture.txt
echo 請將 canbus_capture.txt 上傳或貼給 Gemini，我會幫你對接進 CanbusReceiver.kt！
notepad canbus_capture.txt
