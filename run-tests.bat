@echo off
setlocal

set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"

if not exist "%ROOT%\build\test-classes\mizan\MizanTestRunner.class" (
    call "%ROOT%\build.bat"
    if errorlevel 1 exit /b 1
)

call :find_java
if not defined JAVA_EXE (
    echo [ERROR] Could not find java.exe. Install JDK 17+ or set JAVA_HOME.
    exit /b 1
)

set "CP=%ROOT%\build\classes;%ROOT%\build\test-classes;%ROOT%\lib\java-cup-11b-runtime.jar"
"%JAVA_EXE%" -cp "%CP%" mizan.MizanTestRunner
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
