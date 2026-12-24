@echo off
cd /d "%~dp0"
rmdir /s /q out 2>nul
mkdir out\classes
javac -encoding UTF-8 -cp "lib\jna.jar;lib\jna-platform.jar" -d out\classes src\*.java || goto fail
cd out\classes
jar xf ..\..\lib\jna.jar || goto fail
jar xf ..\..\lib\jna-platform.jar || goto fail
rmdir /s /q META-INF
cd ..\..
xcopy /e /i /q src\dog out\classes\dog >nul
jar cfe out\DogPet.jar Pet -C out\classes . || goto fail
echo Gotovo: out\DogPet.jar
pause
exit /b
:fail
echo Oshibka, smotri soobschenie vyshe
pause
