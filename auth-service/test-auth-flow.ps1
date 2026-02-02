# Auth Service Testing Script
# PowerShell script to test the complete authentication flow
# Admin user is auto-created on startup with these credentials

$BASE_URL = "http://localhost:8087"
$ADMIN_EMAIL = "admin@webtrak.com"
$ADMIN_PASSWORD = "Admin@123"

Write-Host "=== Testing Auth Service Flow ===" -ForegroundColor Green

# Step 1: Login
Write-Host "`n1. Testing Login..." -ForegroundColor Yellow
$loginBody = @{
    email = $ADMIN_EMAIL
    password = $ADMIN_PASSWORD
} | ConvertTo-Json

try {
    $loginResponse = Invoke-RestMethod -Uri "$BASE_URL/api/auth/login" `
        -Method Post `
        -ContentType "application/json" `
        -Body $loginBody

    $TOKEN = $loginResponse.token
    Write-Host "Login successful! Token: $($TOKEN.Substring(0, 50))..." -ForegroundColor Green
    Write-Host "User ID: $($loginResponse.userId)" -ForegroundColor Green
    Write-Host "Roles: $($loginResponse.roles -join ', ')" -ForegroundColor Green
} catch {
    Write-Host "Login failed: $($_.Exception.Message)" -ForegroundColor Red
    Write-Host "Response: $($_.Exception.Response)" -ForegroundColor Red
    exit
}

# Step 2: Validate Token
Write-Host "`n2. Testing Token Validation..." -ForegroundColor Yellow
try {
    $validateResponse = Invoke-RestMethod -Uri "$BASE_URL/api/auth/validate" `
        -Method Get `
        -Headers @{ "Authorization" = "Bearer $TOKEN" }
    Write-Host "Token is valid: $($validateResponse.valid)" -ForegroundColor Green
} catch {
    Write-Host "Token validation failed: $($_.Exception.Message)" -ForegroundColor Red
}

# Step 3: Test Signup WITHOUT Token (should fail)
Write-Host "`n3. Testing Signup WITHOUT token (should fail)..." -ForegroundColor Yellow
$signupBody = @{
    employeeId = "TEST001"
    email = "testuser@webtrak.com"
    password = "Test@123"
    firstName = "Test"
    lastName = "User"
    userType = "EMPLOYEE"
} | ConvertTo-Json

try {
    $signupResponse = Invoke-RestMethod -Uri "$BASE_URL/api/auth/signup" `
        -Method Post `
        -ContentType "application/json" `
        -Body $signupBody
    Write-Host "ERROR: Signup should have failed but succeeded!" -ForegroundColor Red
} catch {
    Write-Host "Expected failure: $($_.Exception.Message)" -ForegroundColor Green
}

# Step 4: Test Signup WITH ADMIN Token (should succeed)
Write-Host "`n4. Testing Signup with ADMIN token (should succeed)..." -ForegroundColor Yellow
$signupBody = @{
    employeeId = "TEST$(Get-Random -Minimum 1000 -Maximum 9999)"
    email = "testuser$(Get-Random -Minimum 1000 -Maximum 9999)@webtrak.com"
    password = "Test@123"
    firstName = "Test"
    lastName = "User"
    userType = "EMPLOYEE"
    department = "Testing"
    designation = "Tester"
} | ConvertTo-Json

try {
    $signupResponse = Invoke-RestMethod -Uri "$BASE_URL/api/auth/signup" `
        -Method Post `
        -ContentType "application/json" `
        -Headers @{ "Authorization" = "Bearer $TOKEN" } `
        -Body $signupBody
    Write-Host "Signup successful! User ID: $($signupResponse.userId)" -ForegroundColor Green
    Write-Host "Email: $($signupResponse.email)" -ForegroundColor Green
} catch {
    Write-Host "Signup failed: $($_.Exception.Message)" -ForegroundColor Red
    if ($_.Exception.Response) {
        $reader = New-Object System.IO.StreamReader($_.Exception.Response.GetResponseStream())
        $responseBody = $reader.ReadToEnd()
        Write-Host "Response: $responseBody" -ForegroundColor Red
    }
}

# Step 5: Logout
Write-Host "`n5. Testing Logout..." -ForegroundColor Yellow
try {
    $logoutResponse = Invoke-RestMethod -Uri "$BASE_URL/api/auth/logout" `
        -Method Post `
        -Headers @{ "Authorization" = "Bearer $TOKEN" }
    Write-Host "Logout successful!" -ForegroundColor Green
    Write-Host "Message: $($logoutResponse.message)" -ForegroundColor Green
} catch {
    Write-Host "Logout failed: $($_.Exception.Message)" -ForegroundColor Red
}

Write-Host "`n=== Testing Complete ===" -ForegroundColor Green

