import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  AlertCircle,
  ArrowRight,
  Calendar,
  CheckCircle2,
  Clock,
  Compass,
  CreditCard,
  Lock,
  MapPin,
  Navigation,
  Phone,
  Search,
  Shield,
  Star,
  User,
  Users,
  X,
} from 'lucide-react';
import { ApiError, bookingApi, getProfileImageUrl, paymentApi, rideApi, rideRequestApi } from '../api/client';
import { RazorpayCheckoutModal } from '../components/RazorpayCheckoutModal';
import { RouteMapPreview } from '../components/RouteMapPreview';
import { useAuth } from '../context/AuthContext';
import type { DriverLocation, PaymentOrderResponse, PaymentTransaction, Ride, RideRequest, UserProfile } from '../types';

const LOCATION_PRESETS = [
  { name: 'Hitech City', lat: 17.4435, lon: 78.3772 },
  { name: 'Gachibowli', lat: 17.4401, lon: 78.3489 },
  { name: 'Madhapur', lat: 17.4483, lon: 78.3915 },
  { name: 'Banjara Hills', lat: 17.4156, lon: 78.4347 },
  { name: 'Secunderabad', lat: 17.4399, lon: 78.4983 },
  { name: 'RGIA Airport', lat: 17.2403, lon: 78.4294 },
];

const VEHICLE_TIERS = [
  {
    id: 'BIKE',
    name: 'Bike Taxi',
    subtitle: 'Beat traffic · Helmet provided',
    baseFare: 20,
    perKm: 8,
    eta: '3 min',
    img: '/images/tier-bike.jpg',
  },
  {
    id: 'AUTO',
    name: 'City Auto',
    subtitle: 'Spacious · Up to 3 seats',
    baseFare: 30,
    perKm: 13,
    eta: '5 min',
    img: '/images/tier-auto.jpg',
  },
  {
    id: 'CAB',
    name: 'Prime AC Cab',
    subtitle: 'Comfort sedan · Luggage space',
    baseFare: 50,
    perKm: 18,
    eta: '6 min',
    img: '/images/tier-cab.jpg',
  },
] as const;

