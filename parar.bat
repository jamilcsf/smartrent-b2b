@echo off
title Locanas - Parar
cd /d "%~dp0"

echo Encerrando o Locanas...
echo.

REM Fecha a janela do servidor, se estiver aberta.
taskkill /fi "WINDOWTITLE eq Locanas - Servidor*" /t /f >nul 2>&1

REM Encerra o processo Java da aplicacao.
for /f "tokens=2 delims=," %%p in ('tasklist /fi "imagename eq java.exe" /fo csv /nh 2^>nul') do (
    taskkill /pid %%~p /f >nul 2>&1
)
echo   Aplicacao encerrada.

docker rm -f locanas-pg >nul 2>&1
REM nome usado antes da troca de marca
docker rm -f smartrent-pg >nul 2>&1
echo   Banco de dados removido.

echo.
echo Tudo encerrado. Os dados do banco foram descartados;
echo o proximo executar.bat recria tudo do zero.
echo.
pause
