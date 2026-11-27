# Script khởi động toàn bộ ứng dụng AI Knowledge Graph
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8

$projectRoot = $PSScriptRoot

Write-Host "========================================" -ForegroundColor Cyan
Write-Host " 1/3. Khởi động Hạ tầng Docker (PostgreSQL, Neo4j, Ollama)..." -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
docker-compose -f "$projectRoot\docker-compose.yml" up -d

Write-Host "`n========================================" -ForegroundColor Cyan
Write-Host " 2/3. Khởi động Backend (Spring Boot)..." -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Start-Process powershell -ArgumentList "-NoExit", "-Command", "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; Set-Location '$projectRoot\backend'; .\run.ps1"

Write-Host "`n========================================" -ForegroundColor Cyan
Write-Host " 3/3. Khởi động Frontend (React + Vite)..." -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Start-Process powershell -ArgumentList "-NoExit", "-Command", "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; Set-Location '$projectRoot\frontend'; npm run dev"

Write-Host "`n========================================" -ForegroundColor Green
Write-Host " Đã kích hoạt lệnh khởi động tất cả dịch vụ!" -ForegroundColor Green
Write-Host " - Frontend: http://localhost:5173" -ForegroundColor Yellow
Write-Host " - Backend:  http://localhost:8080" -ForegroundColor Yellow
Write-Host " - Neo4j:    http://localhost:7474" -ForegroundColor Yellow
Write-Host "========================================" -ForegroundColor Green
