$ErrorActionPreference = "Stop"

$gateway = "http://localhost:8080"
$eureka = "http://localhost:8761/eureka/apps"
$runId = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()

function Assert-Condition($Condition, $Message) {
    if (-not $Condition) {
        throw "E2E ASSERTION FAILED: $Message"
    }
}

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Url,
        [object]$Body = $null,
        [string]$Token = $null
    )
    $headers = @{}
    if ($Token) {
        $headers["Authorization"] = "Bearer $Token"
    }
    $params = @{
        Method      = $Method
        Uri         = $Url
        Headers     = $headers
        ContentType = "application/json"
    }
    if ($null -ne $Body) {
        $params["Body"] = ($Body | ConvertTo-Json -Depth 5)
    }
    try {
        $resp = Invoke-WebRequest @params -UseBasicParsing
        $parsed = $null
        if ($resp.Content -and ($resp.Content.TrimStart().StartsWith("{") -or $resp.Content.TrimStart().StartsWith("["))) {
            $parsed = $resp.Content | ConvertFrom-Json
        }
        else {
            $parsed = $resp.Content
        }
        return @{ Status = [int]$resp.StatusCode; Body = $parsed; Raw = $resp.Content }
    }
    catch {
        $webResp = $_.Exception.Response
        if ($null -eq $webResp) { throw }
        $status = [int]$webResp.StatusCode
        $reader = New-Object System.IO.StreamReader($webResp.GetResponseStream())
        $raw = $reader.ReadToEnd()
        $parsed = $null
        if ($raw -and ($raw.TrimStart().StartsWith("{") -or $raw.TrimStart().StartsWith("["))) {
            $parsed = $raw | ConvertFrom-Json
        }
        else {
            $parsed = $raw
        }
        return @{ Status = $status; Body = $parsed; Raw = $raw }
    }
}

Write-Host "=== 1. Checking Eureka Service Registry ===" -ForegroundColor Cyan
$eurekaResp = Invoke-RestMethod -Uri $eureka -Headers @{ Accept = "application/json" }
$registered = @{}
foreach ($app in $eurekaResp.applications.application) {
    $registered[$app.name] = $app.instance.status
    Write-Host ("  - {0}: {1}" -f $app.name, $app.instance.status)
}
foreach ($svc in @("API-GATEWAY", "AUTH-SERVICE", "USER-SERVICE", "RIDE-SERVICE", "PAYMENT-SERVICE")) {
    Assert-Condition ($registered[$svc] -eq "UP") "$svc must be UP in Eureka"
}

Write-Host "`n=== 2. Verifying Validation Enforcement via API Gateway ===" -ForegroundColor Cyan
$invalidReg = Invoke-Api -Method "POST" -Url "$gateway/api/auth/register" -Body @{
    name     = ""
    email    = "not-an-email"
    password = "12"
    role     = "ADMIN"
}
Assert-Condition ($invalidReg.Status -eq 400) "Expected 400 on invalid register, got $($invalidReg.Status)"
Assert-Condition ($invalidReg.Body.error -eq "Validation failed") "Expected 'Validation failed' message"
Write-Host "  - Invalid registration rejected with HTTP 400 and fieldErrors: $($invalidReg.Raw)"

Write-Host "`n=== 3. Registering Driver and Passenger (Auth -> User Feign Sync) ===" -ForegroundColor Cyan
$driverEmail = "driver.$runId@urbanglide.test"
$passengerEmail = "passenger.$runId@urbanglide.test"

$regDriver = Invoke-Api -Method "POST" -Url "$gateway/api/auth/register" -Body @{
    name     = "Alice Driver"
    email    = $driverEmail
    phone    = "+919876543210"
    password = "Password123"
    role     = "DRIVER"
}
Assert-Condition ($regDriver.Status -eq 200) "Driver register failed: $($regDriver.Raw)"
$driverAuthId = $regDriver.Body.id
Write-Host "  - Registered Driver authUserId=$driverAuthId ($driverEmail)"

$regPassenger = Invoke-Api -Method "POST" -Url "$gateway/api/auth/register" -Body @{
    name     = "Bob Passenger"
    email    = $passengerEmail
    phone    = "+919111222333"
    password = "Password123"
    role     = "PASSENGER"
}
Assert-Condition ($regPassenger.Status -eq 200) "Passenger register failed: $($regPassenger.Raw)"
$passengerAuthId = $regPassenger.Body.id
Write-Host "  - Registered Passenger authUserId=$passengerAuthId ($passengerEmail)"

