@echo off
chcp 65001 >nul
setlocal
set "REPO_ROOT=%~dp0.."
set "DIST=%REPO_ROOT%\frontend\dist"
set "TOMCAT_HOME=%~1"
if "%TOMCAT_HOME%"=="" set "TOMCAT_HOME=D:\Program Files\apache-tomcat-9.0.117"
set "TARGET=%TOMCAT_HOME%\webapps\smart-qa"

if not exist "%DIST%\index.html" (
  echo [错误] 未找到 %DIST%\index.html，请先执行: cd frontend ^&^& npm run build 1>&2
  exit /b 1
)

if not exist "%TOMCAT_HOME%\webapps" (
  echo [错误] Tomcat webapps 不存在: "%TOMCAT_HOME%\webapps" 1>&2
  exit /b 1
)

echo [信息] 同步前端到 "%TARGET%" ...
if exist "%TARGET%" rd /s /q "%TARGET%"
mkdir "%TARGET%" || exit /b 1
xcopy /e /i /y "%DIST%\*" "%TARGET%\" >nul
if errorlevel 1 (
  echo [错误] 复制失败，若目录在 Program Files 请以管理员运行 1>&2
  exit /b 1
)

echo [信息] 完成。Nginx 请将 alias 指向上述目录（见 deploy\nginx.smartqa.9090.conf）。
endlocal
