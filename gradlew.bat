@rem Gradle wrapper launcher (Gradle 8.8) for Windows.
@echo off
setlocal
set APP_HOME=%~dp0
if defined JAVA_HOME (
    set JAVA=%JAVA_HOME%\bin\java.exe
) else (
    set JAVA=java.exe
)
"%JAVA%" %GRADLE_OPTS% %JAVA_OPTS% -classpath "%APP_HOME%gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain %*
exit /b %ERRORLEVEL%
