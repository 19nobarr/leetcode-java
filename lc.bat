@echo off
setlocal
set "ROOT=%~dp0."
set "OUT=%ROOT%\build\harness"
if not exist "%OUT%" mkdir "%OUT%"
javac -encoding UTF-8 -parameters -g -d "%OUT%" "%ROOT%\src\main\java\lc\*.java" "%ROOT%\src\main\java\lc\structures\*.java" || exit /b 2
java "-Dlc.root=%ROOT%" -cp "%OUT%" lc.Main %*
