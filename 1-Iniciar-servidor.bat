@echo off
setlocal
cd /d "%~dp0"
where py >nul 2>&1
if errorlevel 1 (
    python backend\iniciar.py
) else (
    py -3 backend\iniciar.py
)
if errorlevel 1 echo Revisa el mensaje anterior. Se necesita Python 3.10 o superior.
pause
