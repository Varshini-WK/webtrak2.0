#!/bin/bash
# Auth Service Testing Script (Bash/Linux/Mac)

BASE_URL="http://localhost:8087"
ADMIN_EMAIL="admin@webtrak.com"
ADMIN_PASSWORD="Admin@123"

echo "=== Testing Auth Service Flow ==="

# Step 1: Login
echo ""
echo "1. Testing Login..."
LOGIN_RESPONSE=$(curl -s -X POST "$BASE_URL/api/auth/login" \
  -H "Content-Type: application/json" \
  -d "{
    \"email\": \"$ADMIN_EMAIL\",
    \"password\": \"$ADMIN_PASSWORD\"
  }")

TOKEN=$(echo $LOGIN_RESPONSE | grep -o '"token":"[^"]*' | cut -d'"' -f4)

if [ -z "$TOKEN" ]; then
  echo "Login failed!"
  echo "Response: $LOGIN_RESPONSE"
  exit 1
fi

echo "Login successful! Token: ${TOKEN:0:50}..."
echo "Response: $LOGIN_RESPONSE"

# Step 2: Validate Token
echo ""
echo "2. Testing Token Validation..."
VALIDATE_RESPONSE=$(curl -s -X GET "$BASE_URL/api/auth/validate" \
  -H "Authorization: Bearer $TOKEN")
echo "Validation response: $VALIDATE_RESPONSE"

# Step 3: Test Signup WITHOUT Token (should fail)
echo ""
echo "3. Testing Signup WITHOUT token (should fail)..."
RANDOM_ID=$((RANDOM % 9000 + 1000))
SIGNUP_RESPONSE=$(curl -s -w "\nHTTP_CODE:%{http_code}" -X POST "$BASE_URL/api/auth/signup" \
  -H "Content-Type: application/json" \
  -d "{
    \"employeeId\": \"TEST$RANDOM_ID\",
    \"email\": \"testuser$RANDOM_ID@webtrak.com\",
    \"password\": \"Test@123\",
    \"firstName\": \"Test\",
    \"lastName\": \"User\",
    \"userType\": \"EMPLOYEE\"
  }")

HTTP_CODE=$(echo "$SIGNUP_RESPONSE" | grep "HTTP_CODE" | cut -d: -f2)
if [ "$HTTP_CODE" = "401" ] || [ "$HTTP_CODE" = "403" ]; then
  echo "Expected failure (HTTP $HTTP_CODE): Signup without token correctly rejected"
else
  echo "Unexpected response (HTTP $HTTP_CODE): $SIGNUP_RESPONSE"
fi

# Step 4: Test Signup WITH ADMIN Token (should succeed)
echo ""
echo "4. Testing Signup with ADMIN token (should succeed)..."
RANDOM_ID=$((RANDOM % 9000 + 1000))
SIGNUP_RESPONSE=$(curl -s -X POST "$BASE_URL/api/auth/signup" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d "{
    \"employeeId\": \"TEST$RANDOM_ID\",
    \"email\": \"testuser$RANDOM_ID@webtrak.com\",
    \"password\": \"Test@123\",
    \"firstName\": \"Test\",
    \"lastName\": \"User\",
    \"userType\": \"EMPLOYEE\",
    \"department\": \"Testing\",
    \"designation\": \"Tester\"
  }")

if echo "$SIGNUP_RESPONSE" | grep -q "userId"; then
  echo "Signup successful!"
  echo "Response: $SIGNUP_RESPONSE"
else
  echo "Signup failed: $SIGNUP_RESPONSE"
fi

# Step 5: Logout
echo ""
echo "5. Testing Logout..."
LOGOUT_RESPONSE=$(curl -s -X POST "$BASE_URL/api/auth/logout" \
  -H "Authorization: Bearer $TOKEN")
echo "Logout response: $LOGOUT_RESPONSE"

echo ""
echo "=== Testing Complete ==="

