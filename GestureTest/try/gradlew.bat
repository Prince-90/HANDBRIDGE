@echo off

set DIR=%~dp0
set APP_BASE_NAME=%~n0
set APP_HOME=%DIR%

if exist "%DIR%\.gradle\wrapper\dists" (
  set GRADLE_USER_HOME=%DIR%\.gradle
)

set DEFAULT_JVM_OPTS=

set CLASSPATH=%APP_HOME%\gradle\wrapper\gradle-wrapper.jar

for %%i in ("%JAVA_HOME%\bin\java.exe") do set JAVA_EXE=%%i
if not exist "%JAVA_EXE%" set JAVA_EXE=java

"%JAVA_EXE%" %DEFAULT_JVM_OPTS% -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*

exit /b %ERRORLEVEL%

