import type {
  Booking,
  DecodedJwt,
  DriverBookingResponse,
  DriverLocation,
  GatewayConfig,
  LoginResponse,
  PaymentOrderResponse,
  PaymentTransaction,
  ProfileUpdatePayload,
  RegisterPayload,
  Ride,
  RideRequest,
  UserProfile,
} from '../types';

export const API_BASE_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080';

export class ApiError extends Error {
  status: number;
  fieldErrors?: Record<string, string>;

  constructor(message: string, status: number, fieldErrors?: Record<string, string>) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

export function decodeJwt(token: string): DecodedJwt | null {
  try {
    const parts = token.split('.');
    if (parts.length !== 3) return null;
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const json = decodeURIComponent(
      atob(base64)
        .split('')
        .map((c) => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
        .join('')
    );
    return JSON.parse(json) as DecodedJwt;
  } catch {
    return null;
  }
}

export function isJwtExpired(token: string): boolean {
  const decoded = decodeJwt(token);
  if (!decoded?.exp) return true;
  return decoded.exp * 1000 <= Date.now();
}

export function getProfileImageUrl(fileName?: string | null): string | null {
  if (!fileName) return null;
  return `${API_BASE_URL}/api/users/profile-images/${encodeURIComponent(fileName)}`;
}

async function request<T>(
  path: string,
  options: RequestInit & { token?: string | null; isText?: boolean } = {}
): Promise<T> {
  const { token, isText, headers, ...rest } = options;
  const reqHeaders = new Headers(headers);

  if (token) {
    reqHeaders.set('Authorization', `Bearer ${token}`);
  }
  if (!(rest.body instanceof FormData) && rest.body && !reqHeaders.has('Content-Type')) {
    reqHeaders.set('Content-Type', 'application/json');
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...rest,
    headers: reqHeaders,
  });

  const rawText = await response.text();
  let parsed: any = null;
  if (rawText) {
    try {
      parsed = JSON.parse(rawText);
    } catch {
      parsed = rawText;
    }
  }

  if (!response.ok) {
    const message =
      parsed?.error ||
      parsed?.message ||
      (typeof parsed === 'string' && parsed) ||
      `Request failed (${response.status})`;
    throw new ApiError(message, response.status, parsed?.fieldErrors);
  }

  if (isText) {
    return rawText as unknown as T;
  }
  return parsed as T;
}

export const authApi = {
  health: () => request<string>('/api/auth/test', { isText: true }),
  register: (payload: RegisterPayload) =>
    request<any>('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  login: (email: string, password: string) =>
    request<LoginResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    }),
  me: (token: string) => request<string>('/api/auth/me', { token, isText: true }),
};

export const userApi = {
  health: () => request<string>('/api/users/test', { isText: true }),
  getMyProfile: (token: string) => request<UserProfile>('/api/users/profile', { token }),
  getProfileByAuthUserId: (authUserId: number, token: string) =>
    request<UserProfile>(`/api/users/profile/${authUserId}`, { token }),
  getProfileById: (id: number, token: string) =>
    request<UserProfile>(`/api/users/profile/id/${id}`, { token }),
  updateProfile: (token: string, payload: ProfileUpdatePayload, imageFile?: File | null) => {
    if (imageFile) {
      const formData = new FormData();
      formData.append('name', payload.name);
      if (payload.phone !== undefined) formData.append('phone', payload.phone);
      if (payload.gender !== undefined) formData.append('gender', payload.gender);
      if (payload.city !== undefined) formData.append('city', payload.city);
      if (payload.vehicleModel !== undefined) formData.append('vehicleModel', payload.vehicleModel);
      if (payload.vehicleNumber !== undefined) formData.append('vehicleNumber', payload.vehicleNumber);
      if (payload.bio !== undefined) formData.append('bio', payload.bio);
      formData.append('profileImage', imageFile);

      return request<UserProfile>('/api/users/profile', {
        method: 'PUT',
        token,
        body: formData,
      });
    }

    return request<UserProfile>('/api/users/profile', {
      method: 'PUT',
      token,
      body: JSON.stringify(payload),
    });
  },
};

export const rideApi = {
  health: () => request<string>('/api/rides/test', { isText: true }),
  getAllRides: () => request<Ride[]>('/api/rides'),
  getRideById: (id: number) => request<Ride>(`/api/rides/${id}`),
  getRidesByDriver: (driverId: number) => request<Ride[]>(`/api/rides/driver/${driverId}`),
  getRidesByStatus: (status: string) => request<Ride[]>(`/api/rides/status/${encodeURIComponent(status)}`),
  searchRides: (pickupLocation: string, dropLocation: string) =>
    request<Ride[]>(
      `/api/rides/search?pickupLocation=${encodeURIComponent(pickupLocation)}&dropLocation=${encodeURIComponent(dropLocation)}`
    ),
  getDriverProfile: (driverId: number, token?: string | null) =>
    request<UserProfile>(`/api/rides/driver-profile/${driverId}`, { token }),
  createRide: (token: string, ride: Ride) =>
    request<Ride>('/api/rides', {
      method: 'POST',
      token,
      body: JSON.stringify(ride),
    }),
  updateRide: (token: string, id: number, ride: Ride) =>
    request<Ride>(`/api/rides/${id}`, {
      method: 'PUT',
      token,
      body: JSON.stringify(ride),
    }),
  deleteRide: (token: string, id: number) =>
    request<string>(`/api/rides/${id}`, {
      method: 'DELETE',
      token,
      isText: true,
    }),
};

