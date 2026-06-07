@echo off
REM ===================================================================
REM compile.bat  -  Compila todo o codigo Java do compilador MiauLang
REM
REM Uso:    compile.bat
REM Saida:  arquivos .class em bin\
REM ===================================================================

setlocal

if not exist bin mkdir bin

REM Gera lista de fontes em sources.txt e compila tudo de uma vez
dir /S /B src\*.java > sources.txt

javac -d bin -encoding UTF-8 @sources.txt
set RESULT=%ERRORLEVEL%

del sources.txt >nul 2>&1

if %RESULT% neq 0 (
    echo.
    echo [compile.bat] ERRO: falha ao compilar o projeto.
    exit /b %RESULT%
)

echo.
echo [compile.bat] Compilacao concluida com sucesso.
echo [compile.bat] Para executar:    run.bat examples\fatorial.miau
endlocal
