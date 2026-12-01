@echo off
setlocal

echo ===================================================
echo             Starting StudyHub Application
echo ===================================================

:: Ensure JAVA_HOME is correctly set
if not exist "%JAVA_HOME%\bin\javac.exe" (
    if exist "C:\Program Files\Java\jdk-22\bin\javac.exe" (
        set "JAVA_HOME=C:\Program Files\Java\jdk-22"
    )
)

:: Check if MySQL port 3306 is listening
netstat -ano | findstr ":3306" | findstr "LISTENING" >nul
if errorlevel 1 (
    echo [WARNING] MySQL is not detected on port 3306!
    echo If the app fails to connect, please start MySQL in XAMPP Control Panel.
    echo.
)

echo Using JAVA_HOME: %JAVA_HOME%
echo Starting Spring Boot on http://localhost:8081 ...
echo.

call "%~dp0mvnw.cmd" spring-boot:run

pause
