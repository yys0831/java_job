@echo off
setlocal
title java_job - 后端服务 (Spring Boot)
set "ROOT=%~dp0"
set "JAVA_HOME=E:\jdk\jdk8u502-b07"
set "MVN=D:\apache-maven-3.9.9\bin\mvn.cmd"
set "JAR=%ROOT%server\target\study-0.0.1-SNAPSHOT.jar"

echo ============================================================
echo   岗位智能推荐求职招聘系统 - 后端
echo ============================================================
echo.

if not exist "%JAVA_HOME%\bin\java.exe" (
    echo [错误] 没找到 JDK8: %JAVA_HOME%
    echo        本项目必须用 JDK 8，Lombok 不支持 JDK 17。
    pause
    exit /b 1
)

if not exist "%JAR%" (
    echo [提示] 未找到 jar 包，正在用 Maven 编译打包（首次约 1 分钟）...
    call "%MVN%" -B -DskipTests package -f "%ROOT%server\pom.xml"
    if not exist "%JAR%" (
        echo [错误] 打包失败，请检查 MySQL 是否启动、Maven 是否可用。
        pause
        exit /b 1
    )
)

echo [启动] 后端接口 : http://127.0.0.1:9200/api
echo [启动] 接口文档 : http://127.0.0.1:9200/api/doc.html
echo [提示] 关闭本窗口即停止后端服务。
echo.

"%JAVA_HOME%\bin\java.exe" -Dfile.encoding=UTF-8 -jar "%JAR%"

echo.
echo 后端已退出。
pause
