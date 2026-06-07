@echo off
REM ===================================================================
REM run.bat  -  Executa o compilador MiauLang em um programa .miau
REM
REM Uso:    run.bat <arquivo.miau> [flags]
REM Ex:     run.bat examples\fatorial.miau
REM         run.bat examples\otimizacao.miau --ir --ir-opt
REM ===================================================================

if "%~1"=="" (
    echo Uso: run.bat ^<arquivo.miau^> [--tokens] [--ast] [--ir] [--ir-opt] [--bytecode] [--no-opt] [--no-run]
    exit /b 1
)

if not exist bin\miaulang\Main.class (
    echo [run.bat] bytecode Java nao encontrado em bin\. Compilando primeiro...
    call compile.bat
    if errorlevel 1 exit /b 1
)

java -cp bin miaulang.Main %*