Write-Host "`n=== 4. Authenticating and Fetching Profiles ===" -ForegroundColor Cyan
$loginDriver = Invoke-Api -Method "POST" -Url "$gateway/api/auth/login" -Body @{
    email    = $driverEmail
    password = "Password123"
}
Assert-Condition ($loginDriver.Status -eq 200) "Driver login failed"
$driverToken = $loginDriver.Body.token

$loginPassenger = Invoke-Api -Method "POST" -Url "$gateway/api/auth/login" -Body @{
    email    = $passengerEmail
    password = "Password123"
}
Assert-Condition ($loginPassenger.Status -eq 200) "Passenger login failed"
$passengerToken = $loginPassenger.Body.token

$unauthProfile = Invoke-Api -Method "GET" -Url "$gateway/api/users/profile"
Assert-Condition ($unauthProfile.Status -eq 401) "Expected 401 without token, got $($unauthProfile.Status)"

$passengerProfile = Invoke-Api -Method "GET" -Url "$gateway/api/users/profile" -Token $passengerToken
Assert-Condition ($passengerProfile.Status -eq 200) "Failed to fetch passenger profile"
$passengerProfileId = $passengerProfile.Body.id
Write-Host "  - Unauthenticated profile blocked (401); Passenger profileId=$passengerProfileId retrieved via JWT"

Write-Host "`n=== 5. Creating Scheduled Ride & Role Authorization Check ===" -ForegroundColor Cyan
$forbiddenRide = Invoke-Api -Method "POST" -Url "$gateway/api/rides" -Token $passengerToken -Body @{
    driverId       = $passengerAuthId
    pickupLocation = "HitechCity-$runId"
    dropLocation   = "Airport-$runId"
    rideDate       = "2026-12-15"
    rideTime       = "09:00"
    availableSeats = 2
    price          = 450.0
}
Assert-Condition ($forbiddenRide.Status -eq 403) "Passenger ride creation should return 403, got $($forbiddenRide.Status)"

$createRide = Invoke-Api -Method "POST" -Url "$gateway/api/rides" -Token $driverToken -Body @{
    driverId       = $driverAuthId
    pickupLocation = "HitechCity-$runId"
    dropLocation   = "Airport-$runId"
    rideDate       = "2026-12-15"
    rideTime       = "09:00"
    availableSeats = 2
    price          = 450.0
}
Assert-Condition ($createRide.Status -eq 200) "Create ride failed: $($createRide.Raw)"
$rideId = $createRide.Body.id
Write-Host "  - Passenger blocked (403); Driver created Ride ID=$rideId with 2 seats (status=$($createRide.Body.status))"

$searchRes = Invoke-Api -Method "GET" -Url "$gateway/api/rides/search?pickupLocation=HitechCity-$runId&dropLocation=Airport-$runId"
Assert-Condition ($searchRes.Status -eq 200 -and $searchRes.Body.Count -eq 1) "Ride search failed"
Write-Host "  - Ride search returned Ride ID=$($searchRes.Body[0].id)"

Write-Host "`n=== 6. Booking, Driver Cross-Service Name Lookup, Accept (FULL), and Cancel (Restore) ===" -ForegroundColor Cyan
$createBooking = Invoke-Api -Method "POST" -Url "$gateway/api/bookings" -Token $passengerToken -Body @{
    rideId      = $rideId
    passengerId = $passengerProfileId
    seatsBooked = 2
}
Assert-Condition ($createBooking.Status -eq 200 -and $createBooking.Body.status -eq "PENDING") "Booking creation failed: $($createBooking.Raw)"
$bookingId = $createBooking.Body.id
$bookingOtp = $createBooking.Body.otp
Assert-Condition ($createBooking.Body.totalPrice -eq 900.0) "Expected totalPrice 900.0"
Assert-Condition (-not [string]::IsNullOrWhiteSpace($bookingOtp)) "Expected 4-digit OTP on booking"
Write-Host "  - Booking ID=$bookingId created (status=PENDING, totalPrice=$($createBooking.Body.totalPrice), otp=$bookingOtp)"

$driverBookings = Invoke-Api -Method "GET" -Url "$gateway/api/bookings/driver" -Token $driverToken
Assert-Condition ($driverBookings.Status -eq 200) "Get driver bookings failed"
$matchedBooking = $driverBookings.Body | Where-Object { $_.id -eq $bookingId } | Select-Object -First 1
Assert-Condition ($matchedBooking.passengerName -eq "Bob Passenger") "Expected passengerName 'Bob Passenger', got '$($matchedBooking.passengerName)'"
Write-Host "  - Driver bookings resolved passengerName='$($matchedBooking.passengerName)' via Feign+JWT"

