@echo off
setlocal enabledelayedexpansion

REM =====================================================================
REM Mizan Compiler - One-Click Windows Build Script (JFlex + CUP + javac)
REM =====================================================================

set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"

call :find_jdk
if not defined JAVAC_EXE (
    echo [ERROR] Could not find a JDK javac compiler. Install JDK 17+ or set JAVA_HOME.
    exit /b 1
)

echo Using JDK: %JAVAC_EXE%
echo.

echo [1/4] Generating Phase 1 Lexer with JFlex...
"%JAVA_EXE%" -cp "%ROOT%\lib\jflex-full-1.9.1.jar;%ROOT%\lib\java-cup-11b-runtime.jar" jflex.Main -d "%ROOT%\src\main\java\mizan\lexer" "%ROOT%\src\main\java\mizan\lexer\Mizan.flex"
if errorlevel 1 exit /b 1
del /q "%ROOT%\src\main\java\mizan\lexer\MizanLexer.java~" 2>nul

echo.
echo [2/4] Generating Phase 2 Parser with CUP...
"%JAVA_EXE%" -cp "%ROOT%\lib\java-cup-11b.jar;%ROOT%\lib\java-cup-11b-runtime.jar" java_cup.Main -destdir "%ROOT%\src\main\java\mizan\parser" -parser MizanParser -symbols sym "%ROOT%\src\main\java\mizan\parser\Mizan.cup"
if errorlevel 1 exit /b 1

echo.
echo [3/4] Compiling Java sources...
if exist "%ROOT%\build\classes" rmdir /s /q "%ROOT%\build\classes"
mkdir "%ROOT%\build\classes"
mkdir "%ROOT%\build\test-classes" 2>nul

set "CP=%ROOT%\lib\java-cup-11b-runtime.jar;%ROOT%\lib\javafx-base-21.0.5-win.jar;%ROOT%\lib\javafx-graphics-21.0.5-win.jar;%ROOT%\lib\javafx-controls-21.0.5-win.jar"

dir /s /b "%ROOT%\src\main\java\*.java" > "%ROOT%\build\sources.txt"
"%JAVAC_EXE%" --release 17 -cp "%CP%" -d "%ROOT%\build\classes" "@%ROOT%\build\sources.txt"
if errorlevel 1 exit /b 1

copy /y "%ROOT%\src\main\java\mizan\ui\mizan.css" "%ROOT%\build\classes\mizan\ui\mizan.css" >nul
copy /y "%ROOT%\src\main\java\mizan\web\index.html" "%ROOT%\build\classes\mizan\web\index.html" >nul

echo.
echo [4/4] Compiling T1-T9 test suite...
dir /s /b "%ROOT%\src\test\java\*.java" > "%ROOT%\build\test-sources.txt"
"%JAVAC_EXE%" --release 17 -cp "%ROOT%\build\classes;%CP%" -d "%ROOT%\build\test-classes" "@%ROOT%\build\test-sources.txt"
if errorlevel 1 exit /b 1

echo.
echo [SUCCESS] Build completed!
echo   Launch Web UI  : run-web.bat
echo   Launch JavaFX  : run.bat
echo   Run CLI        : run-cli.bat samples\monthly_budget.mizan --all
echo   Run Tests      : run-tests.bat
exit /b 0

:find_jdk
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" (
    set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
    set "JAVAC_EXE=%JAVA_HOME%\bin\javac.exe"
    exit /b 0
)
for /d %%D in ("%USERPROFILE%\.jdks\*") do (
    if exist "%%D\bin\javac.exe" (
        set "JAVA_EXE=%%D\bin\java.exe"
        set "JAVAC_EXE=%%D\bin\javac.exe"
        exit /b 0
    )
)
for /d %%D in ("C:\Program Files\Java\jdk*") do (
    if exist "%%D\bin\javac.exe" (
        set "JAVA_EXE=%%D\bin\java.exe"
        set "JAVAC_EXE=%%D\bin\javac.exe"
        exit /b 0
    )
)
where javac >nul 2>&1
if not errorlevel 1 (
    set "JAVA_EXE=java"
    set "JAVAC_EXE=javac"
)
exit /b 0
