@echo off
setlocal
cd /d "%~dp0"
where py >nul 2>&1
if errorlevel 1 (
    python scripts\comprobar.py --firmar
) else (
    py -3 scripts\comprobar.py --firmar
)
if errorlevel 1 echo Revisa el mensaje anterior. Se necesita Python 3.10 o superior.
pause
