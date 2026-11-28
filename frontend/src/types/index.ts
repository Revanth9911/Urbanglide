export type UserRole = 'PASSENGER' | 'DRIVER';

export interface LoginResponse {
  token: string;
  name: string;
  email: string;
  role: UserRole;
}

export interface RegisterPayload {
  name: string;
  email: string;
  phone: string;
  password: string;
  role: UserRole;
  gender?: string;
  city?: string;
  vehicleModel?: string;
  vehicleNumber?: string;
}

export interface UserProfile {
  id: number;
  authUserId: number;
  name: string;
  email: string;
  phone?: string | null;
  profileImage?: string | null;
  role: UserRole;
  rating?: number | null;
  gender?: string | null;
  city?: string | null;
  vehicleModel?: string | null;
  vehicleNumber?: string | null;
  bio?: string | null;
}

export interface ProfileUpdatePayload {
  name: string;
  phone?: string;
  gender?: string;
  city?: string;
  vehicleModel?: string;
  vehicleNumber?: string;
  bio?: string;
}

export interface Ride {
  id?: number;
  driverId: number;
  pickupLocation: string;
  dropLocation: string;
  rideDate: string;
  rideTime: string;
  availableSeats: number;
  price: number;
  status?: string;
}

export interface Booking {
  id: number;
  rideId: number;
  passengerId: number;
  seatsBooked: number;
  totalPrice: number;
  status: string;
  otp?: string | null;
  paymentTransactionId?: number | null;
  paymentMethod?: string | null;
  paymentStatus?: string | null;
}

export interface DriverBookingResponse {
  id: number;
  rideId: number;
  passengerId: number;
  passengerName: string;
  passengerPhone?: string | null;
  passengerGender?: string | null;
  passengerProfileImage?: string | null;
  passengerRating?: number | null;
  pickupLocation?: string | null;
  dropLocation?: string | null;
  rideDate?: string | null;
  rideTime?: string | null;
  seatsBooked: number;
  totalPrice: number;
  status: string;
  paymentMethod?: string | null;
  paymentStatus?: string | null;
}

export interface RideRequest {
  id?: number;
  passengerId?: number;
  passengerName?: string | null;
  passengerPhone?: string | null;
  pickupLatitude: number;
  pickupLongitude: number;
  destinationLatitude: number;
  destinationLongitude: number;
  pickupAddress?: string | null;
  dropAddress?: string | null;
  vehicleType?: string | null;
  otp?: string | null;
  distanceKm?: number;
  estimatedFare?: number;
  status?: string;
  acceptedDriverId?: number | null;
  acceptedDriverName?: string | null;
  acceptedDriverPhone?: string | null;
  acceptedVehicleInfo?: string | null;
  paymentTransactionId?: number | null;
  paymentMethod?: string | null;
  paymentStatus?: string | null;
  createdAt?: string;
}

export interface GatewayConfig {
  keyId: string;
  gatewayMode: string;
  currency: string;
  razorpayCheckoutEnabled: boolean;
}

export interface PaymentTransaction {
  id: number;
  referenceType: 'BOOKING' | 'INSTANT_RIDE';
  referenceId?: number | null;
  passengerId: number;
  passengerName?: string | null;
  passengerEmail?: string | null;
  driverId?: number | null;
  amount: number;
  currency: string;
  paymentMethod: string;
  gatewayMode: string;
  status: string;
  razorpayOrderId?: string | null;
  razorpayPaymentId?: string | null;
  refundId?: string | null;
  refundReason?: string | null;
  receiptNumber?: string | null;
  routeSummary?: string | null;
  createdAt?: string;
  paidAt?: string | null;
  refundedAt?: string | null;
}

export interface PaymentOrderResponse {
  transaction: PaymentTransaction;
  razorpayKeyId: string;
  gatewayMode: string;
  razorpayCheckoutEnabled: boolean;
  amountInPaise: number;
  currency: string;
}

export interface DriverLocation {
  driverId: number;
  latitude: number;
  longitude: number;
  online: boolean;
  available: boolean;
  updatedAt?: string;
}

export interface DecodedJwt {
  sub?: string;
  role?: string;
  iat?: number;
  exp?: number;
}
