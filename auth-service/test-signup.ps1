# ==============================
# Test Auth Service - Signup API
# ==============================

Write-Host "=== Testing Auth Service Signup ===" -ForegroundColor Cyan
Write-Host ""

# ------------------------------
# Step 1: Login
# ------------------------------
Write-Host "Step 1: Logging in as admin..." -ForegroundColor Yellow

$loginBody = @{
    email    = "admin@webtrak.com"
    password = "Admin@123"
} | ConvertTo-Json

$loginParams = @{
    Uri         = "http://localhost:8087/api/auth/login"
    Method      = "POST"
    ContentType = "application/json"
    Body        = $loginBody
}

$loginResponse = Invoke-RestMethod @loginParams
$token = $loginResponse.token

Write-Host "[OK] Login successful!" -ForegroundColor Green
Write-Host "Token (partial): $($token.Substring(0,50))..." -ForegroundColor Gray
Write-Host ""

# ------------------------------
# Step 2: Signup
# ------------------------------
Write-Host "Step 2: Creating new user via signup..." -ForegroundColor Yellow

try {
    $signupBody = @{
        employeeId = "EMP1"
        email      = "john@gmail.com"
        password   = "Password@123"
        firstName  = "John"
        lastName   = "Doe"
        userType   = "EMPLOYEE"
        phone      = "1234567890"
        department = "IT"
        designation= "Dev"
    } | ConvertTo-Json

    $headers = @{
        Authorization = "Bearer $token"
        Accept        = "application/json"
    }

    $signupParams = @{
        Uri         = "http://localhost:8087/api/auth/signup"
        Method      = "POST"
        ContentType = "application/json"
        Headers     = $headers
        Body        = $signupBody
    }

    $signupResponse = Invoke-RestMethod @signupParams

    Write-Host "[OK] Signup successful!" -ForegroundColor Green
    Write-Host "Response:" -ForegroundColor Cyan
    $signupResponse | ConvertTo-Json -Depth 10
}
catch {
    Write-Host "[ERROR] Signup failed!" -ForegroundColor Red
    Write-Host "Message: $($_.Exception.Message)" -ForegroundColor Red

    if ($_.ErrorDetails.Message) {
        Write-Host "Details:" -ForegroundColor Red
        Write-Host $_.ErrorDetails.Message -ForegroundColor Red
    }
}

Write-Host ""
Write-Host "=== Test Complete ===" -ForegroundColor Cyan