export const bookingApi = {
  createBooking: (
    token: string,
    rideId: number,
    passengerId: number,
    seatsBooked: number,
    payment?: { paymentTransactionId?: number; paymentMethod?: string; paymentStatus?: string }
  ) =>
    request<Booking>('/api/bookings', {
      method: 'POST',
      token,
      body: JSON.stringify({
        rideId,
        passengerId,
        seatsBooked,
        ...(payment || {}),
      }),
    }),
  getMyPassengerBookings: (token: string) => request<Booking[]>('/api/bookings/passenger', { token }),
  getMyDriverBookings: (token: string) => request<DriverBookingResponse[]>('/api/bookings/driver', { token }),
  acceptBooking: (token: string, id: number, otp?: string) =>
    request<Booking>(
      `/api/bookings/${id}/accept${otp ? `?otp=${encodeURIComponent(otp)}` : ''}`,
      { method: 'PUT', token }
    ),
  rejectBooking: (token: string, id: number) =>
    request<Booking>(`/api/bookings/${id}/reject`, { method: 'PUT', token }),
  cancelBooking: (token: string, id: number) =>
    request<Booking>(`/api/bookings/${id}/cancel`, { method: 'PUT', token }),
};

export const rideRequestApi = {
  createRequest: (token: string, passengerId: number, payload: RideRequest) =>
    request<RideRequest>(`/api/ride-requests?passengerId=${passengerId}`, {
      method: 'POST',
      token,
      body: JSON.stringify(payload),
    }),
  updateDriverLocation: (
    token: string,
    driverId: number,
    latitude: number,
    longitude: number,
    online: boolean,
    available: boolean
  ) =>
    request<string>(
      `/api/ride-requests/driver-location?driverId=${driverId}&latitude=${latitude}&longitude=${longitude}&online=${online}&available=${available}`,
      { method: 'PUT', token, isText: true }
    ),
  getSearchingRequests: (token: string) => request<RideRequest[]>('/api/ride-requests/searching', { token }),
  getPassengerRequests: (token: string, passengerId: number) =>
    request<RideRequest[]>(`/api/ride-requests/passenger/${passengerId}`, { token }),
  getDriverRequests: (token: string, driverId: number) =>
    request<RideRequest[]>(`/api/ride-requests/driver/${driverId}`, { token }),
  getNearbyDrivers: (token: string, latitude: number, longitude: number) =>
    request<DriverLocation[]>(`/api/ride-requests/nearby?latitude=${latitude}&longitude=${longitude}`, { token }),
  acceptRequest: (token: string, requestId: number, driverId: number, otp?: string) =>
    request<RideRequest>(
      `/api/ride-requests/${requestId}/accept?driverId=${driverId}${otp ? `&otp=${encodeURIComponent(otp)}` : ''}`,
      {
        method: 'POST',
        token,
      }
    ),
  updateRequestStatus: (token: string, requestId: number, status: 'ONGOING' | 'COMPLETED' | 'CANCELLED') =>
    request<RideRequest>(`/api/ride-requests/${requestId}/status?status=${status}`, {
      method: 'POST',
      token,
    }),
};

export const paymentApi = {
  health: () => request<string>('/api/payments/test', { isText: true }),
  getConfig: (token: string) => request<GatewayConfig>('/api/payments/config', { token }),
  createOrder: (
    token: string,
    payload: {
      referenceType: 'BOOKING' | 'INSTANT_RIDE';
      referenceId?: number;
      passengerId: number;
      passengerName?: string;
      passengerEmail?: string;
      driverId?: number;
      amount: number;
      paymentMethod: string;
      routeSummary?: string;
    }
  ) =>
    request<PaymentOrderResponse>('/api/payments/orders', {
      method: 'POST',
      token,
      body: JSON.stringify(payload),
    }),
  verifyPayment: (
    token: string,
    payload: {
      razorpayOrderId: string;
      razorpayPaymentId: string;
      razorpaySignature: string;
      paymentMethod?: string;
    }
  ) =>
    request<PaymentTransaction>('/api/payments/verify', {
      method: 'POST',
      token,
      body: JSON.stringify(payload),
    }),
  completeSandbox: (token: string, transactionId: number, paymentMethod: string) =>
    request<PaymentTransaction>(
      `/api/payments/sandbox/complete/${transactionId}?paymentMethod=${encodeURIComponent(paymentMethod)}`,
      {
        method: 'POST',
        token,
      }
    ),
  refundTransaction: (token: string, transactionId: number, reason?: string) =>
    request<PaymentTransaction>(
      `/api/payments/${transactionId}/refund${reason ? `?reason=${encodeURIComponent(reason)}` : ''}`,
      {
        method: 'POST',
        token,
      }
    ),
  getMyPayments: (token: string) => request<PaymentTransaction[]>('/api/payments/my', { token }),
  getPassengerPayments: (token: string, passengerId: number) =>
    request<PaymentTransaction[]>(`/api/payments/passenger/${passengerId}`, { token }),
  getDriverPayments: (token: string, driverId: number) =>
    request<PaymentTransaction[]>(`/api/payments/driver/${driverId}`, { token }),
};
