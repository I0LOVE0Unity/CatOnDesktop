
@echo on
cd /d "%~dp0"

echo.
echo ===== 1. PAPKA PROEKTA =====
echo %CD%
echo.

echo ===== 2. PROVERKA ICONKI =====
if exist "%~dp0icon.ico" (
    echo ICONKA NAIDENA:
    dir "%~dp0icon.ico"
) else (
    echo OSHIBKA: icon.ico NE NAIDEN
)
echo.

echo ===== 3. UDALENIE STARYH FAILOV =====
rmdir /s /q out 2>nul
rmdir /s /q build 2>nul

mkdir out\classes
mkdir out\jar

echo.
echo ===== 4. KOMPILYATSIYA JAVA =====
javac -encoding UTF-8 -cp "lib\*" -d out\classes src\*.java
if errorlevel 1 goto fail

echo.
echo ===== 5. RASPAKOVKA JNA =====
cd out\classes
jar xf ..\..\lib\jna-5.14.0.jar
if errorlevel 1 goto fail

jar xf ..\..\lib\jna-platform-5.14.0.jar
if errorlevel 1 goto fail

rmdir /s /q META-INF
cd ..\..

echo.
echo ===== 6. KOPIROVANIE RESURSOV =====
robocopy src\dog out\classes\dog *.png
if errorlevel 8 goto fail

echo.
echo ===== 7. SOZDANIE JAR =====
jar cfe out\jar\DogPet.jar Pet -C out\classes .
if errorlevel 1 goto fail

echo.
echo ===== 8. SOZDANIE EXE =====
jpackage --type app-image --name Lana --input out\jar --main-jar DogPet.jar --main-class Pet --icon "%~dp0icon.ico" --dest build
if errorlevel 1 goto fail

echo.
echo ===== 9. PROVERKA REZULTATA =====
dir build\Lana\Lana.exe

echo.
echo ===== GOTOVO =====
pause
exit /b 0

:fail
echo.
echo ===== OSHIBKA =====
echo Kod oshibki: %errorlevel%
pause
exit /b 1
