@echo off
rem Builds StonePortal and starts a local Paper dev server for in-game testing.
rem
rem   scripts\start.bat              build, then start
rem   scripts\start.bat --no-build   start the existing jar
rem   scripts\start.bat --clean      wipe the dev world and portal data first
rem   scripts\start.bat --docker     build and run everything in Docker
rem   scripts\start.bat --version=26.3 --memory=2G
rem
rem Console commands work as usual, e.g. "stoneportal list" or "stop".
rem --docker needs no host JDK or Maven: the jar is built in a container.

setlocal enabledelayedexpansion

rem Capture the script directory before parsing: "shift" also shifts %0, which would
rem otherwise make %~dp0 resolve against the first argument's directory.
set "SCRIPT_DIR=%~dp0"

set "MC_VERSION=26.3"
set "MEMORY=2G"
set "MAVEN_IMAGE=maven:3-eclipse-temurin-25"
set "DO_BUILD=1"
set "DO_CLEAN=0"
set "DO_DOCKER=0"

:parse
if "%~1"=="" goto parsed
set "ARG=%~1"
if /I "!ARG!"=="--no-build" ( set "DO_BUILD=0" & shift & goto parse )
if /I "!ARG!"=="--clean" ( set "DO_CLEAN=1" & shift & goto parse )
if /I "!ARG!"=="--docker" ( set "DO_DOCKER=1" & shift & goto parse )
if /I "!ARG!"=="-h" goto usage
if /I "!ARG!"=="--help" goto usage
if /I "!ARG:~0,10!"=="--version=" ( set "MC_VERSION=!ARG:~10!" & shift & goto parse )
if /I "!ARG:~0,9!"=="--memory=" ( set "MEMORY=!ARG:~9!" & shift & goto parse )
echo Unknown option: !ARG!
goto usage_error

:parsed
pushd "%SCRIPT_DIR%.."
set "ROOT=%CD%"
set "RUN=%ROOT%\run"

if "%DO_DOCKER%"=="1" (
    where docker >nul 2>&1
    if errorlevel 1 (
        echo Docker not found. Install Docker or run without --docker.
        goto fail
    )
    if "%DO_BUILD%"=="1" (
        call :build_docker
        if errorlevel 1 goto fail
    )
    goto jar
)

call :find_java
if errorlevel 1 goto fail

if "%DO_BUILD%"=="1" (
    call :build_host
    if errorlevel 1 goto fail
)

:jar
set "PLUGIN_JAR="
for %%F in ("%ROOT%\target\StonePortal-*.jar") do (
    if exist "%%~fF" set "PLUGIN_JAR=%%~fF"
)
if not defined PLUGIN_JAR (
    echo No jar in %ROOT%\target. Run without --no-build first.
    goto fail
)

if "%DO_DOCKER%"=="1" (
    set "RUN_DOCKER=%ROOT%\run-docker"
    if "%DO_CLEAN%"=="1" (
        echo Removing Docker dev world and portal data...
        if exist "!RUN_DOCKER!\world" rmdir /s /q "!RUN_DOCKER!\world"
        if exist "!RUN_DOCKER!\world_nether" rmdir /s /q "!RUN_DOCKER!\world_nether"
        if exist "!RUN_DOCKER!\world_the_end" rmdir /s /q "!RUN_DOCKER!\world_the_end"
        if exist "!RUN_DOCKER!\plugins\StonePortal" rmdir /s /q "!RUN_DOCKER!\plugins\StonePortal"
    )
    if not exist "!RUN_DOCKER!\plugins" mkdir "!RUN_DOCKER!\plugins"
    del /q "!RUN_DOCKER!\plugins\StonePortal-*.jar" >nul 2>&1
    copy /y "%PLUGIN_JAR%" "!RUN_DOCKER!\plugins\" >nul
    set "MC_MEMORY=%MEMORY%"
    set "PORT=25565"
    if defined SERVER_PORT set "PORT=%SERVER_PORT%"
    call :banner !PORT!
    echo Data:   !RUN_DOCKER!
    echo Console: Ctrl+C stops the server, "docker compose exec stoneportal rcon-cli list" works detached.
    pushd "%ROOT%"
    docker compose -f compose.yaml up
    popd
    popd
    exit /b 0
)

