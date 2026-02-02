# ==============================
# Test Auth Service - Logout with Token Blacklist
# ==============================

Write-Host "=== Testing Token Blacklist on Logout ===" -ForegroundColor Cyan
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
# Step 2: Test Token Works (Before Logout)
# ------------------------------
Write-Host "Step 2: Testing token works BEFORE logout (using signup endpoint)..." -ForegroundColor Yellow

$testHeaders = @{
    Authorization = "Bearer $token"
    Accept        = "application/json"
}

$testBody = @{
    employeeId  = "TEST1"
    email       = "test@example.com"
    password    = "Test@123"
    firstName   = "Test"
    lastName    = "User"
    userType    = "EMPLOYEE"
} | ConvertTo-Json

$testParams = @{
    Uri         = "http://localhost:8087/api/auth/signup"
    Method      = "POST"
    ContentType = "application/json"
    Headers     = $testHeaders
    Body        = $testBody
}

try {
    $testResponse = Invoke-RestMethod @testParams -ErrorAction Stop
    Write-Host "[OK] Token is VALID and working before logout" -ForegroundColor Green
} catch {
    $statusCode = $_.Exception.Response.StatusCode.value__
    if ($statusCode -eq 403) {
        Write-Host "[WARNING] Token rejected (403) - might be invalid or missing ADMIN role" -ForegroundColor Yellow
    } else {
        Write-Host "[ERROR] Token test failed: $($_.Exception.Message)" -ForegroundColor Red
    }
}

Write-Host ""

# ------------------------------
# Step 3: Logout
# ------------------------------
Write-Host "Step 3: Logging out (token will be blacklisted)..." -ForegroundColor Yellow

$logoutHeaders = @{
    Authorization = "Bearer $token"
}

$logoutParams = @{
    Uri     = "http://localhost:8087/api/auth/logout"
    Method  = "POST"
    Headers = $logoutHeaders
}

try {
    $logoutResponse = Invoke-RestMethod @logoutParams
    Write-Host "[OK] Logout successful!" -ForegroundColor Green
    Write-Host "Response:" -ForegroundColor Cyan
    $logoutResponse | ConvertTo-Json -Depth 10
} catch {
    Write-Host "[ERROR] Logout failed: $($_.Exception.Message)" -ForegroundColor Red
}

Write-Host ""

# ------------------------------
# Step 4: Try to Use Token After Logout (Should Fail)
# ------------------------------
Write-Host "Step 4: Attempting to use token AFTER logout (should fail)..." -ForegroundColor Yellow

$signupBody = @{
    employeeId  = "EMP2"
    email       = "test@gmail.com"
    password    = "Password@123"
    firstName   = "Test"
    lastName    = "User"
    userType    = "EMPLOYEE"
    phone       = "1234567890"
    department  = "IT"
    designation = "Tester"
} | ConvertTo-Json

$signupHeaders = @{
    Authorization = "Bearer $token"
    Accept        = "application/json"
}

$signupParams = @{
    Uri         = "http://localhost:8087/api/auth/signup"
    Method      = "POST"
    ContentType = "application/json"
    Headers     = $signupHeaders
    Body        = $signupBody
}

try {
    $signupResponse = Invoke-RestMethod @signupParams
    Write-Host "[WARNING] Signup succeeded with blacklisted token!" -ForegroundColor Yellow
    Write-Host "This means token blacklist is not working properly." -ForegroundColor Yellow
} catch {
    $statusCode = $_.Exception.Response.StatusCode.value__
    if ($statusCode -eq 401 -or $statusCode -eq 403) {
        Write-Host "[OK] Signup rejected (401/403) - blacklist is working!" -ForegroundColor Green
    } else {
        Write-Host "[ERROR] Unexpected error: $($_.Exception.Message)" -ForegroundColor Red
    }
}

Write-Host ""
Write-Host "=== Test Complete ===" -ForegroundColor Cyan
Write-Host ""
Write-Host "Expected Results:" -ForegroundColor Yellow
Write-Host "  - Token should be VALID before logout" -ForegroundColor Gray
Write-Host "  - Token should be INVALID after logout" -ForegroundColor Gray
Write-Host "  - API calls with blacklisted token should be rejected" -ForegroundColor Gray

