# MicroGrid API Test Script
# 微网控制系统接口测试脚本

$baseUrl = "http://localhost:8080/api"
$token = ""
$passed = 0
$failed = 0

function Write-TestResult {
    param($name, $success, $message)
    if ($success) {
        Write-Host "[PASS] $name" -ForegroundColor Green
        $script:passed++
    } else {
        Write-Host "[FAIL] $name - $message" -ForegroundColor Red
        $script:failed++
    }
}

function Invoke-Api {
    param($method, $endpoint, $body = $null, $useAuth = $true)
    $headers = @{ "Content-Type" = "application/json" }
    if ($useAuth -and $script:token) {
        $headers["Authorization"] = "Bearer $($script:token)"
    }
    try {
        $params = @{
            Uri = "$baseUrl$endpoint"
            Method = $method
            Headers = $headers
            ContentType = "application/json"
        }
        if ($body) {
            $params["Body"] = ($body | ConvertTo-Json -Depth 10)
        }
        $response = Invoke-RestMethod @params
        return @{ Success = $true; Data = $response }
    } catch {
        return @{ Success = $false; Error = $_.Exception.Message }
    }
}

Write-Host "`n========================================" -ForegroundColor Cyan
Write-Host "  MicroGrid API Test Suite" -ForegroundColor Cyan
Write-Host "========================================`n" -ForegroundColor Cyan

# ==================== 1. Auth API ====================
Write-Host "--- Auth API Tests ---" -ForegroundColor Yellow

$loginResult = Invoke-Api -method "POST" -endpoint "/auth/login" -body @{username="admin"; password="admin123"} -useAuth $false
if ($loginResult.Success -and $loginResult.Data.code -eq 200) {
    $script:token = $loginResult.Data.data.token
    Write-TestResult "POST /auth/login (admin)" $true
} else {
    Write-TestResult "POST /auth/login (admin)" $false $loginResult.Error
}

$wrongLogin = Invoke-Api -method "POST" -endpoint "/auth/login" -body @{username="admin"; password="wrong"} -useAuth $false
Write-TestResult "POST /auth/login (wrong password)" ($wrongLogin.Data.code -ne 200) "Should reject"

# ==================== 2. User API ====================
Write-Host "`n--- User API Tests ---" -ForegroundColor Yellow

$userList = Invoke-Api -method "GET" -endpoint "/users?page=1&size=10"
Write-TestResult "GET /users (list)" ($userList.Success -and $userList.Data.code -eq 200)

# ==================== 3. PV System API ====================
Write-Host "`n--- PV System API Tests ---" -ForegroundColor Yellow

$pvSystems = Invoke-Api -method "GET" -endpoint "/pv/systems"
Write-TestResult "GET /pv/systems" ($pvSystems.Success -and $pvSystems.Data.code -eq 200)

$pvRealtime = Invoke-Api -method "GET" -endpoint "/pv/data/realtime"
Write-TestResult "GET /pv/data/realtime" ($pvRealtime.Success -and $pvRealtime.Data.code -eq 200)

# ==================== 4. Wind System API ====================
Write-Host "`n--- Wind System API Tests ---" -ForegroundColor Yellow

$windSystems = Invoke-Api -method "GET" -endpoint "/wind/systems"
Write-TestResult "GET /wind/systems" ($windSystems.Success -and $windSystems.Data.code -eq 200)

$windRealtime = Invoke-Api -method "GET" -endpoint "/wind/data/realtime"
Write-TestResult "GET /wind/data/realtime" ($windRealtime.Success -and $windRealtime.Data.code -eq 200)

# ==================== 5. Battery System API ====================
Write-Host "`n--- Battery System API Tests ---" -ForegroundColor Yellow

$batterySystems = Invoke-Api -method "GET" -endpoint "/battery/systems"
Write-TestResult "GET /battery/systems" ($batterySystems.Success -and $batterySystems.Data.code -eq 200)

$batteryRealtime = Invoke-Api -method "GET" -endpoint "/battery/data/realtime"
Write-TestResult "GET /battery/data/realtime" ($batteryRealtime.Success -and $batteryRealtime.Data.code -eq 200)

# ==================== 6. Load System API ====================
Write-Host "`n--- Load System API Tests ---" -ForegroundColor Yellow

$loads = Invoke-Api -method "GET" -endpoint "/loads"
Write-TestResult "GET /loads (list)" ($loads.Success -and $loads.Data.code -eq 200)

