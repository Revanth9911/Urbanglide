import React, { useCallback, useEffect, useState } from 'react';
import {
  AlertCircle,
  ArrowRight,
  Calendar,
  Car,
  Check,
  CheckCircle2,
  Clock,
  Edit3,
  IndianRupee,
  Lock,
  MapPin,
  Navigation,
  Phone,
  Plus,
  Power,
  Radio,
  Search,
  Star,
  Trash2,
  UserCheck,
  X,
} from 'lucide-react';
import { ApiError, bookingApi, getProfileImageUrl, rideApi, rideRequestApi } from '../api/client';
import { useAuth } from '../context/AuthContext';
import type { Booking, DriverBookingResponse, Ride, RideRequest } from '../types';

const CAPTAIN_ZONES = [
  { name: 'Hitech City', lat: 17.4435, lon: 78.3772 },
  { name: 'Gachibowli', lat: 17.4401, lon: 78.3489 },
  { name: 'Banjara Hills', lat: 17.4156, lon: 78.4347 },
  { name: 'Secunderabad', lat: 17.4399, lon: 78.4983 },
];

export function MyRidesPage() {
  const { profile, token } = useAuth();
  const isDriver = profile?.role === 'DRIVER';

  // Passenger state
  const [passengerBookings, setPassengerBookings] = useState<Booking[]>([]);
  const [ridesById, setRidesById] = useState<Record<number, Ride>>({});
  const [passengerRequests, setPassengerRequests] = useState<RideRequest[]>([]);

  // Driver (Rapido Captain) state
  const [captainTab, setCaptainTab] = useState<'BOOKINGS' | 'RADAR' | 'RIDES'>('BOOKINGS');
  const [bookingFilter, setBookingFilter] = useState<'ALL' | 'PENDING' | 'CONFIRMED' | 'OTHER'>('ALL');
  const [bookingSearch, setBookingSearch] = useState('');
  const [driverRides, setDriverRides] = useState<Ride[]>([]);
  const [driverBookings, setDriverBookings] = useState<DriverBookingResponse[]>([]);
  const [searchingRequests, setSearchingRequests] = useState<RideRequest[]>([]);
  const [acceptedRequests, setAcceptedRequests] = useState<RideRequest[]>([]);

  // Publish / Edit Ride Modal
  const [showRideModal, setShowRideModal] = useState(false);
  const [editingRideId, setEditingRideId] = useState<number | null>(null);
  const [pickupLocation, setPickupLocation] = useState('');
  const [dropLocation, setDropLocation] = useState('');
  const [rideDate, setRideDate] = useState('2026-12-15');
  const [rideTime, setRideTime] = useState('09:00');
  const [availableSeats, setAvailableSeats] = useState(3);
  const [price, setPrice] = useState(350);

  // Rapido Captain Duty & GPS State
  const [gpsLat, setGpsLat] = useState('17.4435');
  const [gpsLon, setGpsLon] = useState('78.3772');
  const [onDuty, setOnDuty] = useState(true);

  // OTP Verification Modal State (when driver accepts a booking or instant ride)
  const [otpModal, setOtpModal] = useState<{
    kind: 'BOOKING' | 'INSTANT';
    id: number;
    passengerName: string;
    route: string;
    fare: number;
  } | null>(null);
  const [otpInput, setOtpInput] = useState('');
  const [otpError, setOtpError] = useState<string | null>(null);
  const [otpSubmitting, setOtpSubmitting] = useState(false);

  const [loading, setLoading] = useState(true);
  const [toast, setToast] = useState<{ type: 'success' | 'error'; text: string } | null>(null);

  const loadData = useCallback(async () => {
    if (!token || !profile) return;
    setLoading(true);
    try {
      if (isDriver) {
        const [myRides, dBookings, searching, accepted] = await Promise.all([
          rideApi.getRidesByDriver(profile.authUserId),
          bookingApi.getMyDriverBookings(token),
          rideRequestApi.getSearchingRequests(token),
          rideRequestApi.getDriverRequests(token, profile.authUserId).catch(() => []),
        ]);
        setDriverRides(myRides);
        setDriverBookings(dBookings);
        setSearchingRequests(searching);
        setAcceptedRequests(accepted);
      } else {
        const [pBookings, pReqs, allRides] = await Promise.all([
          bookingApi.getMyPassengerBookings(token),
          rideRequestApi.getPassengerRequests(token, profile.id).catch(() => []),
          rideApi.getAllRides(),
        ]);
        setPassengerBookings(pBookings);
        setPassengerRequests(pReqs);
        const map: Record<number, Ride> = {};
        allRides.forEach((r) => {
          if (r.id) map[r.id] = r;
        });
        setRidesById(map);
      }
    } catch (err) {
      setToast({ type: 'error', text: err instanceof Error ? err.message : 'Failed to load rides' });
    } finally {
      setLoading(false);
    }
  }, [token, profile, isDriver]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  async function toggleCaptainDuty(nextDuty: boolean) {
    if (!token || !profile) return;
    setOnDuty(nextDuty);
    try {
      await rideRequestApi.updateDriverLocation(
        token,
        profile.authUserId,
        Number(gpsLat),
        Number(gpsLon),
        nextDuty,
        nextDuty
      );
      setToast({
        type: 'success',
        text: nextDuty
          ? 'Captain is ON DUTY — Visible to passengers within 5 km!'
          : 'Captain switched OFF DUTY.',
      });
    } catch (err) {
      setToast({ type: 'error', text: err instanceof Error ? err.message : 'Duty toggle failed' });
    }
  }

  function openCreateModal() {
    setEditingRideId(null);
    setPickupLocation('');
    setDropLocation('');
    setRideDate('2026-12-15');
    setRideTime('09:00');
    setAvailableSeats(3);
    setPrice(350);
    setShowRideModal(true);
  }

  function openEditModal(ride: Ride) {
    setEditingRideId(ride.id ?? null);
    setPickupLocation(ride.pickupLocation);
    setDropLocation(ride.dropLocation);
    setRideDate(ride.rideDate);
    setRideTime(ride.rideTime);
    setAvailableSeats(ride.availableSeats);
    setPrice(ride.price);
    setShowRideModal(true);
  }

  async function handleSaveRide(e: React.FormEvent) {
    e.preventDefault();
    if (!token || !profile) return;
    setToast(null);
    try {
      const payload: Ride = {
        driverId: profile.authUserId,
        pickupLocation: pickupLocation.trim(),
        dropLocation: dropLocation.trim(),
        rideDate,
        rideTime,
        availableSeats: Number(availableSeats),
        price: Number(price),
      };
      if (editingRideId) {
        await rideApi.updateRide(token, editingRideId, payload);
        setToast({ type: 'success', text: `Ride #${editingRideId} updated.` });
      } else {
        const created = await rideApi.createRide(token, payload);
        setToast({ type: 'success', text: `Ride #${created.id} published!` });
      }
      setShowRideModal(false);
      loadData();
    } catch (err) {
      setToast({ type: 'error', text: err instanceof ApiError ? err.message : 'Could not save ride' });
    }
  }

  async function handleDeleteRide(id: number) {
    if (!token) return;
    try {
      await rideApi.deleteRide(token, id);
      setToast({ type: 'success', text: `Ride #${id} deleted.` });
      loadData();
    } catch (err) {
      setToast({ type: 'error', text: err instanceof Error ? err.message : 'Delete failed' });
    }
  }

  async function handleBookingAction(id: number, action: 'accept' | 'reject' | 'cancel', otp?: string) {
    if (!token) return;
    setToast(null);
    try {
      if (action === 'accept') await bookingApi.acceptBooking(token, id, otp);
      if (action === 'reject') await bookingApi.rejectBooking(token, id);
      if (action === 'cancel') await bookingApi.cancelBooking(token, id);
      setToast({ type: 'success', text: `Booking #${id} ${action}ed successfully.` });
      loadData();
    } catch (err) {
      setToast({ type: 'error', text: err instanceof Error ? err.message : `Failed to ${action} booking` });
    }
  }

  function openOtpConfirmModal(target: {
    kind: 'BOOKING' | 'INSTANT';
    id: number;
    passengerName: string;
    route: string;
    fare: number;
  }) {
    setOtpModal(target);
    setOtpInput('');
    setOtpError(null);
  }

  async function handleVerifyAndAcceptOtp(e: React.FormEvent) {
    e.preventDefault();
    if (!token || !profile || !otpModal) return;
    const cleanOtp = otpInput.trim();
    if (!/^\d{4}$/.test(cleanOtp)) {
      setOtpError('Please enter the 4-digit OTP provided by the passenger.');
      return;
    }

    setOtpSubmitting(true);
    setOtpError(null);
    setToast(null);
    try {
      if (otpModal.kind === 'BOOKING') {
        await bookingApi.acceptBooking(token, otpModal.id, cleanOtp);
        setToast({
          type: 'success',
          text: `OTP verified! Booking #${otpModal.id} confirmed for ${otpModal.passengerName}.`,
        });
      } else {
        const updated = await rideRequestApi.acceptRequest(token, otpModal.id, profile.authUserId, cleanOtp);
        setToast({
          type: 'success',
          text: `OTP verified! Ride #${updated.id} accepted for ${otpModal.passengerName}.`,
        });
      }
      setOtpModal(null);
      setOtpInput('');
      loadData();
    } catch (err) {
      setOtpError(err instanceof Error ? err.message : 'OTP verification failed');
    } finally {
      setOtpSubmitting(false);
    }
  }

  async function handleProgressInstantStatus(requestId: number, status: 'ONGOING' | 'COMPLETED') {
    if (!token) return;
    try {
      await rideRequestApi.updateRequestStatus(token, requestId, status);
      setToast({ type: 'success', text: `Trip #${requestId} marked as ${status}.` });
      loadData();
    } catch (err) {
      setToast({ type: 'error', text: err instanceof Error ? err.message : 'Status update failed' });
    }
  }

  function statusBadge(status: string) {
    switch (status) {
      case 'CONFIRMED':
      case 'AVAILABLE':
      case 'DRIVER_ACCEPTED':
      case 'COMPLETED':
        return 'bg-emerald-100 text-emerald-700';
      case 'PENDING':
      case 'SEARCHING':
      case 'ONGOING':
        return 'bg-amber-100 text-amber-800';
      case 'FULL':
        return 'bg-indigo-100 text-indigo-700';
      default:
        return 'bg-rose-100 text-rose-700';
    }
  }

  function tierImg(type?: string | null) {
    if (type === 'CAB') return '/images/tier-cab.jpg';
    if (type === 'AUTO') return '/images/tier-auto.jpg';
    return '/images/tier-bike.jpg';
  }

  // Captain KPIs
  const pendingBookings = driverBookings.filter((b) => b.status === 'PENDING');
  const confirmedBookings = driverBookings.filter((b) => b.status === 'CONFIRMED');
  const totalScheduledEarnings = confirmedBookings.reduce((sum, b) => sum + (b.totalPrice || 0), 0);
  const totalInstantEarnings = acceptedRequests
    .filter((r) => r.status === 'COMPLETED' || r.status === 'ONGOING' || r.status === 'DRIVER_ACCEPTED')
    .reduce((sum, r) => sum + (r.estimatedFare || 0), 0);

  const filteredDriverBookings = driverBookings.filter((b) => {
    if (bookingFilter === 'PENDING' && b.status !== 'PENDING') return false;
    if (bookingFilter === 'CONFIRMED' && b.status !== 'CONFIRMED') return false;
    if (bookingFilter === 'OTHER' && (b.status === 'PENDING' || b.status === 'CONFIRMED')) return false;
    if (bookingSearch.trim()) {
      const q = bookingSearch.trim().toLowerCase();
      const hitName = (b.passengerName || '').toLowerCase().includes(q);
      const hitRoute = `${b.pickupLocation || ''} ${b.dropLocation || ''}`.toLowerCase().includes(q);
      return hitName || hitRoute;
    }
    return true;
  });

  if (!isDriver) {
    // PASSENGER VIEW
    return (
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h1 className="text-2xl font-bold text-slate-900">My Rides &amp; Bookings</h1>
            <p className="text-sm text-slate-500 mt-0.5">
              Track your scheduled carpool reservations and live instant ride OTPs.
            </p>
          </div>
          <button
            onClick={loadData}
            className="px-4 py-2 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 cursor-pointer"
          >
            Refresh
          </button>
        </div>

        {toast && (
          <div
            className={`p-4 rounded-xl border text-sm flex items-center justify-between ${
              toast.type === 'success'
                ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
                : 'bg-rose-50 border-rose-200 text-rose-800'
            }`}
          >
            <span>{toast.text}</span>
            <button onClick={() => setToast(null)} className="cursor-pointer">
              <X className="h-4 w-4" />
            </button>
          </div>
        )}

        {loading ? (
          <div className="bg-white rounded-2xl border border-slate-200 p-10 text-center text-sm text-slate-500">
            Loading your bookings...
          </div>
        ) : (
          <div className="space-y-6">
            <section className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
              <h2 className="text-lg font-bold text-slate-900 mb-4">
                My Scheduled Bookings ({passengerBookings.length})
              </h2>
              {passengerBookings.length === 0 ? (
                <p className="text-sm text-slate-500">No bookings yet. Head to Find Rides to book a carpool!</p>
              ) : (
                <div className="space-y-3">
                  {passengerBookings.map((b) => {
                    const ride = ridesById[b.rideId];
                    const canCancel = b.status === 'PENDING' || b.status === 'CONFIRMED';
                    return (
                      <div
                        key={b.id}
                        className="p-4 rounded-xl border border-slate-200 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
                      >
                        <div>
                          <div className="flex items-center gap-2.5 flex-wrap">
                            <span className="font-bold text-slate-900">
                              {ride ? `${ride.pickupLocation} → ${ride.dropLocation}` : `Ride #${b.rideId}`}
                            </span>
                            <span className={`px-2.5 py-0.5 rounded-full text-xs font-semibold ${statusBadge(b.status)}`}>
                              {b.status}
                            </span>
                            {b.otp && b.status === 'PENDING' && (
                              <span className="px-2.5 py-0.5 rounded-lg bg-slate-900 text-amber-400 font-mono text-xs font-bold inline-flex items-center gap-1">
                                <Lock className="h-3 w-3" /> Confirm OTP: {b.otp}
                              </span>
                            )}
                            {b.paymentStatus && (
                              <span className="px-2 py-0.5 rounded-full bg-indigo-50 text-indigo-700 text-[11px] font-bold">
                                {b.paymentMethod || 'PAY'} · {b.paymentStatus}
                              </span>
                            )}
                          </div>
                          <p className="text-xs text-slate-500 mt-1">
                            Booking #{b.id} · Booked as <strong>{profile?.name}</strong> · {b.seatsBooked} seat(s) · ₹{b.totalPrice}
                            {ride ? ` · ${ride.rideDate} ${ride.rideTime}` : ''}
                            {b.otp && b.status === 'PENDING' ? ' · Share OTP with driver to confirm' : ''}
                          </p>
                        </div>
                        {canCancel && (
                          <button
                            onClick={() => handleBookingAction(b.id, 'cancel')}
                            className="px-3.5 py-2 rounded-xl border border-rose-200 hover:bg-rose-50 text-rose-700 text-xs font-semibold cursor-pointer"
                          >
                            Cancel Booking
                          </button>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}
            </section>

            <section className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
              <h2 className="text-lg font-bold text-slate-900 mb-4">
                My Instant Rides ({passengerRequests.length})
              </h2>
              {passengerRequests.length === 0 ? (
                <p className="text-sm text-slate-500">No instant pickups requested yet.</p>
              ) : (
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  {passengerRequests.map((req) => (
                    <div key={req.id} className="p-4 rounded-xl border border-slate-200 space-y-3">
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-3">
                          <img
                            src={tierImg(req.vehicleType)}
                            alt={req.vehicleType || 'BIKE'}
                            className="h-12 w-14 rounded-lg object-cover bg-slate-50 border border-slate-200"
                          />
                          <div>
                            <p className="font-bold text-slate-900 text-sm">
                              {req.pickupAddress || 'Pickup'} → {req.dropAddress || 'Drop'}
                            </p>
                            <p className="text-xs text-slate-500">
                              {req.vehicleType || 'BIKE'} · {req.distanceKm ?? '—'} km · ₹{req.estimatedFare ?? '—'}
                            </p>
                          </div>
                        </div>
                        <span className={`px-2.5 py-0.5 rounded-full text-xs font-semibold ${statusBadge(req.status || 'SEARCHING')}`}>
                          {req.status}
                        </span>
                      </div>

                      <div className="flex items-center justify-between text-xs pt-2 border-t border-slate-100">
                        <span className="text-slate-600">
                          {req.acceptedDriverName
                            ? `Captain: ${req.acceptedDriverName} (${req.acceptedDriverPhone || ''})`
                            : req.acceptedDriverId
                            ? `Captain #${req.acceptedDriverId}`
                            : 'Waiting for nearby captain'}
                        </span>
                        {req.otp && (
                          <span className="px-2 py-0.5 rounded bg-slate-900 text-amber-400 font-mono font-bold">
                            OTP {req.otp}
                          </span>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </section>
          </div>
        )}
      </div>
    );
  }

  // RAPIDO-STYLE CAPTAIN (DRIVER) HUB
  return (
    <div className="space-y-6">
      {/* Rapido Signature Dark + Amber Captain Command Header */}
      <div className="relative rounded-3xl overflow-hidden bg-slate-950 text-white shadow-xl border border-slate-800">
        <img
          src="/images/captain-banner.jpg"
          alt="Captain Mode"
          className="absolute inset-0 w-full h-full object-cover opacity-25"
        />
        <div className="absolute inset-0 bg-gradient-to-r from-slate-950 via-slate-950/90 to-slate-900/75" />

        <div className="relative z-10 p-6 sm:p-8 space-y-6">
          <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
            <div className="flex items-center gap-4">
              <div className="h-14 w-14 rounded-2xl bg-amber-400 text-slate-950 flex items-center justify-center shadow-lg shadow-amber-400/25">
                <Car className="h-8 w-8" />
              </div>
              <div>
                <div className="flex items-center gap-2.5">
                  <span className="px-2.5 py-0.5 rounded-full bg-amber-400 text-slate-950 text-[11px] font-extrabold uppercase tracking-wider">
                    Rapido Captain Hub
                  </span>
                  <span
                    className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-bold ${
                      onDuty ? 'bg-emerald-500/20 text-emerald-300' : 'bg-slate-800 text-slate-400'
                    }`}
                  >
                    <Radio className={`h-3 w-3 ${onDuty ? 'animate-pulse text-emerald-400' : ''}`} />
                    {onDuty ? 'ON DUTY' : 'OFFLINE'}
                  </span>
                </div>
                <h1 className="text-2xl sm:text-3xl font-extrabold mt-1">Captain {profile?.name}</h1>
                <p className="text-xs text-slate-300 mt-0.5">
                  {profile?.vehicleModel || 'Vehicle Ready'} {profile?.vehicleNumber ? `· ${profile.vehicleNumber}` : ''} · Rating ★{' '}
                  {profile?.rating?.toFixed(1) ?? '5.0'}
                </p>
              </div>
            </div>

            {/* Duty Toggle & Publish Button */}
            <div className="flex flex-wrap items-center gap-3">
              <button
                type="button"
                onClick={() => toggleCaptainDuty(!onDuty)}
                className={`px-5 py-3 rounded-2xl font-extrabold text-sm flex items-center gap-2 transition-all shadow-lg cursor-pointer ${
                  onDuty
                    ? 'bg-emerald-500 hover:bg-emerald-400 text-slate-950 shadow-emerald-500/20'
                    : 'bg-amber-400 hover:bg-amber-300 text-slate-950 shadow-amber-400/20'
                }`}
              >
                <Power className="h-4.5 w-4.5" />
                {onDuty ? 'ON DUTY (Tap to Go Offline)' : 'GO ONLINE'}
              </button>

              <button
                type="button"
                onClick={openCreateModal}
                className="px-4 py-3 rounded-2xl bg-white/10 hover:bg-white/20 border border-white/15 text-white font-bold text-sm flex items-center gap-2 cursor-pointer"
              >
                <Plus className="h-4 w-4 text-amber-400" />
                Publish Ride
              </button>
            </div>
          </div>

          {/* Captain Live Earnings & KPI Strip */}
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
            <div className="rounded-2xl bg-white/10 backdrop-blur-md border border-white/10 p-4">
              <p className="text-[11px] uppercase font-bold text-slate-400 flex items-center gap-1">
                <IndianRupee className="h-3.5 w-3.5 text-amber-400" /> Total Earnings
              </p>
              <p className="text-2xl font-extrabold text-amber-400 mt-1">
                ₹{totalScheduledEarnings + totalInstantEarnings}
              </p>
            </div>
            <div className="rounded-2xl bg-white/10 backdrop-blur-md border border-white/10 p-4">
              <p className="text-[11px] uppercase font-bold text-slate-400">Pending User Bookings</p>
              <p className="text-2xl font-extrabold text-white mt-1">{pendingBookings.length}</p>
            </div>
            <div className="rounded-2xl bg-white/10 backdrop-blur-md border border-white/10 p-4">
              <p className="text-[11px] uppercase font-bold text-slate-400">Live Ride Alerts</p>
              <p className="text-2xl font-extrabold text-emerald-400 mt-1">{searchingRequests.length}</p>
            </div>
            <div className="rounded-2xl bg-white/10 backdrop-blur-md border border-white/10 p-4">
              <p className="text-[11px] uppercase font-bold text-slate-400">Confirmed Bookings</p>
              <p className="text-2xl font-extrabold text-white mt-1">{confirmedBookings.length}</p>
            </div>
          </div>
        </div>
      </div>

      {toast && (
        <div
          className={`p-4 rounded-xl border text-sm flex items-center justify-between ${
            toast.type === 'success'
              ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
              : 'bg-rose-50 border-rose-200 text-rose-800'
          }`}
        >
          <div className="flex items-center gap-2">
            {toast.type === 'success' ? <CheckCircle2 className="h-4 w-4" /> : <AlertCircle className="h-4 w-4" />}
            <span>{toast.text}</span>
          </div>
          <button onClick={() => setToast(null)} className="cursor-pointer">
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* Captain Navigation Tabs */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="inline-flex p-1 rounded-2xl bg-slate-200/80">
          <button
            onClick={() => setCaptainTab('BOOKINGS')}
            className={`px-4 py-2.5 rounded-xl text-xs font-extrabold transition-all cursor-pointer ${
              captainTab === 'BOOKINGS' ? 'bg-slate-950 text-amber-400 shadow-sm' : 'text-slate-700'
            }`}
          >
            All User Bookings ({driverBookings.length})
          </button>
          <button
            onClick={() => setCaptainTab('RADAR')}
            className={`px-4 py-2.5 rounded-xl text-xs font-extrabold transition-all cursor-pointer ${
              captainTab === 'RADAR' ? 'bg-slate-950 text-amber-400 shadow-sm' : 'text-slate-700'
            }`}
          >
            Live Pickup Radar ({searchingRequests.length})
          </button>
          <button
            onClick={() => setCaptainTab('RIDES')}
            className={`px-4 py-2.5 rounded-xl text-xs font-extrabold transition-all cursor-pointer ${
              captainTab === 'RIDES' ? 'bg-slate-950 text-amber-400 shadow-sm' : 'text-slate-700'
            }`}
          >
            My Published Rides ({driverRides.length})
          </button>
        </div>

        <button
          onClick={loadData}
          className="px-4 py-2 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-xs font-bold text-slate-700 cursor-pointer"
        >
          Sync Live Feed
        </button>
      </div>

      {loading ? (
        <div className="bg-white rounded-2xl border border-slate-200 p-10 text-center text-sm text-slate-500">
          Syncing Captain feed...
        </div>
      ) : captainTab === 'BOOKINGS' ? (
        <section className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-5">
          <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
            <div className="flex flex-wrap gap-1.5">
              {[
                { key: 'ALL', label: `All (${driverBookings.length})` },
                { key: 'PENDING', label: `Pending (${pendingBookings.length})` },
                { key: 'CONFIRMED', label: `Confirmed (${confirmedBookings.length})` },
                { key: 'OTHER', label: 'Cancelled / Rejected' },
              ].map((f) => (
                <button
                  key={f.key}
                  onClick={() => setBookingFilter(f.key as typeof bookingFilter)}
                  className={`px-3 py-1.5 rounded-xl text-xs font-bold cursor-pointer ${
                    bookingFilter === f.key
                      ? 'bg-amber-400 text-slate-950'
                      : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                  }`}
                >
                  {f.label}
                </button>
              ))}
            </div>

            <div className="relative w-full md:w-64">
              <Search className="h-4 w-4 text-slate-400 absolute left-3 top-2.5" />
              <input
                type="text"
                value={bookingSearch}
                onChange={(e) => setBookingSearch(e.target.value)}
                placeholder="Search passenger name or route..."
                className="w-full pl-9 pr-3 py-2 rounded-xl border border-slate-300 text-xs"
              />
            </div>
          </div>

          {filteredDriverBookings.length === 0 ? (
            <div className="py-10 text-center text-sm text-slate-500">
              No passenger bookings match this filter yet.
            </div>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {filteredDriverBookings.map((b) => {
                const avatar = getProfileImageUrl(b.passengerProfileImage);
                return (
                  <div
                    key={b.id}
                    className={`rounded-2xl border-2 p-5 space-y-4 transition-all ${
                      b.status === 'PENDING'
                        ? 'border-amber-400 bg-amber-50/30 shadow-sm'
                        : 'border-slate-200 bg-white'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-3">
                      <div className="flex items-center gap-3">
                        {avatar ? (
                          <img
                            src={avatar}
                            alt={b.passengerName}
                            className="h-12 w-12 rounded-full object-cover border border-slate-200"
                          />
                        ) : (
                          <div className="h-12 w-12 rounded-full bg-slate-900 text-amber-400 flex items-center justify-center font-extrabold text-lg">
                            {b.passengerName.charAt(0).toUpperCase()}
                          </div>
                        )}
                        <div>
                          <div className="flex items-center gap-2">
                            <h3 className="text-base font-extrabold text-slate-900">{b.passengerName}</h3>
                            <UserCheck className="h-4 w-4 text-emerald-600" />
                          </div>
                          <div className="flex flex-wrap items-center gap-2 text-xs text-slate-500 mt-0.5">
                            {b.passengerGender && <span>{b.passengerGender}</span>}
                            {b.passengerRating && (
                              <span className="inline-flex items-center gap-0.5 text-amber-600 font-semibold">
                                <Star className="h-3 w-3 fill-amber-400" /> {b.passengerRating.toFixed(1)}
                              </span>
                            )}
                            {b.passengerPhone && (
                              <a href={`tel:${b.passengerPhone}`} className="text-emerald-700 font-semibold hover:underline">
                                {b.passengerPhone}
                              </a>
                            )}
                          </div>
                        </div>
                      </div>

                      <div className="text-right">
                        <span className="text-xl font-extrabold text-slate-900 block">₹{b.totalPrice}</span>
                        <span className={`inline-block mt-1 px-2.5 py-0.5 rounded-full text-[11px] font-bold ${statusBadge(b.status)}`}>
                          {b.status}
                        </span>
                        {b.paymentStatus && (
                          <span className="block mt-1 text-[10px] font-bold text-indigo-700">
                            {b.paymentMethod || 'CASH'} · {b.paymentStatus}
                          </span>
                        )}
                      </div>
                    </div>

                    <div className="p-3 rounded-xl bg-slate-50 border border-slate-200/80 text-xs space-y-1">
                      <div className="flex items-center gap-2 font-bold text-slate-800">
                        <span className="h-2.5 w-2.5 rounded-full bg-emerald-500 inline-block" />
                        <span>{b.pickupLocation || `Ride #${b.rideId}`}</span>
                        <ArrowRight className="h-3.5 w-3.5 text-slate-400" />
                        <span className="h-2.5 w-2.5 rounded-full bg-rose-500 inline-block" />
                        <span>{b.dropLocation || 'Destination'}</span>
                      </div>
                      <p className="text-slate-500">
                        Booking #{b.id} · <strong>{b.seatsBooked} seat(s)</strong>
                        {b.rideDate ? ` · ${b.rideDate} at ${b.rideTime}` : ''}
                      </p>
                    </div>

                    {b.status === 'PENDING' && (
                      <div className="flex gap-2.5">
                        <button
                          onClick={() =>
                            openOtpConfirmModal({
                              kind: 'BOOKING',
                              id: b.id,
                              passengerName: b.passengerName,
                              route: `${b.pickupLocation || `Ride #${b.rideId}`} → ${b.dropLocation || 'Destination'}`,
                              fare: b.totalPrice,
                            })
                          }
                          className="flex-1 py-2.5 rounded-xl bg-amber-400 hover:bg-amber-300 text-slate-950 text-xs font-extrabold flex items-center justify-center gap-1.5 shadow-sm cursor-pointer"
                        >
                          <Lock className="h-3.5 w-3.5" /> Accept with OTP
                        </button>
                        <button
                          onClick={() => handleBookingAction(b.id, 'reject')}
                          className="px-4 py-2.5 rounded-xl bg-slate-100 hover:bg-rose-100 text-slate-700 hover:text-rose-700 text-xs font-bold flex items-center justify-center gap-1 cursor-pointer"
                        >
                          <X className="h-4 w-4" /> Reject
                        </button>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </section>
      ) : captainTab === 'RADAR' ? (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Captain Zone GPS Card */}
          <div className="lg:col-span-4 bg-slate-950 text-white rounded-2xl border border-slate-800 p-6 space-y-4 h-fit">
            <h2 className="text-base font-bold flex items-center gap-2 text-amber-400">
              <Navigation className="h-4.5 w-4.5" />
              Captain GPS Zone
            </h2>
            <div className="flex flex-wrap gap-1.5">
              {CAPTAIN_ZONES.map((z) => (
                <button
                  key={z.name}
                  type="button"
                  onClick={() => {
                    setGpsLat(String(z.lat));
                    setGpsLon(String(z.lon));
                  }}
                  className="px-2.5 py-1 rounded-lg bg-white/10 hover:bg-amber-400 hover:text-slate-950 text-xs font-semibold cursor-pointer"
                >
                  {z.name}
                </button>
              ))}
            </div>
            <div className="grid grid-cols-2 gap-2">
              <div>
                <label className="block text-[11px] text-slate-400 mb-1">Latitude</label>
                <input
                  type="number"
                  step="any"
                  value={gpsLat}
                  onChange={(e) => setGpsLat(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl bg-slate-900 border border-slate-700 text-xs"
                />
              </div>
              <div>
                <label className="block text-[11px] text-slate-400 mb-1">Longitude</label>
                <input
                  type="number"
                  step="any"
                  value={gpsLon}
                  onChange={(e) => setGpsLon(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl bg-slate-900 border border-slate-700 text-xs"
                />
              </div>
            </div>
            <button
              onClick={() => toggleCaptainDuty(true)}
              className="w-full py-2.5 rounded-xl bg-amber-400 hover:bg-amber-300 text-slate-950 text-xs font-extrabold cursor-pointer"
            >
              Broadcast Captain Location
            </button>
          </div>

          {/* Rapido Pickup Pop-up Cards */}
          <div className="lg:col-span-8 space-y-6">
            <section className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4">
              <h2 className="text-lg font-bold text-slate-900">
                Incoming Pickup Requests ({searchingRequests.length})
              </h2>
              {searchingRequests.length === 0 ? (
                <p className="text-sm text-slate-500">
                  No passengers waiting right now. Keep On Duty enabled to receive live pings.
                </p>
              ) : (
                <div className="space-y-3">
                  {searchingRequests.map((req) => (
                    <div
                      key={req.id}
                      className="rounded-2xl border-2 border-amber-400 bg-slate-950 text-white p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4 shadow-lg"
                    >
                      <div className="flex items-center gap-4">
                        <img
                          src={tierImg(req.vehicleType)}
                          alt={req.vehicleType || 'BIKE'}
                          className="h-16 w-20 rounded-xl object-cover bg-white shrink-0"
                        />
                        <div>
                          <div className="flex items-center gap-2">
                            <span className="px-2 py-0.5 rounded bg-amber-400 text-slate-950 text-[10px] font-extrabold">
                              {req.vehicleType || 'BIKE'}
                            </span>
                            <span className="text-sm font-extrabold text-white">
                              {req.passengerName || `Passenger #${req.passengerId}`}
                            </span>
                          </div>
                          <p className="text-xs text-slate-300 mt-1">
                            {req.pickupAddress || `${req.pickupLatitude.toFixed(3)}, ${req.pickupLongitude.toFixed(3)}`} →{' '}
                            {req.dropAddress || `${req.destinationLatitude.toFixed(3)}, ${req.destinationLongitude.toFixed(3)}`}
                          </p>
                          <p className="text-xs text-emerald-400 font-semibold mt-0.5">
                            Est. {req.distanceKm ?? '—'} km · Request #{req.id}
                          </p>
                        </div>
                      </div>

                      <div className="flex sm:flex-col items-center sm:items-end justify-between gap-2">
                        <span className="text-2xl font-extrabold text-amber-400">₹{req.estimatedFare ?? '—'}</span>
                        <button
                          onClick={() =>
                            req.id &&
                            openOtpConfirmModal({
                              kind: 'INSTANT',
                              id: req.id,
                              passengerName: req.passengerName || `Passenger #${req.passengerId}`,
                              route: `${req.pickupAddress || 'Pickup'} → ${req.dropAddress || 'Drop'}`,
                              fare: req.estimatedFare ?? 0,
                            })
                          }
                          className="px-5 py-2.5 rounded-xl bg-amber-400 hover:bg-amber-300 text-slate-950 text-xs font-extrabold flex items-center gap-1.5 cursor-pointer"
                        >
                          <Lock className="h-3.5 w-3.5" /> ACCEPT WITH OTP
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </section>

            {/* Accepted / Ongoing Captain Rides */}
            <section className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4">
              <h2 className="text-lg font-bold text-slate-900">Your Accepted Instant Trips ({acceptedRequests.length})</h2>
              {acceptedRequests.length === 0 ? (
                <p className="text-sm text-slate-500">Accepted instant pickups will appear here with OTP &amp; trip controls.</p>
              ) : (
                <div className="space-y-3">
                  {acceptedRequests.map((req) => (
                    <div
                      key={req.id}
                      className="p-4 rounded-xl border border-slate-200 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
                    >
                      <div>
                        <div className="flex items-center gap-2">
                          <span className="font-bold text-slate-900">
                            {req.passengerName || `Passenger #${req.passengerId}`}
                          </span>
                          <span className={`px-2.5 py-0.5 rounded-full text-[11px] font-bold ${statusBadge(req.status || '')}`}>
                            {req.status}
                          </span>
                          <span className="px-2 py-0.5 rounded bg-emerald-50 text-emerald-700 border border-emerald-200 text-[11px] font-bold inline-flex items-center gap-1">
                            <Check className="h-3 w-3" /> OTP Verified
                          </span>
                        </div>
                        <p className="text-xs text-slate-500 mt-1">
                          {req.pickupAddress || 'Pickup'} → {req.dropAddress || 'Drop'} · ₹{req.estimatedFare ?? '—'}
                          {req.passengerPhone && (
                            <>
                              {' · '}
                              <a href={`tel:${req.passengerPhone}`} className="text-emerald-700 font-semibold">
                                <Phone className="h-3 w-3 inline" /> {req.passengerPhone}
                              </a>
                            </>
                          )}
                        </p>
                      </div>

                      <div className="flex gap-2">
                        {req.status === 'DRIVER_ACCEPTED' && req.id && (
                          <button
                            onClick={() => handleProgressInstantStatus(req.id!, 'ONGOING')}
                            className="px-3.5 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-bold cursor-pointer"
                          >
                            Start Ride
                          </button>
                        )}
                        {req.status === 'ONGOING' && req.id && (
                          <button
                            onClick={() => handleProgressInstantStatus(req.id!, 'COMPLETED')}
                            className="px-3.5 py-2 rounded-xl bg-slate-900 hover:bg-slate-800 text-amber-400 text-xs font-bold cursor-pointer"
                          >
                            Complete Trip
                          </button>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </section>
          </div>
        </div>
      ) : (
        <section className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
          <div className="flex items-center justify-between mb-4">
            <h2 className="text-lg font-bold text-slate-900">My Published Scheduled Rides ({driverRides.length})</h2>
            <button
              onClick={openCreateModal}
              className="px-4 py-2 rounded-xl bg-slate-900 text-amber-400 text-xs font-bold flex items-center gap-1.5 cursor-pointer"
            >
              <Plus className="h-4 w-4" /> New Ride
            </button>
          </div>
          {driverRides.length === 0 ? (
            <p className="text-sm text-slate-500">You haven&apos;t published any scheduled rides yet.</p>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {driverRides.map((ride) => (
                <div key={ride.id} className="p-4 rounded-xl border border-slate-200 space-y-3">
                  <div className="flex items-start justify-between">
                    <div className="font-bold text-slate-900 flex items-center gap-2">
                      <MapPin className="h-4 w-4 text-emerald-600" />
                      {ride.pickupLocation} <ArrowRight className="h-3.5 w-3.5 text-slate-400" /> {ride.dropLocation}
                    </div>
                    <span className={`px-2.5 py-0.5 rounded-full text-xs font-semibold ${statusBadge(ride.status || 'AVAILABLE')}`}>
                      {ride.status}
                    </span>
                  </div>
                  <div className="flex flex-wrap gap-4 text-xs text-slate-600">
                    <span className="flex items-center gap-1">
                      <Calendar className="h-3.5 w-3.5" /> {ride.rideDate}
                    </span>
                    <span className="flex items-center gap-1">
                      <Clock className="h-3.5 w-3.5" /> {ride.rideTime}
                    </span>
                    <span>{ride.availableSeats} seats · ₹{ride.price}/seat</span>
                  </div>
                  <div className="flex gap-2 pt-2 border-t border-slate-100">
                    <button
                      onClick={() => openEditModal(ride)}
                      className="px-3 py-1.5 rounded-lg border border-slate-300 hover:bg-slate-50 text-xs font-semibold text-slate-700 flex items-center gap-1 cursor-pointer"
                    >
                      <Edit3 className="h-3.5 w-3.5" /> Edit
                    </button>
                    <button
                      onClick={() => ride.id && handleDeleteRide(ride.id)}
                      className="px-3 py-1.5 rounded-lg border border-rose-200 hover:bg-rose-50 text-xs font-semibold text-rose-700 flex items-center gap-1 cursor-pointer"
                    >
                      <Trash2 className="h-3.5 w-3.5" /> Delete
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>
      )}

      {/* Create/Edit Ride Modal */}
      {showRideModal && (
        <div className="fixed inset-0 bg-slate-950/60 flex items-center justify-center p-4 z-50">
          <div className="bg-white rounded-2xl max-w-lg w-full p-6 shadow-2xl border border-slate-200">
            <div className="flex items-center justify-between mb-4">
              <h3 className="text-lg font-bold text-slate-900 flex items-center gap-2">
                <Car className="h-5 w-5 text-amber-500" />
                {editingRideId ? `Edit Ride #${editingRideId}` : 'Publish a New Ride'}
              </h3>
              <button onClick={() => setShowRideModal(false)} className="p-1 rounded-lg hover:bg-slate-100 cursor-pointer">
                <X className="h-5 w-5 text-slate-500" />
              </button>
            </div>

            <form onSubmit={handleSaveRide} className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Pickup Location *</label>
                  <input
                    type="text"
                    required
                    value={pickupLocation}
                    onChange={(e) => setPickupLocation(e.target.value)}
                    placeholder="Hyderabad"
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Drop Location *</label>
                  <input
                    type="text"
                    required
                    value={dropLocation}
                    onChange={(e) => setDropLocation(e.target.value)}
                    placeholder="Bangalore"
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Ride Date *</label>
                  <input
                    type="date"
                    required
                    value={rideDate}
                    onChange={(e) => setRideDate(e.target.value)}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Ride Time *</label>
                  <input
                    type="time"
                    required
                    value={rideTime}
                    onChange={(e) => setRideTime(e.target.value)}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
                  />
                </div>
                {!editingRideId && (
                  <div>
                    <label className="block text-xs font-semibold text-slate-600 mb-1">Available Seats *</label>
                    <input
                      type="number"
                      min={1}
                      max={8}
                      required
                      value={availableSeats}
                      onChange={(e) => setAvailableSeats(Number(e.target.value))}
                      className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
                    />
                  </div>
                )}
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Price per Seat (₹) *</label>
                  <input
                    type="number"
                    min={1}
                    step="any"
                    required
                    value={price}
                    onChange={(e) => setPrice(Number(e.target.value))}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
                  />
                </div>
              </div>

              <div className="flex gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setShowRideModal(false)}
                  className="flex-1 py-2.5 rounded-xl border border-slate-300 text-sm font-semibold text-slate-700 cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="flex-1 py-2.5 rounded-xl bg-amber-400 hover:bg-amber-300 text-slate-950 text-sm font-extrabold cursor-pointer"
                >
                  {editingRideId ? 'Save Changes' : 'Publish Ride'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Driver OTP Confirmation Modal */}
      {otpModal && (
        <div className="fixed inset-0 bg-slate-950/70 backdrop-blur-sm flex items-center justify-center p-4 z-50">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl border-2 border-amber-400">
            <div className="flex items-center justify-between mb-3">
              <div className="flex items-center gap-2.5">
                <div className="h-10 w-10 rounded-xl bg-amber-400 text-slate-950 flex items-center justify-center">
                  <Lock className="h-5 w-5" />
                </div>
                <div>
                  <h3 className="text-lg font-extrabold text-slate-900">Enter Passenger OTP</h3>
                  <p className="text-xs text-slate-500">Ask {otpModal.passengerName} for their 4-digit ride PIN</p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setOtpModal(null)}
                className="p-1 rounded-lg hover:bg-slate-100 cursor-pointer"
              >
                <X className="h-5 w-5 text-slate-500" />
              </button>
            </div>

            <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-200 text-xs space-y-1 mb-4">
              <div className="flex items-center justify-between font-bold text-slate-900">
                <span>{otpModal.passengerName}</span>
                <span className="text-emerald-700 text-sm">₹{otpModal.fare}</span>
              </div>
              <p className="text-slate-500">{otpModal.route}</p>
            </div>

            {otpError && (
              <div className="mb-3 p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs font-semibold flex items-center gap-2">
                <AlertCircle className="h-4 w-4 shrink-0" />
                <span>{otpError}</span>
              </div>
            )}

            <form onSubmit={handleVerifyAndAcceptOtp} className="space-y-4">
              <div>
                <label className="block text-xs font-bold uppercase text-slate-600 mb-1.5 text-center">
                  4-Digit Confirmation OTP
                </label>
                <input
                  type="text"
                  inputMode="numeric"
                  maxLength={4}
                  autoFocus
                  required
                  value={otpInput}
                  onChange={(e) => setOtpInput(e.target.value.replace(/\D/g, '').slice(0, 4))}
                  placeholder="• • • •"
                  className="w-full py-3 px-4 rounded-xl border-2 border-slate-300 focus:border-amber-400 focus:outline-none text-center font-mono text-2xl font-extrabold tracking-[0.6em] text-slate-900"
                />
              </div>

              <div className="flex gap-2.5">
                <button
                  type="button"
                  onClick={() => setOtpModal(null)}
                  className="flex-1 py-2.5 rounded-xl border border-slate-300 text-xs font-bold text-slate-700 cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={otpSubmitting}
                  className="flex-1 py-2.5 rounded-xl bg-amber-400 hover:bg-amber-300 disabled:opacity-60 text-slate-950 text-xs font-extrabold cursor-pointer"
                >
                  {otpSubmitting ? 'Verifying...' : 'Confirm Ride'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
