@echo off
chcp 936 >nul
setlocal
title 生成毕业设计提交包

set "SRC=%~dp0"
set "DST=E:\毕业项目设计\java_job_提交版"

echo ============================================================
echo   生成干净的提交包
echo ------------------------------------------------------------
echo   源目录：%SRC%
echo   目标  ：%DST%
echo.
echo   只复制项目本体，自动排除本地临时文件：
echo     .workbuddy\   工作目录（分析记录、调试脚本、运行日志）
echo     .idea\        本机 IDE 配置
echo     .git\         版本库
echo     node_modules\ web 依赖（体积大，交材料不需要）
echo     target\ dist\ dist2\  构建产物
echo     *.log         日志
echo ============================================================
echo.

if exist "%DST%" (
    echo [1/3] 目标目录已存在，先清理...
    rd /s /q "%DST%"
    if exist "%DST%" (
        echo.
        echo   [失败] 无法删除：%DST%
        echo   请先关闭正在占用它的程序（资源管理器 / IDEA / 编辑器），再重试。
        echo.
        pause
        exit /b 1
    )
) else (
    echo [1/3] 目标目录不存在，将新建。
)

echo.
echo [2/3] 正在复制项目文件...
robocopy "%SRC%." "%DST%" /E /NFL /NDL /NJH /NJS /NP ^
    /XD "%SRC%.workbuddy" "%SRC%.idea" "%SRC%.git" ^
        "%SRC%web\node_modules" "%SRC%web\dist" "%SRC%web\dist2" "%SRC%server\target" ^
    /XF "*.log" "打包提交.bat"

set "RC=%ERRORLEVEL%"
if %RC% GEQ 8 (
    echo.
    echo   [失败] robocopy 返回码 %RC%，复制过程中出现错误。
    echo.
    pause
    exit /b 1
)

echo.
echo [3/3] 完成！
echo.
echo   提交包位置：%DST%
echo.
echo   下一步：
echo     1) 进入该目录，全选后右键「压缩到 zip」即可提交；
echo     2) 双击 start-backend.bat 能启动，说明包是完整的。
echo.
echo   注意：每次改完代码请重新运行本脚本，否则提交包会是旧的。
echo.
pause
