@echo off
chcp 65001 >nul
setlocal
set "TOMCAT_HOME=%~1"
if "%TOMCAT_HOME%"=="" set "TOMCAT_HOME=D:\Program Files\apache-tomcat-9.0.117"
set "CATALINA_HOME=%TOMCAT_HOME%"
set "CATALINA_BASE=%TOMCAT_HOME%"

if not exist "%TOMCAT_HOME%\bin\catalina.bat" (
  echo [错误] TOMCAT_HOME 无效: "%TOMCAT_HOME%" 1>&2
  exit /b 1
)

echo [信息] 停止 Tomcat ...
call "%TOMCAT_HOME%\bin\shutdown.bat" 2>nul
ping -n 6 127.0.0.1 >nul

echo [信息] 启动 Tomcat ...
call "%TOMCAT_HOME%\bin\startup.bat"
echo [信息] 完成。约 10~20 秒后验证: http://127.0.0.1:9091/api/v1/public-config
endlocal
