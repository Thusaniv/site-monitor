@echo off
echo ===================================================
echo Packaging Site Monitor into a Windows .exe
echo ===================================================

echo Step 1: Locating Maven and Building JAR...
set MVN_CMD=mvn
if not exist "%MVN_CMD%" (
    if exist ".maven\bin\mvn.cmd" (
        set MVN_CMD=.maven\bin\mvn.cmd
    )
)

call %MVN_CMD% clean package -DskipTests

if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] Maven build failed!
    pause
    exit /b %ERRORLEVEL%
)

echo.
echo Step 2: Creating Windows Standalone .exe using jpackage...
jpackage --type exe ^
         --input target/ ^
         --name "SiteMonitor" ^
         --main-jar site-monitor-1.0.0.jar ^
         --win-dir-chooser ^
         --win-menu ^
         --win-shortcut

if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] jpackage creation failed! Ensure JDK 21 bin folder is on your PATH.
    pause
    exit /b %ERRORLEVEL%
)

echo.
echo ===================================================
echo SUCCESS! SiteMonitor.exe created in current folder.
echo ===================================================
pause

