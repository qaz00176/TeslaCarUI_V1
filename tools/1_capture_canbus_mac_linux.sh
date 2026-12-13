#!/usr/bin/env bash
set -e
echo "=== Mazda CX-5 車機 Wi-Fi 一鍵抓取 CANbus 訊號工具 ==="
read -rp "請輸入車機的 Wi-Fi IP 位址 (例如 192.168.1.105): " CAR_IP
adb connect "${CAR_IP}:5555"
echo "若車機跳出偵錯授權視窗，請點確定，然後按 Enter 繼續..."
read -r
adb logcat -c
echo ">>> 請操作 CX-5：開關車門、大燈、方向燈、雙黃燈、冷氣溫度（約 15 秒後按 Ctrl+C 停止）<<<"
adb logcat -v time | grep -iE "canbus|door|light|turn|hazard|ac|mcu|syu|ts|intent" | tee canbus_capture.txt || true
echo "已儲存至 canbus_capture.txt，請將此檔傳給 Gemini！"
