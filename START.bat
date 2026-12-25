@echo off
setlocal

REM ==================================================================
REM  Lance la plateforme : l'API Java puis le site.
REM  Le mot de passe d'administration vient de la variable ADMIN_PASSWORD.
REM  Sans elle, il est demande ici. Il n'est ecrit dans aucun fichier.
REM ==================================================================

set "BASE_DIR=%~dp0"
set "API_DIR=%BASE_DIR%nat-kart-api"
set "WEB_DIR=%BASE_DIR%nat-kart"
set "API_JAR=target\tournament-api-0.0.1-SNAPSHOT.jar"
if not defined SERVER_PORT set "SERVER_PORT=8081"

if defined ADMIN_PASSWORD goto build_api
echo Choisissez le mot de passe d'administration, 8 caracteres au moins.
echo Il sera demande sur le site pour saisir les scores et gerer les joueurs.
set /p "ADMIN_PASSWORD=Mot de passe : "
if defined ADMIN_PASSWORD goto build_api
echo Aucun mot de passe saisi : la plateforme n'est pas lancee.
pause
exit /b 1

:build_api
echo.
echo [1/4] Construction de l'API...
cd /d "%API_DIR%"
call mvnw.cmd clean package -DskipTests
if errorlevel 1 goto api_build_failed
if not exist "%API_JAR%" goto api_build_failed

echo.
echo [2/4] Lancement de l'API sur le port %SERVER_PORT%...
REM Lancee depuis nat-kart-api : la base reste toujours dans nat-kart-api\data.
start "API du tournoi" /D "%API_DIR%" cmd /k java -jar "%API_JAR%"

set /a API_TRIES=0
:wait_api
curl -fs -o nul "http://127.0.0.1:%SERVER_PORT%/api/ranks"
if not errorlevel 1 goto start_web
set /a API_TRIES+=1
if %API_TRIES% geq 45 goto api_start_failed
timeout /t 2 /nobreak >nul
goto wait_api

:start_web
echo.
echo [3/4] Installation du site...
cd /d "%WEB_DIR%"
call npm install
if errorlevel 1 goto web_failed

echo.
echo [4/4] Lancement du site : http://localhost:4200
echo Depuis un telephone du meme Wi-Fi : http://ADRESSE-IP-DE-CE-PC:4200
echo Le QR code de la page Admin contient deja cette adresse.
call npm start -- --host 0.0.0.0 --port 4200 --live-reload=false
if errorlevel 1 goto web_failed
exit /b 0

:api_build_failed
echo.
echo L'API n'a pas pu etre construite : lisez l'erreur Maven ci-dessus.
pause
exit /b 1

:api_start_failed
echo.
echo L'API ne repond pas : lisez le message de la fenetre "API du tournoi".
echo Causes courantes : mot de passe trop court, port %SERVER_PORT% deja pris, Java 25 absent.
pause
exit /b 1

:web_failed
echo.
echo Le site n'a pas pu etre lance : lisez l'erreur ci-dessus.
pause
exit /b 1
