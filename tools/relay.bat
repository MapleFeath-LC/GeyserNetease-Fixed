@echo off
rem 本地联机 -> 127.0.0.1:25565 转发工具
rem 用法：relay.bat [监听端口] [目标地址] [目标端口]
setlocal
set LISTEN=%1
if "%LISTEN%"=="" set LISTEN=19132
set TARGET=%2
if "%TARGET%"=="" set TARGET=127.0.0.1
set TPORT=%3
if "%TPORT%"=="" set TPORT=25565

set JAVA=D:\Java25\bin\java.exe
if not exist "%JAVA%" set JAVA=java

"%JAVA%" "%~dp0UdpRelay.java" %LISTEN% %TARGET% %TPORT%
pause
