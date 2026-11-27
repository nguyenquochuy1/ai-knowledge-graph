Write-Host "Starting Neo4j and Ollama containers..."
docker-compose up -d

Write-Host "Waiting for Ollama to start..."
Start-Sleep -Seconds 5

Write-Host "Pulling qwen2.5:7b model (this may take a while)..."
docker exec aikg-ollama ollama pull qwen2.5:7b

Write-Host "Setup complete!"
Write-Host "Neo4j is available at http://localhost:7474 (neo4j / aikg2024)"
Write-Host "Ollama is running on port 11434"
