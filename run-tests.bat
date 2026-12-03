@echo off
setlocal
cd /d "%~dp0"
title ER-Maker - Test della logica
call tools\check-jdk.bat || goto fail
if exist build\selftest rmdir /s /q build\selftest
mkdir build\selftest
rem Compila solo la logica (senza JavaFX): modello, JSON, layout, export, editor, impostazioni
javac -encoding UTF-8 -nowarn -d build\selftest tests\SelfTest.java tests\XmlTest.java tests\UmlTest.java tests\UpdateTest.java src\main\java\com\ermaker\model\*.java src\main\java\com\ermaker\util\*.java src\main\java\com\ermaker\io\*.java src\main\java\com\ermaker\layout\*.java src\main\java\com\ermaker\core\*.java src\main\java\com\ermaker\service\AppPaths.java src\main\java\com\ermaker\service\AppLog.java src\main\java\com\ermaker\service\Settings.java src\main\java\com\ermaker\update\*.java
if errorlevel 1 goto fail
java -cp build\selftest SelfTest
if errorlevel 1 goto fail
java -cp build\selftest XmlTest
if errorlevel 1 goto fail
java -cp build\selftest UmlTest
if errorlevel 1 goto fail
java -cp build\selftest UpdateTest
if errorlevel 1 goto fail
echo.
echo Tutti i test sono passati.
pause
exit /b 0
:fail
echo.
echo Test falliti o errore di compilazione.
pause
exit /b 1