$wrongOtpBooking = Invoke-Api -Method "PUT" -Url "$gateway/api/bookings/$bookingId/accept?otp=0000" -Token $driverToken
Assert-Condition ($wrongOtpBooking.Status -eq 400) "Wrong booking OTP should return 400, got $($wrongOtpBooking.Status)"

$acceptBooking = Invoke-Api -Method "PUT" -Url "$gateway/api/bookings/$bookingId/accept?otp=$bookingOtp" -Token $driverToken
Assert-Condition ($acceptBooking.Status -eq 200 -and $acceptBooking.Body.status -eq "CONFIRMED") "Accept booking with OTP failed: $($acceptBooking.Raw)"
$rideAfterAccept = Invoke-Api -Method "GET" -Url "$gateway/api/rides/$rideId"
Assert-Condition ($rideAfterAccept.Body.availableSeats -eq 0 -and $rideAfterAccept.Body.status -eq "FULL") "Ride should be FULL with 0 seats"
Write-Host "  - Wrong OTP rejected (400); Booking accepted with OTP $bookingOtp (CONFIRMED) -> Ride seats=0, status=FULL"

$cancelBooking = Invoke-Api -Method "PUT" -Url "$gateway/api/bookings/$bookingId/cancel" -Token $passengerToken
Assert-Condition ($cancelBooking.Status -eq 200 -and $cancelBooking.Body.status -eq "CANCELLED") "Cancel booking failed"
$rideAfterCancel = Invoke-Api -Method "GET" -Url "$gateway/api/rides/$rideId"
Assert-Condition ($rideAfterCancel.Body.availableSeats -eq 2 -and $rideAfterCancel.Body.status -eq "AVAILABLE") "Ride seats should restore to 2 AVAILABLE"
Write-Host "  - Booking cancelled (CANCELLED) -> Ride seats restored to 2, status=AVAILABLE"

Write-Host "`n=== 7. Instant Ride Request & Haversine Nearby Driver Matching ===" -ForegroundColor Cyan
$locUpdate = Invoke-Api -Method "PUT" -Url "$gateway/api/ride-requests/driver-location?driverId=$driverAuthId&latitude=17.3880&longitude=78.4870&online=true&available=true" -Token $driverToken
Assert-Condition ($locUpdate.Status -eq 200) "Driver location update failed: $($locUpdate.Raw)"

$nearby = Invoke-Api -Method "GET" -Url "$gateway/api/ride-requests/nearby?latitude=17.3850&longitude=78.4867" -Token $passengerToken
Assert-Condition ($nearby.Status -eq 200) "Nearby lookup failed"
$foundDriver = $nearby.Body | Where-Object { $_.driverId -eq $driverAuthId }
Assert-Condition ($null -ne $foundDriver) "Registered driver $driverAuthId not found in nearby drivers"
Write-Host "  - Nearby drivers lookup matched Driver ID=$driverAuthId"

$instantReq = Invoke-Api -Method "POST" -Url "$gateway/api/ride-requests?passengerId=$passengerProfileId" -Token $passengerToken -Body @{
    pickupLatitude       = 17.3850
    pickupLongitude      = 78.4867
    destinationLatitude  = 17.4400
    destinationLongitude = 78.3489
    distanceKm           = 15.2
    estimatedFare        = 310.0
}
Assert-Condition ($instantReq.Status -eq 200 -and $instantReq.Body.status -eq "SEARCHING") "Instant ride request creation failed: $($instantReq.Raw)"
$instantReqId = $instantReq.Body.id
$instantOtp = $instantReq.Body.otp
Assert-Condition (-not [string]::IsNullOrWhiteSpace($instantOtp)) "Expected 4-digit OTP on instant ride request"

$wrongOtpReq = Invoke-Api -Method "POST" -Url "$gateway/api/ride-requests/$instantReqId/accept?driverId=$driverAuthId&otp=0000" -Token $driverToken
Assert-Condition ($wrongOtpReq.Status -eq 400) "Wrong instant OTP should return 400, got $($wrongOtpReq.Status)"

$acceptReq = Invoke-Api -Method "POST" -Url "$gateway/api/ride-requests/$instantReqId/accept?driverId=$driverAuthId&otp=$instantOtp" -Token $driverToken
Assert-Condition ($acceptReq.Status -eq 200 -and $acceptReq.Body.status -eq "DRIVER_ACCEPTED") "Instant ride request accept with OTP failed: $($acceptReq.Raw)"
Write-Host "  - Instant RideRequest ID=$instantReqId accepted with OTP $instantOtp by Driver ID=$driverAuthId (status=$($acceptReq.Body.status))"

