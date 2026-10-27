$body = @{
    topic = "Photosynthesis"
    totalQuestions = 50
} | ConvertTo-Json

$response = Invoke-RestMethod -Uri 'http://localhost:8080/api/chat/generate' -Method Post -ContentType 'application/json' -Body $body
Write-Host "Success! Count: " $response.Count