$loadRealtime = Invoke-Api -method "GET" -endpoint "/loads/data/realtime"
Write-TestResult "GET /loads/data/realtime" ($loadRealtime.Success -and $loadRealtime.Data.code -eq 200)

# ==================== 7. Grid Control API ====================
Write-Host "`n--- Grid Control API Tests ---" -ForegroundColor Yellow

$gridStatus = Invoke-Api -method "GET" -endpoint "/grid/status"
Write-TestResult "GET /grid/status" ($gridStatus.Success -and $gridStatus.Data.code -eq 200)

# ==================== 8. Grid Export API ====================
Write-Host "`n--- Grid Export API Tests ---" -ForegroundColor Yellow

$exportConfig = Invoke-Api -method "GET" -endpoint "/grid/export/config"
Write-TestResult "GET /grid/export/config" ($exportConfig.Success -and $exportConfig.Data.code -eq 200)

$currentPrices = Invoke-Api -method "GET" -endpoint "/grid/prices/current"
Write-TestResult "GET /grid/prices/current" ($currentPrices.Success -and $currentPrices.Data.code -eq 200)

$revenueStats = Invoke-Api -method "GET" -endpoint "/grid/revenue/statistics"
Write-TestResult "GET /grid/revenue/statistics" ($revenueStats.Success -and $revenueStats.Data.code -eq 200)

$transactions = Invoke-Api -method "GET" -endpoint "/grid/transactions?limit=10"
Write-TestResult "GET /grid/transactions" ($transactions.Success -and $transactions.Data.code -eq 200)

$priceCurve = Invoke-Api -method "GET" -endpoint "/grid/prices/curve"
Write-TestResult "GET /grid/prices/curve" ($priceCurve.Success -and $priceCurve.Data.code -eq 200)

# ==================== 9. Strategy API ====================
Write-Host "`n--- Strategy API Tests ---" -ForegroundColor Yellow

$strategies = Invoke-Api -method "GET" -endpoint "/strategies"
Write-TestResult "GET /strategies (list)" ($strategies.Success -and $strategies.Data.code -eq 200)

$activeStrategy = Invoke-Api -method "GET" -endpoint "/strategies/active"
Write-TestResult "GET /strategies/active" ($activeStrategy.Success -and $activeStrategy.Data.code -eq 200)

# ==================== 10. Alarm API ====================
Write-Host "`n--- Alarm API Tests ---" -ForegroundColor Yellow

$alarms = Invoke-Api -method "GET" -endpoint "/alarms?page=1&size=10"
Write-TestResult "GET /alarms (list)" ($alarms.Success -and $alarms.Data.code -eq 200)

$alarmStats = Invoke-Api -method "GET" -endpoint "/alarms/statistics"
Write-TestResult "GET /alarms/statistics" ($alarmStats.Success -and $alarmStats.Data.code -eq 200)

# ==================== 11. Dashboard API ====================
Write-Host "`n--- Dashboard API Tests ---" -ForegroundColor Yellow

$overview = Invoke-Api -method "GET" -endpoint "/dashboard/overview"
Write-TestResult "GET /dashboard/overview" ($overview.Success -and $overview.Data.code -eq 200)

$topology = Invoke-Api -method "GET" -endpoint "/dashboard/topology"
Write-TestResult "GET /dashboard/topology" ($topology.Success -and $topology.Data.code -eq 200)

$trends = Invoke-Api -method "GET" -endpoint "/dashboard/trends?type=all&hours=24"
Write-TestResult "GET /dashboard/trends" ($trends.Success -and $trends.Data.code -eq 200)

# ==================== 12. Log API ====================
Write-Host "`n--- Log API Tests ---" -ForegroundColor Yellow

$logs = Invoke-Api -method "GET" -endpoint "/logs?page=1&size=10"
Write-TestResult "GET /logs (list)" ($logs.Success -and $logs.Data.code -eq 200)

# ==================== Summary ====================
Write-Host "`n========================================" -ForegroundColor Cyan
Write-Host "  Test Summary" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "Passed: $passed" -ForegroundColor Green
Write-Host "Failed: $failed" -ForegroundColor Red
Write-Host "Total:  $($passed + $failed)" -ForegroundColor White

if ($failed -eq 0) {
    Write-Host "`nAll tests passed!" -ForegroundColor Green
} else {
    Write-Host "`nSome tests failed." -ForegroundColor Yellow
}