function haversineKm(lat1: number, lon1: number, lat2: number, lon2: number): number {
  const R = 6371;
  const dLat = ((lat2 - lat1) * Math.PI) / 180;
  const dLon = ((lon2 - lon1) * Math.PI) / 180;
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos((lat1 * Math.PI) / 180) *
      Math.cos((lat2 * Math.PI) / 180) *
      Math.sin(dLon / 2) *
      Math.sin(dLon / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return Math.max(0.8, Math.round(R * c * 10) / 10);
}

export function FindRidesPage() {
  const { profile, token } = useAuth();
  const [searchParams] = useSearchParams();
  const [tab, setTab] = useState<'INSTANT' | 'SCHEDULED'>(
    searchParams.get('pickup') || searchParams.get('drop') ? 'SCHEDULED' : 'INSTANT'
  );

  // Scheduled rides state
  const [rides, setRides] = useState<Ride[]>([]);
  const [driverProfiles, setDriverProfiles] = useState<Record<number, UserProfile>>({});
  const [pickupQuery, setPickupQuery] = useState(searchParams.get('pickup') || '');
  const [dropQuery, setDropQuery] = useState(searchParams.get('drop') || '');
  const [onlyAvailable, setOnlyAvailable] = useState(true);
  const [genderFilter, setGenderFilter] = useState<'ALL' | 'Male' | 'Female'>('ALL');
  const [loadingRides, setLoadingRides] = useState(false);

  // Booking modal state
  const [bookingRide, setBookingRide] = useState<Ride | null>(null);
  const [seatsBooked, setSeatsBooked] = useState(1);
  const [paymentMethod, setPaymentMethod] = useState<'UPI' | 'CARD' | 'WALLET' | 'CASH'>('UPI');
  const [bookingLoading, setBookingLoading] = useState(false);
  const [driverModalProfile, setDriverModalProfile] = useState<UserProfile | null>(null);
  const [pendingCheckout, setPendingCheckout] = useState<{
    order: PaymentOrderResponse;
    routeSummary: string;
    onPaid: (tx: PaymentTransaction) => Promise<void>;
  } | null>(null);

  // Instant ride state (Rapido / Uber style)
  const [pickupAddress, setPickupAddress] = useState('Hitech City');
  const [dropAddress, setDropAddress] = useState('RGIA Airport');
  const [pickupLat, setPickupLat] = useState('17.4435');
  const [pickupLon, setPickupLon] = useState('78.3772');
  const [destLat, setDestLat] = useState('17.2403');
  const [destLon, setDestLon] = useState('78.4294');
  const [selectedTier, setSelectedTier] = useState<'BIKE' | 'AUTO' | 'CAB'>('BIKE');
  const [nearbyDrivers, setNearbyDrivers] = useState<DriverLocation[]>([]);
  const [myRequests, setMyRequests] = useState<RideRequest[]>([]);
  const [instantLoading, setInstantLoading] = useState(false);

  const [toast, setToast] = useState<{ type: 'success' | 'error'; text: string } | null>(null);

  const distanceKm = useMemo(
    () => haversineKm(Number(pickupLat) || 0, Number(pickupLon) || 0, Number(destLat) || 0, Number(destLon) || 0),
    [pickupLat, pickupLon, destLat, destLon]
  );

  const loadAllRides = useCallback(async () => {
    setLoadingRides(true);
    try {
      const data = await rideApi.getAllRides();
      setRides(data);

      if (token) {
        const uniqueDriverIds = Array.from(new Set(data.map((r) => r.driverId)));
        const entries = await Promise.all(
          uniqueDriverIds.map(async (id) => {
            try {
              const drv = await rideApi.getDriverProfile(id, token);
              return [id, drv] as const;
            } catch {
              return null;
            }
          })
        );
        const map: Record<number, UserProfile> = {};
        entries.forEach((entry) => {
          if (entry) map[entry[0]] = entry[1];
        });
        setDriverProfiles(map);
      }
    } catch (err) {
      setToast({ type: 'error', text: err instanceof Error ? err.message : 'Failed to load rides' });
    } finally {
      setLoadingRides(false);
    }
  }, [token]);

  const loadMyInstantRequests = useCallback(async () => {
    if (!token || !profile) return;
    try {
      const reqs = await rideRequestApi.getPassengerRequests(token, profile.id);
      setMyRequests(reqs);
    } catch {
      // Ignore
    }
  }, [token, profile]);

  const scanNearbyDrivers = useCallback(async () => {
    if (!token) return;
    try {
      const drivers = await rideRequestApi.getNearbyDrivers(token, Number(pickupLat), Number(pickupLon));
      setNearbyDrivers(drivers);
    } catch {
      // Ignore silent scan error
    }
  }, [token, pickupLat, pickupLon]);

  useEffect(() => {
    loadAllRides();
    loadMyInstantRequests();
    scanNearbyDrivers();
  }, [loadAllRides, loadMyInstantRequests, scanNearbyDrivers]);

  async function handleSearch(e: React.FormEvent) {
    e.preventDefault();
    setToast(null);
    setLoadingRides(true);
    try {
      if (pickupQuery.trim() && dropQuery.trim()) {
        const res = await rideApi.searchRides(pickupQuery.trim(), dropQuery.trim());
        setRides(res);
      } else {
        await loadAllRides();
      }
    } catch (err) {
      setToast({ type: 'error', text: err instanceof Error ? err.message : 'Search failed' });
    } finally {
      setLoadingRides(false);
    }
  }

  async function handleBookRide(e: React.FormEvent) {
    e.preventDefault();
    if (!token || !profile || !bookingRide?.id) return;
    setBookingLoading(true);
    setToast(null);
    const currentRide = bookingRide;
    const totalFare = currentRide.price * seatsBooked;
    const routeSummary = `${currentRide.pickupLocation} → ${currentRide.dropLocation}`;

    const finalizeBooking = async (tx: PaymentTransaction) => {
      const created = await bookingApi.createBooking(token, currentRide.id!, profile.id, seatsBooked, {
        paymentTransactionId: tx.id,
        paymentMethod: tx.paymentMethod,
        paymentStatus: tx.status,
      });
      setToast({
        type: 'success',
        text: `Booking #${created.id} submitted for ${profile.name} (₹${created.totalPrice} · ${tx.paymentMethod} ${tx.status}). Confirm OTP: ${created.otp || '—'} — share this 4-digit OTP with your driver!`,
      });
      setBookingRide(null);
      loadAllRides();
    };

    try {
      const order = await paymentApi.createOrder(token, {
        referenceType: 'BOOKING',
        passengerId: profile.id,
        passengerName: profile.name,
        passengerEmail: profile.email,
        driverId: currentRide.driverId,
        amount: totalFare,
        paymentMethod,
        routeSummary,
      });

      if (paymentMethod === 'CASH') {
        await finalizeBooking(order.transaction);
      } else {
        setBookingRide(null);
        setPendingCheckout({
          order,
          routeSummary,
          onPaid: async (verifiedTx) => {
            setPendingCheckout(null);
            await finalizeBooking(verifiedTx);
          },
        });
      }
    } catch (err) {
      setToast({ type: 'error', text: err instanceof ApiError ? err.message : 'Booking / payment failed' });
    } finally {
      setBookingLoading(false);
    }
  }

  async function handleFindNearby() {
    if (!token) return;
    setInstantLoading(true);
    setToast(null);
    try {
      const drivers = await rideRequestApi.getNearbyDrivers(token, Number(pickupLat), Number(pickupLon));
      setNearbyDrivers(drivers);
      setToast({
        type: 'success',
        text: `Radar scan complete: ${drivers.length} online captain(s) within 5 km of ${pickupAddress}.`,
      });
    } catch (err) {
      setToast({ type: 'error', text: err instanceof Error ? err.message : 'Nearby lookup failed' });
    } finally {
      setInstantLoading(false);
    }
  }

  async function handleCreateInstantRequest() {
    if (!token || !profile) return;
    setInstantLoading(true);
    setToast(null);
    const tier = VEHICLE_TIERS.find((t) => t.id === selectedTier) || VEHICLE_TIERS[0];
    const estimatedFare = Math.round(tier.baseFare + distanceKm * tier.perKm);
    const routeSummary = `${pickupAddress} → ${dropAddress}`;

    const finalizeInstantRequest = async (tx: PaymentTransaction) => {
      const created = await rideRequestApi.createRequest(token, profile.id, {
        passengerName: profile.name,
        passengerPhone: profile.phone || undefined,
        pickupAddress,
        dropAddress,
        vehicleType: selectedTier,
        pickupLatitude: Number(pickupLat),
        pickupLongitude: Number(pickupLon),
        destinationLatitude: Number(destLat),
        destinationLongitude: Number(destLon),
        distanceKm,
        estimatedFare,
        paymentTransactionId: tx.id,
        paymentMethod: tx.paymentMethod,
        paymentStatus: tx.status,
      });
      setToast({
        type: 'success',
        text: `${tier.name} request #${created.id} dispatched (${tx.paymentMethod} · ${tx.status})! Share Start OTP ${created.otp} when your captain arrives.`,
      });
      loadMyInstantRequests();
    };

    try {
      const order = await paymentApi.createOrder(token, {
        referenceType: 'INSTANT_RIDE',
        passengerId: profile.id,
        passengerName: profile.name,
        passengerEmail: profile.email,
        amount: estimatedFare,
        paymentMethod,
        routeSummary,
      });

      if (paymentMethod === 'CASH') {
        await finalizeInstantRequest(order.transaction);
      } else {
        setPendingCheckout({
          order,
          routeSummary,
          onPaid: async (verifiedTx) => {
            setPendingCheckout(null);
            await finalizeInstantRequest(verifiedTx);
          },
        });
      }
    } catch (err) {
      setToast({ type: 'error', text: err instanceof Error ? err.message : 'Instant request / payment failed' });
    } finally {
      setInstantLoading(false);
    }
  }

  const displayedRides = rides.filter((r) => {
    if (onlyAvailable && r.status !== 'AVAILABLE') return false;
    if (pickupQuery.trim() && !r.pickupLocation.toLowerCase().includes(pickupQuery.trim().toLowerCase())) {
      return false;
    }
    if (dropQuery.trim() && !r.dropLocation.toLowerCase().includes(dropQuery.trim().toLowerCase())) {
      return false;
    }
    if (genderFilter !== 'ALL') {
      const drv = driverProfiles[r.driverId];
      if (!drv || (drv.gender || '').toLowerCase() !== genderFilter.toLowerCase()) return false;
    }
    return true;
  });

  const latestInstant = myRequests[0];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Find &amp; Book a Ride</h1>
          <p className="text-sm text-slate-500 mt-0.5">
            Choose an instant Bike, Auto, or Cab pickup, or reserve a seat on a scheduled carpool.
          </p>
        </div>

        <div className="inline-flex p-1 rounded-xl bg-slate-200/80">
          <button
            onClick={() => setTab('INSTANT')}
            className={`px-4 py-2 rounded-lg text-xs font-bold transition-all cursor-pointer ${
              tab === 'INSTANT' ? 'bg-slate-950 text-amber-400 shadow-sm' : 'text-slate-600'
            }`}
          >
            Instant Bike / Auto / Cab
          </button>
          <button
            onClick={() => setTab('SCHEDULED')}
            className={`px-4 py-2 rounded-lg text-xs font-bold transition-all cursor-pointer ${
              tab === 'SCHEDULED' ? 'bg-emerald-600 text-white shadow-sm' : 'text-slate-600'
            }`}
          >
            Scheduled Carpools ({rides.filter((r) => r.status === 'AVAILABLE').length})
          </button>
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
          <div className="flex items-center gap-2.5">
            {toast.type === 'success' ? (
              <CheckCircle2 className="h-4.5 w-4.5 shrink-0" />
            ) : (
              <AlertCircle className="h-4.5 w-4.5 shrink-0" />
            )}
            <span>{toast.text}</span>
          </div>
          <button onClick={() => setToast(null)} className="p-1 hover:opacity-70 cursor-pointer">
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {tab === 'INSTANT' ? (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Left Booking Controls */}
          <div className="lg:col-span-6 bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-5">
            <div className="space-y-3">
              <div>
                <label className="block text-xs font-bold uppercase text-slate-500 mb-1.5">Pickup Hub</label>
                <div className="flex flex-wrap gap-1.5 mb-2">
                  {LOCATION_PRESETS.map((p) => (
                    <button
                      key={`p-${p.name}`}
                      type="button"
                      onClick={() => {
                        setPickupAddress(p.name);
                        setPickupLat(String(p.lat));
                        setPickupLon(String(p.lon));
                      }}
                      className={`px-2.5 py-1 rounded-lg text-xs font-semibold cursor-pointer ${
                        pickupAddress === p.name
                          ? 'bg-emerald-600 text-white'
                          : 'bg-slate-100 text-slate-700 hover:bg-emerald-50'
                      }`}
                    >
                      {p.name}
                    </button>
                  ))}
                </div>
                <div className="grid grid-cols-3 gap-2">
                  <input
                    type="text"
                    value={pickupAddress}
                    onChange={(e) => setPickupAddress(e.target.value)}
                    placeholder="Pickup name"
                    className="px-3 py-2 rounded-xl border border-slate-300 text-xs font-medium"
                  />
                  <input
                    type="number"
                    step="any"
                    value={pickupLat}
                    onChange={(e) => setPickupLat(e.target.value)}
                    className="px-3 py-2 rounded-xl border border-slate-300 text-xs"
                  />
                  <input
                    type="number"
                    step="any"
                    value={pickupLon}
                    onChange={(e) => setPickupLon(e.target.value)}
                    className="px-3 py-2 rounded-xl border border-slate-300 text-xs"
                  />
                </div>
              </div>

              <div>
                <label className="block text-xs font-bold uppercase text-slate-500 mb-1.5">Drop Destination</label>
                <div className="flex flex-wrap gap-1.5 mb-2">
                  {LOCATION_PRESETS.map((p) => (
                    <button
                      key={`d-${p.name}`}
                      type="button"
                      onClick={() => {
                        setDropAddress(p.name);
                        setDestLat(String(p.lat));
                        setDestLon(String(p.lon));
                      }}
                      className={`px-2.5 py-1 rounded-lg text-xs font-semibold cursor-pointer ${
                        dropAddress === p.name
                          ? 'bg-amber-400 text-slate-950'
                          : 'bg-slate-100 text-slate-700 hover:bg-amber-50'
                      }`}
                    >
                      {p.name}
                    </button>
                  ))}
                </div>
                <div className="grid grid-cols-3 gap-2">
                  <input
                    type="text"
                    value={dropAddress}
                    onChange={(e) => setDropAddress(e.target.value)}
                    placeholder="Drop name"
                    className="px-3 py-2 rounded-xl border border-slate-300 text-xs font-medium"
                  />
                  <input
                    type="number"
                    step="any"
                    value={destLat}
                    onChange={(e) => setDestLat(e.target.value)}
                    className="px-3 py-2 rounded-xl border border-slate-300 text-xs"
                  />
                  <input
                    type="number"
                    step="any"
                    value={destLon}
                    onChange={(e) => setDestLon(e.target.value)}
                    className="px-3 py-2 rounded-xl border border-slate-300 text-xs"
                  />
                </div>
              </div>
            </div>

            {/* Vehicle Tier Cards with Real Images */}
            <div>
              <label className="block text-xs font-bold uppercase text-slate-500 mb-2">
                Select Ride Option ({distanceKm} km)
              </label>
              <div className="space-y-2.5">
                {VEHICLE_TIERS.map((tier) => {
                  const fare = Math.round(tier.baseFare + distanceKm * tier.perKm);
                  const active = selectedTier === tier.id;
                  return (
                    <button
                      key={tier.id}
                      type="button"
                      onClick={() => setSelectedTier(tier.id)}
                      className={`w-full p-3 rounded-2xl border-2 flex items-center justify-between gap-3 transition-all text-left cursor-pointer ${
                        active
                          ? 'border-slate-900 bg-amber-50/70 shadow-sm'
                          : 'border-slate-200 hover:border-slate-300 bg-white'
                      }`}
                    >
                      <div className="flex items-center gap-3">
                        <img
                          src={tier.img}
                          alt={tier.name}
                          className="h-14 w-16 rounded-xl object-cover bg-slate-50 border border-slate-200 shrink-0"
                        />
                        <div>
                          <div className="flex items-center gap-2">
                            <span className="font-bold text-slate-900 text-sm">{tier.name}</span>
                            <span className="text-[11px] font-semibold px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-700">
                              {tier.eta}
                            </span>
                          </div>
                          <p className="text-xs text-slate-500 mt-0.5">{tier.subtitle}</p>
                        </div>
                      </div>
                      <div className="text-right">
                        <p className="text-lg font-extrabold text-slate-900">₹{fare}</p>
                        <p className="text-[10px] text-slate-500">Est. fare</p>
                      </div>
                    </button>
                  );
                })}
              </div>
            </div>

            {/* Payment Method & Actions */}
            <div className="flex items-center justify-between gap-3 pt-1">
              <div className="flex items-center gap-2 text-xs font-semibold text-slate-700">
                <CreditCard className="h-4 w-4 text-emerald-600" />
                <span>Pay via:</span>
                {(['UPI', 'CARD', 'WALLET', 'CASH'] as const).map((pm) => (
                  <button
                    key={pm}
                    type="button"
                    onClick={() => setPaymentMethod(pm)}
                    className={`px-2.5 py-1 rounded-lg cursor-pointer ${
                      paymentMethod === pm ? 'bg-slate-900 text-white' : 'bg-slate-100 text-slate-600'
                    }`}
                  >
                    {pm}
                  </button>
                ))}
              </div>
            </div>

            <div className="flex gap-3">
              <button
                type="button"
                disabled={instantLoading}
                onClick={handleFindNearby}
                className="px-4 py-3 rounded-xl border border-slate-300 hover:bg-slate-50 text-xs font-bold text-slate-800 flex items-center justify-center gap-1.5 cursor-pointer"
              >
                <Compass className="h-4 w-4 text-emerald-600" />
                Scan Drivers ({nearbyDrivers.length})
              </button>
              <button
                type="button"
                disabled={instantLoading}
                onClick={handleCreateInstantRequest}
                className="flex-1 py-3 px-4 rounded-xl bg-amber-400 hover:bg-amber-300 text-slate-950 font-extrabold text-sm flex items-center justify-center gap-2 shadow-lg shadow-amber-400/20 cursor-pointer"
              >
                <Navigation className="h-4 w-4" />
                Book {VEHICLE_TIERS.find((t) => t.id === selectedTier)?.name} Now
              </button>
            </div>
          </div>

          {/* Right Map + Live Trip Tracker */}
          <div className="lg:col-span-6 space-y-5">
            <RouteMapPreview
              pickupLabel={pickupAddress}
              dropLabel={dropAddress}
              pickupLat={Number(pickupLat) || 17.44}
              pickupLon={Number(pickupLon) || 78.37}
              destLat={Number(destLat) || 17.24}
              destLon={Number(destLon) || 78.42}
              nearbyDrivers={nearbyDrivers}
              distanceKm={distanceKm}
            />

            {/* Live Instant Trip Card */}
            <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
              <div className="flex items-center justify-between mb-3">
                <h3 className="text-base font-bold text-slate-900">Live Ride Tracker</h3>
                <button
                  onClick={loadMyInstantRequests}
                  className="text-xs font-semibold text-emerald-600 hover:text-emerald-700 cursor-pointer"
                >
                  Refresh Status
                </button>
              </div>

              {!latestInstant ? (
                <p className="text-sm text-slate-500">
                  Book an instant ride to get a live Ride Start OTP and track captain assignment.
                </p>
              ) : (
                <div className="space-y-4">
                  <div className="flex items-center justify-between">
                    <div>
                      <span className="text-xs font-bold uppercase text-slate-500">
                        {latestInstant.vehicleType || 'BIKE'} · Request #{latestInstant.id}
                      </span>
                      <p className="font-bold text-slate-900">
                        {latestInstant.pickupAddress || 'Pickup'} → {latestInstant.dropAddress || 'Drop'}
                      </p>
                    </div>
                    <div className="text-right">
                      <span className="text-lg font-extrabold text-emerald-700">₹{latestInstant.estimatedFare}</span>
                      {latestInstant.otp && (
                        <div className="mt-1 inline-flex items-center gap-1 px-2.5 py-0.5 rounded-lg bg-slate-900 text-amber-400 font-mono text-xs font-bold">
                          <Lock className="h-3 w-3" /> OTP: {latestInstant.otp}
                        </div>
                      )}
                    </div>
                  </div>

                  {/* 4-Step Progress Bar */}
                  <div className="grid grid-cols-4 gap-2 text-[11px] font-semibold text-center">
                    {['SEARCHING', 'DRIVER_ACCEPTED', 'ONGOING', 'COMPLETED'].map((step, idx) => {
                      const order = ['SEARCHING', 'DRIVER_ACCEPTED', 'ONGOING', 'COMPLETED'];
                      const currentIdx = order.indexOf(latestInstant.status || 'SEARCHING');
                      const active = idx <= currentIdx;
                      return (
                        <div
                          key={step}
                          className={`py-1.5 px-1 rounded-lg ${
                            active ? 'bg-emerald-600 text-white' : 'bg-slate-100 text-slate-400'
                          }`}
                        >
                          {step.replace('_', ' ')}
                        </div>
                      );
                    })}
                  </div>

                  {latestInstant.acceptedDriverId && (
                    <div className="p-3.5 rounded-xl bg-amber-50 border border-amber-200 flex items-center justify-between text-xs">
                      <div>
                        <p className="font-bold text-slate-900">
                          Captain: {latestInstant.acceptedDriverName || `Driver #${latestInstant.acceptedDriverId}`}
                        </p>
                        <p className="text-slate-600 mt-0.5">
                          {latestInstant.acceptedVehicleInfo || 'Verified UrbanGlide Vehicle'}
                        </p>
                      </div>
                      {latestInstant.acceptedDriverPhone && (
                        <a
                          href={`tel:${latestInstant.acceptedDriverPhone}`}
                          className="px-3 py-1.5 rounded-lg bg-slate-900 text-white font-semibold flex items-center gap-1"
                        >
                          <Phone className="h-3.5 w-3.5" /> {latestInstant.acceptedDriverPhone}
                        </a>
                      )}
                    </div>
                  )}
                </div>
              )}
            </div>
          </div>
        </div>
      ) : (
        <>
          <form
            onSubmit={handleSearch}
            className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm grid grid-cols-1 md:grid-cols-5 gap-3 items-end"
          >
            <div>
              <label className="block text-xs font-semibold text-slate-600 mb-1">Pickup City</label>
              <input
                type="text"
                value={pickupQuery}
                onChange={(e) => setPickupQuery(e.target.value)}
                placeholder="e.g. Hyderabad"
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600 mb-1">Drop City</label>
              <input
                type="text"
                value={dropQuery}
                onChange={(e) => setDropQuery(e.target.value)}
                placeholder="e.g. Bangalore"
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600 mb-1">Driver Gender Filter</label>
              <select
                value={genderFilter}
                onChange={(e) => setGenderFilter(e.target.value as 'ALL' | 'Male' | 'Female')}
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm bg-white"
              >
                <option value="ALL">Any Driver</option>
                <option value="Female">Female Drivers Only</option>
                <option value="Male">Male Drivers Only</option>
              </select>
            </div>
            <div className="flex items-center gap-2 pb-2.5">
              <input
                id="onlyAvailable"
                type="checkbox"
                checked={onlyAvailable}
                onChange={(e) => setOnlyAvailable(e.target.checked)}
                className="h-4 w-4 accent-emerald-600"
              />
              <label htmlFor="onlyAvailable" className="text-sm text-slate-700 font-medium">
                Available seats only
              </label>
            </div>
            <div className="flex gap-2">
              <button
                type="submit"
                className="flex-1 py-2.5 px-4 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold flex items-center justify-center gap-2 cursor-pointer"
              >
                <Search className="h-4 w-4" />
                Search
              </button>
              <button
                type="button"
                onClick={() => {
                  setPickupQuery('');
                  setDropQuery('');
                  setGenderFilter('ALL');
                  loadAllRides();
                }}
                className="py-2.5 px-3 rounded-xl border border-slate-300 hover:bg-slate-50 text-xs font-semibold text-slate-700 cursor-pointer"
              >
                Reset
              </button>
            </div>
          </form>

          {loadingRides ? (
            <div className="bg-white rounded-2xl border border-slate-200 p-10 text-center text-sm text-slate-500">
              Loading scheduled carpool rides...
            </div>
          ) : displayedRides.length === 0 ? (
            <div className="bg-white rounded-2xl border border-slate-200 p-10 text-center text-sm text-slate-500">
              No matching carpool rides found. Try clearing filters or switch to Instant Bike/Auto/Cab!
            </div>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {displayedRides.map((ride) => {
                const drv = driverProfiles[ride.driverId];
                const isOwnRide = ride.driverId === profile?.authUserId;
                const canBook = ride.status === 'AVAILABLE' && ride.availableSeats > 0 && !isOwnRide;
                const avatar = getProfileImageUrl(drv?.profileImage);

                return (
                  <div
                    key={ride.id}
                    className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-col justify-between gap-4 hover:border-emerald-300 transition-all"
                  >
                    <div>
                      <div className="flex items-start justify-between gap-2">
                        <div className="flex items-center gap-2 text-lg font-bold text-slate-900">
                          <MapPin className="h-5 w-5 text-emerald-600 shrink-0" />
                          <span>{ride.pickupLocation}</span>
                          <ArrowRight className="h-4 w-4 text-slate-400 shrink-0" />
                          <span>{ride.dropLocation}</span>
                        </div>
                        <span
                          className={`px-2.5 py-0.5 rounded-full text-xs font-semibold ${
                            ride.status === 'AVAILABLE'
                              ? 'bg-emerald-100 text-emerald-700'
                              : 'bg-slate-200 text-slate-700'
                          }`}
                        >
                          {ride.status}
                        </span>
                      </div>

                      <div className="mt-3 flex flex-wrap gap-4 text-xs text-slate-600">
                        <span className="flex items-center gap-1.5">
                          <Calendar className="h-3.5 w-3.5 text-slate-400" /> {ride.rideDate}
                        </span>
                        <span className="flex items-center gap-1.5">
                          <Clock className="h-3.5 w-3.5 text-slate-400" /> {ride.rideTime}
                        </span>
                        <span className="flex items-center gap-1.5 font-semibold text-emerald-700">
                          <Users className="h-3.5 w-3.5" /> {ride.availableSeats} seat(s) left
                        </span>
                      </div>

                      {drv && (
                        <div className="mt-4 p-3 rounded-xl bg-slate-50 border border-slate-200/80 flex items-center justify-between gap-3">
                          <div className="flex items-center gap-3 min-w-0">
                            {avatar ? (
                              <img src={avatar} alt={drv.name} className="h-10 w-10 rounded-full object-cover" />
                            ) : (
                              <div className="h-10 w-10 rounded-full bg-amber-100 text-amber-800 flex items-center justify-center font-bold">
                                {drv.name.charAt(0).toUpperCase()}
                              </div>
                            )}
                            <div className="min-w-0">
                              <p className="text-sm font-bold text-slate-900 truncate">{drv.name}</p>
                              <p className="text-xs text-slate-500 truncate">
                                {drv.gender || 'Verified'} · {drv.vehicleModel || 'Cab'} {drv.vehicleNumber ? `(${drv.vehicleNumber})` : ''}
                              </p>
                            </div>
                          </div>
                          <span className="inline-flex items-center gap-1 text-xs font-bold text-amber-600 shrink-0">
                            <Star className="h-3.5 w-3.5 fill-amber-400 text-amber-500" />
                            {drv.rating?.toFixed(1) ?? '5.0'}
                          </span>
                        </div>
                      )}
                    </div>

                    <div className="pt-4 border-t border-slate-100 flex items-center justify-between">
                      <div>
                        <span className="text-xl font-extrabold text-slate-900">₹{ride.price}</span>
                        <span className="text-xs text-slate-500"> / seat</span>
                      </div>
                      <div className="flex items-center gap-2">
                        {drv && (
                          <button
                            type="button"
                            onClick={() => setDriverModalProfile(drv)}
                            className="px-3 py-2 rounded-xl border border-slate-300 hover:bg-slate-50 text-xs font-semibold text-slate-700 flex items-center gap-1.5 cursor-pointer"
                          >
                            <User className="h-3.5 w-3.5" />
                            Captain Info
                          </button>
                        )}
                        <button
                          type="button"
                          disabled={!canBook}
                          onClick={() => {
                            setBookingRide(ride);
                            setSeatsBooked(1);
                          }}
                          className="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 disabled:bg-slate-200 disabled:text-slate-500 text-white text-xs font-bold cursor-pointer"
                        >
                          {isOwnRide ? 'Your Ride' : ride.status === 'FULL' ? 'Full' : 'Book Ride'}
                        </button>
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </>
      )}

      {/* Book Ride Modal */}
      {bookingRide && (
        <div className="fixed inset-0 bg-slate-950/60 flex items-center justify-center p-4 z-50">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl border border-slate-200">
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-bold text-slate-900">Confirm Ride Booking</h3>
              <button onClick={() => setBookingRide(null)} className="p-1 rounded-lg hover:bg-slate-100 cursor-pointer">
                <X className="h-5 w-5 text-slate-500" />
              </button>
            </div>
            <p className="text-sm text-slate-600 mt-2">
              <strong>{bookingRide.pickupLocation}</strong> → <strong>{bookingRide.dropLocation}</strong> on{' '}
              {bookingRide.rideDate} at {bookingRide.rideTime}
            </p>
            <div className="mt-3 p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-xs text-emerald-800 flex items-center gap-2">
              <Shield className="h-4 w-4 shrink-0" />
              <span>
                Booking under exact name: <strong>{profile?.name}</strong> (Profile #{profile?.id})
              </span>
            </div>
            <form onSubmit={handleBookRide} className="mt-4 space-y-4">
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">
                  Seats to Book (Max {bookingRide.availableSeats})
                </label>
                <input
                  type="number"
                  min={1}
                  max={bookingRide.availableSeats}
                  value={seatsBooked}
                  onChange={(e) => setSeatsBooked(Number(e.target.value))}
                  className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
                />
              </div>
              <div className="space-y-2">
                <label className="block text-xs font-semibold text-slate-600">Payment Method</label>
                <div className="grid grid-cols-4 gap-1.5">
                  {(['UPI', 'CARD', 'WALLET', 'CASH'] as const).map((pm) => (
                    <button
                      key={pm}
                      type="button"
                      onClick={() => setPaymentMethod(pm)}
                      className={`py-2 rounded-xl text-xs font-bold cursor-pointer ${
                        paymentMethod === pm ? 'bg-slate-900 text-amber-400' : 'bg-slate-100 text-slate-600'
                      }`}
                    >
                      {pm}
                    </button>
                  ))}
                </div>
              </div>
              <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-200 flex justify-between items-center text-sm">
                <span className="text-slate-600">Total Fare ({paymentMethod})</span>
                <span className="text-lg font-extrabold text-emerald-700">₹{bookingRide.price * seatsBooked}</span>
              </div>
              <div className="flex gap-2">
                <button
                  type="button"
                  onClick={() => setBookingRide(null)}
                  className="flex-1 py-2.5 rounded-xl border border-slate-300 text-sm font-semibold text-slate-700 cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={bookingLoading}
                  className="flex-1 py-2.5 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-bold cursor-pointer"
                >
                  {bookingLoading
                    ? 'Starting Checkout...'
                    : paymentMethod === 'CASH'
                    ? 'Confirm Cash Booking'
                    : 'Proceed to Razorpay'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Driver Info Modal */}
      {driverModalProfile && (
        <div className="fixed inset-0 bg-slate-950/60 flex items-center justify-center p-4 z-50">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl border border-slate-200">
            <div className="flex items-center justify-between mb-4">
              <h3 className="text-lg font-bold text-slate-900">Captain Details</h3>
              <button
                onClick={() => setDriverModalProfile(null)}
                className="p-1 rounded-lg hover:bg-slate-100 cursor-pointer"
              >
                <X className="h-5 w-5 text-slate-500" />
              </button>
            </div>
            <div className="flex items-center gap-4 mb-4">
              {getProfileImageUrl(driverModalProfile.profileImage) ? (
                <img
                  src={getProfileImageUrl(driverModalProfile.profileImage)!}
                  alt={driverModalProfile.name}
                  className="h-14 w-14 rounded-full object-cover border border-slate-200"
                />
              ) : (
                <div className="h-14 w-14 rounded-full bg-amber-100 text-amber-800 flex items-center justify-center text-xl font-bold">
                  {driverModalProfile.name.charAt(0).toUpperCase()}
                </div>
              )}
              <div>
                <h4 className="font-bold text-slate-900">{driverModalProfile.name}</h4>
                <p className="text-xs text-slate-500">
                  {driverModalProfile.role} · ★ {driverModalProfile.rating?.toFixed(1) ?? '5.0'}
                </p>
              </div>
            </div>
            <div className="space-y-2 text-sm border-t border-slate-100 pt-3">
              <p>
                <span className="text-slate-500">Phone:</span> {driverModalProfile.phone || 'Not listed'}
              </p>
              <p>
                <span className="text-slate-500">Gender:</span> {driverModalProfile.gender || 'Not specified'}
              </p>
              <p>
                <span className="text-slate-500">City:</span> {driverModalProfile.city || 'Not specified'}
              </p>
              {(driverModalProfile.vehicleModel || driverModalProfile.vehicleNumber) && (
                <p>
                  <span className="text-slate-500">Vehicle:</span> {driverModalProfile.vehicleModel}{' '}
                  {driverModalProfile.vehicleNumber ? `(${driverModalProfile.vehicleNumber})` : ''}
                </p>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Razorpay Payment Checkout Modal */}
      {pendingCheckout && token && profile && (
        <RazorpayCheckoutModal
          order={pendingCheckout.order}
          token={token}
          passengerName={profile.name}
          passengerEmail={profile.email}
          passengerPhone={profile.phone}
          routeSummary={pendingCheckout.routeSummary}
          onSuccess={pendingCheckout.onPaid}
          onCancel={() => {
            setPendingCheckout(null);
            setToast({ type: 'error', text: 'Payment checkout was cancelled before confirming the ride.' });
          }}
        />
      )}
    </div>
  );
}
