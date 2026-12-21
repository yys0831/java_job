@echo off
setlocal
title java_job - 前端 (Vite + Vue3)
set "WEB=%~dp0web"

cd /d "%WEB%"

echo ============================================================
echo   岗位智能推荐求职招聘系统 - 前端
echo ============================================================
echo.

where npm >nul 2>nul
if errorlevel 1 (
    echo [错误] 没找到 npm，请确认 Node.js 已安装并加入 PATH。
    pause
    exit /b 1
)

if not exist "node_modules" (
    echo [提示] 首次运行，正在安装前端依赖（使用国内镜像）...
    call npm install --registry=https://registry.npmmirror.com --no-audit --no-fund
)

echo [启动] 前端页面 : http://127.0.0.1:3000/index
echo [提示] 后台入口 : http://127.0.0.1:3000/adminLogin
echo [提示] 关闭本窗口即停止前端服务。
echo.

call npm run dev

echo.
echo 前端已退出。
pause
