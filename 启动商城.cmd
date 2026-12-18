@echo off
cd /d "%~dp0"
python -u deploy\demo.py
if errorlevel 1 pause
