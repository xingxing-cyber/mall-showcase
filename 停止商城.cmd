@echo off
cd /d "%~dp0"
python deploy\demo.py --stop
if errorlevel 1 pause
