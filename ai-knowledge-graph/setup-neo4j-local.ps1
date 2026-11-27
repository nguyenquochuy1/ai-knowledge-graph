Write-Host "Downloading Neo4j Community Edition..."
$neo4jUrl = "https://dist.neo4j.org/neo4j-community-5.12.0-windows.zip"
$zipPath = "$PWD\neo4j.zip"
$extractPath = "$PWD\neo4j"

if (-Not (Test-Path $extractPath)) {
    Invoke-WebRequest -Uri $neo4jUrl -OutFile $zipPath
    Write-Host "Extracting Neo4j..."
    Expand-Archive -Path $zipPath -DestinationPath $extractPath
    Remove-Item $zipPath
}

$neo4jHome = Get-ChildItem -Path $extractPath -Directory | Select-Object -First 1

# Set the JAVA_HOME so Neo4j can find Java
$javaExe = (Get-Command java).Source
$env:JAVA_HOME = (Get-Item $javaExe).Directory.Parent.FullName

Write-Host "Setting initial password for Neo4j..."
& "$($neo4jHome.FullName)\bin\neo4j-admin.bat" set-initial-password aikg2024

Write-Host "Starting Neo4j locally (Console mode)..."
Write-Host "Please leave this window open to keep the database running."
& "$($neo4jHome.FullName)\bin\neo4j.bat" console
