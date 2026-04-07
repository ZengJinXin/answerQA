@echo off
chcp 65001 >nul
setlocal
set "REPO_ROOT=%~dp0.."
set "BACKEND=%REPO_ROOT%\backend"
set "TOMCAT_HOME=%~1"
if "%TOMCAT_HOME%"=="" set "TOMCAT_HOME=D:\Program Files\apache-tomcat-9.0.117"
set "CATALINA_HOME=%TOMCAT_HOME%"
set "CATALINA_BASE=%TOMCAT_HOME%"

if not exist "%TOMCAT_HOME%\bin\catalina.bat" (
  echo [错误] TOMCAT_HOME 无效: "%TOMCAT_HOME%" 1>&2
  exit /b 1
)

where mvn >nul 2>&1
if errorlevel 1 (
  echo [错误] 未找到 mvn 1>&2
  exit /b 1
)

if not defined JAVA_HOME (
  echo [错误] 请先设置 JAVA_HOME 1>&2
  exit /b 1
)

echo [信息] 打包 WAR ...
cd /d "%BACKEND%"
call mvn -q -DskipTests -Dpmd.skip=true package
if errorlevel 1 exit /b 1

set "WAR=%BACKEND%\target\smart-qa-server.war"
if not exist "%WAR%" (
  echo [错误] 未生成 %WAR% 1>&2
  exit /b 1
)

echo [信息] 停止 Tomcat（若正在运行）...
call "%TOMCAT_HOME%\bin\shutdown.bat" 2>nul
ping -n 4 127.0.0.1 >nul

if exist "%TOMCAT_HOME%\webapps\ROOT" rd /s /q "%TOMCAT_HOME%\webapps\ROOT"
if exist "%TOMCAT_HOME%\webapps\ROOT.war" del /f /q "%TOMCAT_HOME%\webapps\ROOT.war"

echo [信息] 部署 ROOT.war ...
copy /y "%WAR%" "%TOMCAT_HOME%\webapps\ROOT.war" >nul
if errorlevel 1 (
  echo [错误] 复制失败，若目录在 Program Files 请以管理员运行本脚本 1>&2
  exit /b 1
)

echo [信息] 启动 Tomcat ...
call "%TOMCAT_HOME%\bin\startup.bat"
echo [信息] 完成。端口与 WAR/静态 方案见 deploy\tomcat-webapps-static-and-backend-9091.md
endlocal
