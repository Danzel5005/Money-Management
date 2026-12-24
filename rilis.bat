@echo off
rem Rilis versi baru Dompet DEN. Panduan: UPDATER.md
title Rilis Dompet DEN
cd /d "%~dp0"
node tools\release.mjs
if errorlevel 1 goto selesai
start "" "https://github.com/Danzel5005/Money-Management/actions"
:selesai
echo.
pause
