@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0..\backend"

if not defined JAVA_HOME (
  echo [错误] 请先设置 JAVA_HOME（JDK 8+） 1>&2
  echo 可在「系统环境变量」中配置，或在 cmd 中先执行 set JAVA_HOME=... 再运行本脚本。
  pause
  exit /b 1
)

set "PATH=%JAVA_HOME%\bin;%PATH%"

if not exist "target\smart-qa-server.war" (
  echo [信息] 未找到 target\smart-qa-server.war，正在执行 mvn package ...
  where mvn >nul 2>&1
  if errorlevel 1 (
    echo [错误] 未找到 mvn，请安装 Maven 并加入 PATH 1>&2
    pause
    exit /b 1
  )
  call mvn -q -DskipTests -Dpmd.skip=true package
  if errorlevel 1 (
    echo [错误] mvn package 失败。
    pause
    exit /b 1
  )
)

echo [信息] 启动嵌入式 Tomcat，端口见 application.yml（默认 9091），profile=dev
java -jar "target\smart-qa-server.war" --spring.profiles.active=dev
endlocal
