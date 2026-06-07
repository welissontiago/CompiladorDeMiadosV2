@echo off
REM ===================================================================
REM ide.bat  -  Abre a MiauIDE (editor + console para a MiauLang)
REM Compila o projeto automaticamente se ainda nao estiver compilado.
REM ===================================================================

if not exist bin\miaulang\ide\MiauIDE.class (
    echo [ide] Compilando o projeto (compilador + IDE)...
    call compile.bat
    if errorlevel 1 (
        echo [ide] Falha ao compilar. Abortando.
        exit /b 1
    )
)

echo [ide] Abrindo a MiauIDE...
start "MiauIDE" javaw -cp bin miaulang.ide.MiauIDE
