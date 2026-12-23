@echo off
cd /d "%~dp0"
python -X utf8 -u deploy\demo.py --showcase --stop
if errorlevel 1 pause