if not exist "%RUN%\plugins" mkdir "%RUN%\plugins"

set "STAMP="
if exist "%RUN%\.paper-version" set /p STAMP=<"%RUN%\.paper-version"
if exist "%RUN%\paper.jar" if "!STAMP!"=="%MC_VERSION%" goto have_paper

:download
echo Downloading Paper %MC_VERSION%...
set "PAPER_URL="
for /f "usebackq delims=" %%U in (`powershell -NoProfile -Command "$b=(Invoke-RestMethod 'https://fill.papermc.io/v3/projects/paper/versions/%MC_VERSION%/builds')[0]; $b.downloads.'server:default'.url"`) do set "PAPER_URL=%%U"
if not defined PAPER_URL (
    echo No Paper build found for version %MC_VERSION%.
    goto fail
)
curl -fsSL --retry 2 -o "%RUN%\paper.jar.part" "!PAPER_URL!"
if errorlevel 1 (
    echo Download failed.
    goto fail
)
move /y "%RUN%\paper.jar.part" "%RUN%\paper.jar" >nul
> "%RUN%\.paper-version" echo %MC_VERSION%

:have_paper
if not exist "%RUN%\eula.txt" (
    > "%RUN%\eula.txt" echo # Running this dev server means you accept the Minecraft EULA: https://aka.ms/MinecraftEULA
    >> "%RUN%\eula.txt" echo eula=true
)

if not exist "%RUN%\server.properties" (
    > "%RUN%\server.properties" echo online-mode=false
    >> "%RUN%\server.properties" echo spawn-protection=0
    >> "%RUN%\server.properties" echo view-distance=6
    >> "%RUN%\server.properties" echo simulation-distance=6
    >> "%RUN%\server.properties" echo level-name=world
    >> "%RUN%\server.properties" echo motd=StonePortal dev server
)

if "%DO_CLEAN%"=="1" (
    echo Removing dev world and portal data...
    if exist "%RUN%\world" rmdir /s /q "%RUN%\world"
    if exist "%RUN%\world_nether" rmdir /s /q "%RUN%\world_nether"
    if exist "%RUN%\world_the_end" rmdir /s /q "%RUN%\world_the_end"
    if exist "%RUN%\plugins\StonePortal" rmdir /s /q "%RUN%\plugins\StonePortal"
)

del /q "%RUN%\plugins\StonePortal-*.jar" >nul 2>&1
copy /y "%PLUGIN_JAR%" "%RUN%\plugins\" >nul
set "PORT=25565"
if exist "%RUN%\server.properties" (
    for /f "tokens=2 delims==" %%P in ('findstr /b /c:"server-port=" "%RUN%\server.properties"') do set "PORT=%%P"
)
call :banner %PORT%
echo World:  %RUN%\world
echo Tip:    type "stoneportal list" or "help" in this console.

pushd "%RUN%"
"%JAVA_BIN%" -Xms512M -Xmx%MEMORY% -jar paper.jar --nogui
popd
popd
exit /b 0

