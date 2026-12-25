@echo off
setlocal

echo ===================================================
echo   GMK Tournament Event System - Docker Launcher
echo ===================================================

if "%~1"=="--postgres" goto postgres

echo [MODE] Demarrage standard avec H2...
echo        (Pour activer PostgreSQL : docker-start.bat --postgres)
docker compose up --build -d
goto check

:postgres
echo [MODE] Demarrage avec PostgreSQL...
echo        (Le mot de passe de la base est POSTGRES_PASSWORD, dans le fichier .env)
set SPRING_PROFILES_ACTIVE=postgres
docker compose --profile postgres up --build -d

:check
if errorlevel 1 goto failed
echo.
echo ===================================================
echo [OK] Services en cours d'execution :
echo   - Site du tournoi : http://localhost:4200
echo   - API             : http://localhost:8081/swagger-ui/index.html
echo ===================================================
endlocal
exit /b 0

:failed
echo.
echo Le demarrage a echoue : lisez le message ci-dessus.
echo S'il parle de ADMIN_PASSWORD, copiez .env.example en .env et remplissez-la.
endlocal
exit /b 1
