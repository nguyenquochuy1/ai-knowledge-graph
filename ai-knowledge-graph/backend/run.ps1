$customJavaHome = "C:\Users\user\.p2\pool\plugins\org.eclipse.justj.openjdk.hotspot.jre.full.win32.x86_64_21.0.8.v20250724-1412\jre"

if (Test-Path $customJavaHome) {
    $env:JAVA_HOME = $customJavaHome
} else {
    $javaExe = (Get-Command java -ErrorAction SilentlyContinue).Source
    if ($javaExe) {
        $env:JAVA_HOME = (Get-Item $javaExe).Directory.Parent.FullName
    }
}

Write-Host "Set JAVA_HOME to $env:JAVA_HOME"
Write-Host "Starting Spring Boot Backend..."
.\mvnw.cmd spring-boot:run
