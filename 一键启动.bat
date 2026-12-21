@echo off
setlocal
title java_job - 一键启动

echo ============================================================
echo   岗位智能推荐求职招聘系统 - 一键启动
echo ============================================================
echo.
echo   前台首页 : http://127.0.0.1:3000/index
echo   后台入口 : http://127.0.0.1:3000/adminLogin
echo   接口文档 : http://127.0.0.1:9200/api/doc.html
echo.
echo   前置条件：MySQL 已启动（服务名 mysql9，端口 3306）。
echo   说明：若后端已经在 IDEA 里运行，本脚本会自动跳过后端。
echo.

rem ---- 探测工具：优先用系统自带 curl.exe（Win10 1803+ 自带）----
set "HAS_CURL=0"
where curl.exe >nul 2>nul
if not errorlevel 1 set "HAS_CURL=1"
if "%HAS_CURL%"=="0" echo [提示] 未检测到 curl.exe，将改用固定等待时间。

rem ============ 1. 后端 9200 ============
if "%HAS_CURL%"=="1" (
    curl.exe -s -o nul --max-time 2 "http://127.0.0.1:9200/api/recommend/hot?size=1"
    if not errorlevel 1 (
        echo [跳过] 后端已在运行（9200 有响应），不重复启动。
        goto :backend_ready
    )
)

echo [启动] 正在启动后端（若 jar 不存在会先用 Maven 打包，约 1 分钟）...
start "java_job-后端" cmd /c ""%~dp0start-backend.bat""

if "%HAS_CURL%"=="0" goto :fixed_wait

set /a WAIT=0
echo [等待] 等待后端就绪（最多 180 秒）...
:wait_backend
timeout /t 2 /nobreak >nul
curl.exe -s -o nul --max-time 3 "http://127.0.0.1:9200/api/recommend/hot?size=1"
if not errorlevel 1 goto :backend_ready
set /a WAIT+=1
if %WAIT% lss 90 goto :wait_backend
echo [警告] 后端 180 秒内未就绪，请查看 "java_job-后端" 窗口中的报错。
goto :the_end

:fixed_wait
echo [等待] 固定等待 45 秒（无 curl，无法探测）...
timeout /t 45 /nobreak >nul

:backend_ready
echo [就绪] 后端 : http://127.0.0.1:9200/api
echo.

rem ============ 2. 前端 3000 ============
if "%HAS_CURL%"=="1" (
    curl.exe -s -o nul --max-time 2 "http://127.0.0.1:3000/"
    if not errorlevel 1 (
        echo [跳过] 前端已在运行（3000 有响应），不重复启动。
        goto :frontend_ready
    )
)

echo [启动] 正在启动前端（Vite dev server）...
start "java_job-前端" cmd /c ""%~dp0start-frontend.bat""

if "%HAS_CURL%"=="0" goto :fixed_wait2

set /a WAIT=0
echo [等待] 等待前端就绪（最多 180 秒）...
:wait_frontend
timeout /t 2 /nobreak >nul
curl.exe -s -o nul --max-time 3 "http://127.0.0.1:3000/"
if not errorlevel 1 goto :frontend_ready
set /a WAIT+=1
if %WAIT% lss 90 goto :wait_frontend
echo [警告] 前端 180 秒内未就绪，请查看 "java_job-前端" 窗口中的报错。
goto :the_end

:fixed_wait2
echo [等待] 固定等待 30 秒（无 curl，无法探测）...
timeout /t 30 /nobreak >nul

:frontend_ready
echo [就绪] 前端 : http://127.0.0.1:3000/index
echo.
echo 正在打开浏览器...
start "" "http://127.0.0.1:3000/index"
echo.
echo 两个服务分别运行在独立窗口中，关闭窗口即停止。
echo.

:the_end
pause
