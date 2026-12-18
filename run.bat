@echo off
setlocal

set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"

if not exist "%ROOT%\build\classes\mizan\ui\MizanLauncher.class" (
    echo Build output not found. Running build.bat first...
    call "%ROOT%\build.bat"
    if errorlevel 1 exit /b 1
)

call :find_java
if not defined JAVA_EXE (
    echo [ERROR] Could not find java.exe. Install JDK 17+ or set JAVA_HOME.
    pause
    exit /b 1
)

set "CP=%ROOT%\build\classes;%ROOT%\lib\java-cup-11b-runtime.jar;%ROOT%\lib\javafx-base-21.0.5-win.jar;%ROOT%\lib\javafx-graphics-21.0.5-win.jar;%ROOT%\lib\javafx-controls-21.0.5-win.jar"
echo Launching Mizan JavaFX Visual Workspace...
"%JAVA_EXE%" --enable-native-access=ALL-UNNAMED -cp "%CP%" mizan.ui.MizanLauncher
exit /b %ERRORLEVEL%

:find_java
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" (
    set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
    exit /b 0
)
for /d %%D in ("%USERPROFILE%\.jdks\*") do (
    if exist "%%D\bin\java.exe" (
        set "JAVA_EXE=%%D\bin\java.exe"
        exit /b 0
    )
)
for /d %%D in ("C:\Program Files\Java\jdk*") do (
    if exist "%%D\bin\java.exe" (
        set "JAVA_EXE=%%D\bin\java.exe"
        exit /b 0
    )
)
where java >nul 2>&1
if not errorlevel 1 set "JAVA_EXE=java"
exit /b 0