Write-Host "`n=== 8. Payment Service (Razorpay Order, Signature Verify & Auto-Refund on Cancel) ===" -ForegroundColor Cyan
$payOrder = Invoke-Api -Method "POST" -Url "$gateway/api/payments/orders" -Token $passengerToken -Body @{
    referenceType  = "BOOKING"
    passengerId    = $passengerProfileId
    passengerName  = "Bob Passenger"
    passengerEmail = $passengerEmail
    driverId       = $driverAuthId
    amount         = 450.0
    paymentMethod  = "UPI"
    routeSummary   = "HitechCity-$runId -> Airport-$runId"
}
Assert-Condition ($payOrder.Status -eq 200 -and $payOrder.Body.transaction.status -eq "CREATED") "Payment order creation failed: $($payOrder.Raw)"
$txId = $payOrder.Body.transaction.id
$rzOrderId = $payOrder.Body.transaction.razorpayOrderId

$badSig = Invoke-Api -Method "POST" -Url "$gateway/api/payments/verify" -Token $passengerToken -Body @{
    razorpayOrderId   = $rzOrderId
    razorpayPaymentId = "pay_bad"
    razorpaySignature = "invalid_sig"
}
Assert-Condition ($badSig.Status -eq 400) "Tampered signature should return 400, got $($badSig.Status)"

if ($payOrder.Body.gatewayMode -eq "RAZORPAY_TEST") {
    Assert-Condition ($payOrder.Body.razorpayCheckoutEnabled -eq $true) "Expected razorpayCheckoutEnabled=true in RAZORPAY_TEST mode"
    Assert-Condition ($rzOrderId.StartsWith("order_") -and -not $rzOrderId.StartsWith("order_sbx_")) "Expected real Razorpay order ID, got $rzOrderId"
    $cashOrder = Invoke-Api -Method "POST" -Url "$gateway/api/payments/orders" -Token $passengerToken -Body @{
        referenceType  = "BOOKING"
        passengerId    = $passengerProfileId
        passengerName  = "Bob Passenger"
        passengerEmail = $passengerEmail
        driverId       = $driverAuthId
        amount         = 450.0
        paymentMethod  = "CASH"
        routeSummary   = "HitechCity-$runId -> Airport-$runId"
    }
    Assert-Condition ($cashOrder.Status -eq 200 -and $cashOrder.Body.transaction.status -eq "CASH_ON_RIDE") "Cash payment record failed"
    Write-Host "  - Live Razorpay Test Order created ($rzOrderId, key=$($payOrder.Body.razorpayKeyId)); tampered sig rejected (400); Cash TX ID=$($cashOrder.Body.transaction.id) recorded"
}
else {
    $paidTx = Invoke-Api -Method "POST" -Url "$gateway/api/payments/sandbox/complete/${txId}?paymentMethod=UPI" -Token $passengerToken
    Assert-Condition ($paidTx.Status -eq 200 -and $paidTx.Body.status -eq "PAID") "Payment verification failed: $($paidTx.Raw)"

    $paidBooking = Invoke-Api -Method "POST" -Url "$gateway/api/bookings" -Token $passengerToken -Body @{
        rideId               = $rideId
        passengerId          = $passengerProfileId
        seatsBooked          = 1
        paymentTransactionId = $txId
        paymentMethod        = "UPI"
        paymentStatus        = "PAID"
    }
    Assert-Condition ($paidBooking.Status -eq 200) "Paid booking creation failed: $($paidBooking.Raw)"
    $paidBookingId = $paidBooking.Body.id

    $cancelledPaid = Invoke-Api -Method "PUT" -Url "$gateway/api/bookings/$paidBookingId/cancel" -Token $passengerToken
    Assert-Condition ($cancelledPaid.Status -eq 200 -and $cancelledPaid.Body.status -eq "CANCELLED") "Cancel paid booking failed"
    $txAfterCancel = Invoke-Api -Method "GET" -Url "$gateway/api/payments/$txId" -Token $passengerToken
    Assert-Condition ($txAfterCancel.Status -eq 200 -and $txAfterCancel.Body.status -eq "REFUNDED") "Expected payment tx $txId REFUNDED after cancel, got $($txAfterCancel.Body.status)"
    Write-Host "  - Payment TX ID=$txId ($rzOrderId) paid via UPI & auto-refunded ($($txAfterCancel.Body.refundId)) on booking cancel"
}

Write-Host "`nALL END-TO-END CHECKS PASSED SUCCESSFULLY!" -ForegroundColor Green