:find_java
set "JAVA_BIN="
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_BIN=%JAVA_HOME%\bin\java.exe"
)
if not defined JAVA_BIN (
    for /f "delims=" %%J in ('where java 2^>nul') do (
        if not defined JAVA_BIN set "JAVA_BIN=%%J"
    )
)
if not defined JAVA_BIN (
    echo Paper %MC_VERSION% needs Java 25. Install a JDK 25 and set JAVA_HOME, or use --docker.
    exit /b 1
)
rem Capture the version through a temp file: a for /f command starting with a quoted path
rem loses its first and last quote, so "%JAVA_BIN%" with spaces failed and the check was skipped.
set "JAVA_VER="
set "JAVA_VER_FILE=%TEMP%\stoneportal-java-version.txt"
"%JAVA_BIN%" -version > "%JAVA_VER_FILE%" 2>&1
for /f tokens^=2^ delims^=^" %%V in ('findstr /i "version" "%JAVA_VER_FILE%"') do set "JAVA_VER=%%V"
del "%JAVA_VER_FILE%" >nul 2>&1
set "JAVA_MAJOR="
for /f "tokens=1 delims=." %%M in ("!JAVA_VER!") do set "JAVA_MAJOR=%%M"
if defined JAVA_MAJOR (
    if !JAVA_MAJOR! LSS 25 (
        echo Java !JAVA_MAJOR! found at %JAVA_BIN%, but Paper %MC_VERSION% needs Java 25.
        echo Install a JDK 25 and set JAVA_HOME, or use --docker.
        exit /b 1
    )
)
echo Java:   %JAVA_BIN%
exit /b 0

:build_host
set "MAVEN_CMD="
for /f "delims=" %%M in ('where mvn 2^>nul') do (
    if not defined MAVEN_CMD set "MAVEN_CMD=%%M"
)
if not defined MAVEN_CMD (
    if exist "%ROOT%\mvnw.cmd" set "MAVEN_CMD=%ROOT%\mvnw.cmd"
)
if not defined MAVEN_CMD (
    if exist "%USERPROFILE%\.sdkman\candidates\maven\current\bin\mvn.cmd" (
        set "MAVEN_CMD=%USERPROFILE%\.sdkman\candidates\maven\current\bin\mvn.cmd"
    )
)
if not defined MAVEN_CMD (
    echo Maven not found. Install Maven, use --docker, or use --no-build.
    exit /b 1
)
echo Building StonePortal...
call "!MAVEN_CMD!" -B -q clean package
if errorlevel 1 (
    echo Build failed.
    exit /b 1
)
exit /b 0

:build_docker
if not exist "%USERPROFILE%\.m2\repository" mkdir "%USERPROFILE%\.m2\repository"
echo Building StonePortal in %MAVEN_IMAGE% (no host JDK needed)...
docker run --rm -v "%ROOT%":/project -v "%USERPROFILE%\.m2\repository":/m2 -w /project %MAVEN_IMAGE% mvn -B -q -Dmaven.repo.local=/m2 clean package
if errorlevel 1 (
    echo Build failed.
    exit /b 1
)
exit /b 0

:local_ip
set "LOCAL_IP="
for /f "usebackq delims=" %%A in (`powershell -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT_DIR%local-ip.ps1" 2^>nul`) do set "LOCAL_IP=%%A"
exit /b 0

:banner
for %%F in ("%PLUGIN_JAR%") do set "JAR_NAME=%%~nxF"
call :local_ip
echo ============================================================
echo  StonePortal dev server
echo    Paper %MC_VERSION%   memory %MEMORY%   !JAR_NAME!
set "LAN_LINE="
if defined LOCAL_IP set "LAN_LINE=!LOCAL_IP!:%~1   (players on your network join this)"
if defined LAN_LINE (
    echo    LAN     !LAN_LINE!
) else (
    echo    LAN     no IPv4 address found
)
echo    Local   localhost:%~1
echo ============================================================
exit /b 0

:fail
popd
exit /b 1

:usage_error
echo.
echo Usage: start.bat [--no-build] [--clean] [--docker] [--version=X.Y.Z] [--memory=2G]
exit /b 1

:usage
echo Builds StonePortal and starts a local Paper dev server for in-game testing.
echo.
echo   scripts\start.bat              build, then start
echo   scripts\start.bat --no-build   start the existing jar
echo   scripts\start.bat --clean      wipe the dev world and portal data first
echo   scripts\start.bat --docker     build and run everything in Docker
echo   scripts\start.bat --version=26.3 --memory=2G
echo.
echo --docker needs no host JDK or Maven: the jar is built in a container.
exit /b 0
