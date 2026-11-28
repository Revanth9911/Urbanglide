import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  Activity,
  ArrowRight,
  Calendar,
  CheckCircle2,
  Compass,
  MapPin,
  Search,
  ShieldCheck,
  Star,
  Ticket,
  UserCircle,
  Zap,
} from 'lucide-react';
import { authApi, bookingApi, rideApi, userApi } from '../api/client';
import { useAuth } from '../context/AuthContext';
import type { Booking, DriverBookingResponse, Ride } from '../types';

export function DashboardPage() {
  const { profile, token } = useAuth();
  const navigate = useNavigate();
  const isDriver = profile?.role === 'DRIVER';

  const [rides, setRides] = useState<Ride[]>([]);
  const [passengerBookings, setPassengerBookings] = useState<Booking[]>([]);
  const [driverBookings, setDriverBookings] = useState<DriverBookingResponse[]>([]);
  const [servicesHealth, setServicesHealth] = useState({ auth: false, user: false, ride: false });
  const [quickPickup, setQuickPickup] = useState('');
  const [quickDrop, setQuickDrop] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    async function loadDashboard() {
      if (!token || !profile) return;
      setLoading(true);
      try {
        const [allRides, authOk, userOk, rideOk] = await Promise.all([
          rideApi.getAllRides().catch(() => [] as Ride[]),
          authApi.health().then(() => true).catch(() => false),
          userApi.health().then(() => true).catch(() => false),
          rideApi.health().then(() => true).catch(() => false),
        ]);

        if (!active) return;
        setRides(allRides);
        setServicesHealth({ auth: authOk, user: userOk, ride: rideOk });

        if (isDriver) {
          const dBookings = await bookingApi.getMyDriverBookings(token).catch(() => []);
          if (active) setDriverBookings(dBookings);
        } else {
          const pBookings = await bookingApi.getMyPassengerBookings(token).catch(() => []);
          if (active) setPassengerBookings(pBookings);
        }
      } finally {
        if (active) setLoading(false);
      }
    }
    loadDashboard();
    return () => {
      active = false;
    };
  }, [token, profile, isDriver]);

  const availableRides = rides.filter((r) => r.status === 'AVAILABLE');
  const myDriverRides = rides.filter((r) => r.driverId === profile?.authUserId);
  const confirmedBookings = isDriver
    ? driverBookings.filter((b) => b.status === 'CONFIRMED')
    : passengerBookings.filter((b) => b.status === 'CONFIRMED');
  const totalRevenue = driverBookings
    .filter((b) => b.status === 'CONFIRMED')
    .reduce((acc, b) => acc + (b.totalPrice || 0), 0);

  return (
    <div className="space-y-6">
      {/* Visual Hero Banner */}
      <div className="relative rounded-3xl overflow-hidden bg-slate-950 text-white shadow-xl border border-slate-800">
        <img
          src={isDriver ? '/images/captain-banner.jpg' : '/images/hero-mobility.jpg'}
          alt="UrbanGlide Hero"
          className="absolute inset-0 w-full h-full object-cover opacity-35"
        />
        <div className="absolute inset-0 bg-gradient-to-r from-slate-950 via-slate-950/85 to-slate-950/50" />

        <div className="relative z-10 p-6 sm:p-8 lg:p-10 flex flex-col lg:flex-row lg:items-center justify-between gap-6">
          <div className="max-w-xl">
            <span
              className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold uppercase tracking-wide ${
                isDriver
                  ? 'bg-amber-400 text-slate-950'
                  : 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/30'
              }`}
            >
              <CheckCircle2 className="h-3.5 w-3.5" />
              {isDriver ? 'Rapido Captain Mode' : 'UrbanGlide Rider Hub'}
            </span>
            <h1 className="text-2xl sm:text-4xl font-bold mt-3 tracking-tight">
              Welcome back, {profile?.name}
            </h1>
            <p className="text-slate-300 text-sm mt-2">
              {profile?.city ? `${profile.city} · ` : ''}
              {profile?.gender ? `${profile.gender} · ` : ''}
              {profile?.vehicleModel ? `${profile.vehicleModel} (${profile.vehicleNumber || 'No plate'})` : profile?.phone || 'Synced with MySQL & JWT'}
            </p>

            {!isDriver && (
              <div className="mt-5 flex flex-col sm:flex-row gap-2 bg-white/10 backdrop-blur-md p-2 rounded-2xl border border-white/15">
                <input
                  type="text"
                  value={quickPickup}
                  onChange={(e) => setQuickPickup(e.target.value)}
                  placeholder="Pickup city or hub..."
                  className="flex-1 bg-slate-900/70 text-white placeholder-slate-400 px-3.5 py-2 rounded-xl text-sm focus:outline-none"
                />
                <input
                  type="text"
                  value={quickDrop}
                  onChange={(e) => setQuickDrop(e.target.value)}
                  placeholder="Drop destination..."
                  className="flex-1 bg-slate-900/70 text-white placeholder-slate-400 px-3.5 py-2 rounded-xl text-sm focus:outline-none"
                />
                <button
                  onClick={() =>
                    navigate(`/find-rides?pickup=${encodeURIComponent(quickPickup)}&drop=${encodeURIComponent(quickDrop)}`)
                  }
                  className="px-4 py-2 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-bold text-sm flex items-center justify-center gap-1.5 cursor-pointer"
                >
                  <Search className="h-4 w-4" /> Go
                </button>
              </div>
            )}
          </div>

          <div className="flex flex-wrap gap-3">
            {isDriver ? (
              <Link
                to="/my-rides"
                className="px-5 py-3 rounded-xl bg-amber-400 hover:bg-amber-300 text-slate-950 font-bold text-sm flex items-center gap-2 shadow-lg shadow-amber-400/20"
              >
                <Zap className="h-4 w-4" />
                Open Captain Dispatch
              </Link>
            ) : (
              <Link
                to="/find-rides"
                className="px-5 py-3 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-bold text-sm flex items-center gap-2 shadow-lg shadow-emerald-500/20"
              >
                <Compass className="h-4 w-4" />
                Book Instant or Carpool Ride
              </Link>
            )}
          </div>
        </div>
      </div>

      {/* Vehicle Tiers Strip */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        {[
          {
            tier: 'Bike Taxi',
            subtitle: 'Beat traffic · Fastest solo ride',
            rate: '₹8 / km',
            eta: '3 min pickup',
            img: '/images/tier-bike.jpg',
            badge: 'RAPID',
          },
          {
            tier: 'City Auto',
            subtitle: 'Doorstep comfort · Up to 3 riders',
            rate: '₹13 / km',
            eta: '5 min pickup',
            img: '/images/tier-auto.jpg',
            badge: 'POPULAR',
          },
          {
            tier: 'Prime Cab & Carpool',
            subtitle: 'AC Sedan · Intercity & Office',
            rate: '₹18 / km',
            eta: '6 min pickup',
            img: '/images/tier-cab.jpg',
            badge: 'COMFORT',
          },
        ].map((item) => (
          <Link
            key={item.tier}
            to={isDriver ? '/my-rides' : '/find-rides'}
            className="group bg-white rounded-2xl border border-slate-200 p-4 shadow-sm hover:shadow-md hover:border-emerald-300 transition-all flex items-center gap-4"
          >
            <img
              src={item.img}
              alt={item.tier}
              className="h-20 w-24 rounded-xl object-cover bg-slate-50 border border-slate-100 group-hover:scale-105 transition-transform shrink-0"
            />
            <div className="min-w-0 flex-1">
              <div className="flex items-center justify-between gap-2">
                <span className="text-[10px] font-bold uppercase tracking-wider px-2 py-0.5 rounded-full bg-amber-100 text-amber-800">
                  {item.badge}
                </span>
                <span className="text-xs font-semibold text-emerald-700">{item.eta}</span>
              </div>
              <h3 className="font-bold text-slate-900 mt-1">{item.tier}</h3>
              <p className="text-xs text-slate-500 truncate">{item.subtitle}</p>
              <p className="text-sm font-bold text-slate-900 mt-1">{item.rate}</p>
            </div>
          </Link>
        ))}
      </div>

      {/* KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <div className="flex items-center justify-between text-slate-500 text-xs font-semibold uppercase">
            <span>Available Rides</span>
            <Compass className="h-4 w-4 text-emerald-600" />
          </div>
          <p className="text-3xl font-bold text-slate-900 mt-2">{availableRides.length}</p>
          <p className="text-xs text-slate-500 mt-1">Across {rides.length} total scheduled rides</p>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <div className="flex items-center justify-between text-slate-500 text-xs font-semibold uppercase">
            <span>{isDriver ? 'Published Rides' : 'My Bookings'}</span>
            <Ticket className="h-4 w-4 text-indigo-600" />
          </div>
          <p className="text-3xl font-bold text-slate-900 mt-2">
            {isDriver ? myDriverRides.length : passengerBookings.length}
          </p>
          <p className="text-xs text-slate-500 mt-1">{confirmedBookings.length} confirmed</p>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <div className="flex items-center justify-between text-slate-500 text-xs font-semibold uppercase">
            <span>{isDriver ? 'Captain Earnings' : 'Account Rating'}</span>
            <Star className="h-4 w-4 text-amber-500" />
          </div>
          <p className="text-3xl font-bold text-slate-900 mt-2">
            {isDriver ? `₹${totalRevenue}` : `${profile?.rating?.toFixed(1) ?? '5.0'} ★`}
          </p>
          <p className="text-xs text-slate-500 mt-1">
            {isDriver
              ? `${driverBookings.filter((b) => b.status === 'PENDING').length} pending booking requests`
              : 'Verified commuter rating'}
          </p>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <div className="flex items-center justify-between text-slate-500 text-xs font-semibold uppercase">
            <span>Gateway &amp; Services</span>
            <Activity className="h-4 w-4 text-emerald-600" />
          </div>
          <div className="flex flex-wrap gap-1.5 mt-3">
            {[
              { name: 'Auth', ok: servicesHealth.auth },
              { name: 'User', ok: servicesHealth.user },
              { name: 'Ride', ok: servicesHealth.ride },
            ].map((s) => (
              <span
                key={s.name}
                className={`px-2.5 py-1 rounded-full text-xs font-semibold ${
                  s.ok ? 'bg-emerald-100 text-emerald-700' : 'bg-rose-100 text-rose-700'
                }`}
              >
                {s.name}: {s.ok ? 'UP' : 'DOWN'}
              </span>
            ))}
          </div>
        </div>
      </div>

      {/* Main Content Split */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
          <div className="flex items-center justify-between mb-4">
            <h2 className="text-lg font-bold text-slate-900">
              {isDriver ? 'Recent Passenger Bookings (Exact Names)' : 'Latest Available Carpool Rides'}
            </h2>
            <Link
              to={isDriver ? '/my-rides' : '/find-rides'}
              className="text-xs font-semibold text-emerald-600 hover:text-emerald-700 flex items-center gap-1"
            >
              View all <ArrowRight className="h-3.5 w-3.5" />
            </Link>
          </div>

          {loading ? (
            <p className="text-sm text-slate-500 py-6">Syncing live data...</p>
          ) : isDriver ? (
            driverBookings.length === 0 ? (
              <div className="text-center py-8 text-sm text-slate-500">
                No passenger bookings yet. Open Captain Dispatch to publish rides or go online!
              </div>
            ) : (
              <div className="space-y-3">
                {driverBookings.slice(0, 5).map((b) => (
                  <div
                    key={b.id}
                    className="p-4 rounded-xl border border-slate-200 flex items-center justify-between gap-3"
                  >
                    <div>
                      <p className="font-bold text-slate-900">
                        {b.passengerName} <span className="text-xs font-normal text-slate-500">· {b.seatsBooked} seat(s)</span>
                      </p>
                      <p className="text-xs text-slate-500 mt-0.5">
                        {b.pickupLocation && b.dropLocation
                          ? `${b.pickupLocation} → ${b.dropLocation} · ${b.rideDate}`
                          : `Ride #${b.rideId}`}
                      </p>
                    </div>
                    <div className="text-right">
                      <span className="font-bold text-emerald-700 block">₹{b.totalPrice}</span>
                      <span className="text-[11px] font-semibold text-slate-600">{b.status}</span>
                    </div>
                  </div>
                ))}
              </div>
            )
          ) : availableRides.length === 0 ? (
            <div className="text-center py-8 text-sm text-slate-500">
              No scheduled rides available right now. Try Instant Bike/Auto/Cab in Find Rides!
            </div>
          ) : (
            <div className="space-y-3">
              {availableRides.slice(0, 5).map((ride) => (
                <div
                  key={ride.id}
                  className="p-4 rounded-xl border border-slate-200 hover:border-emerald-300 transition-colors flex flex-col sm:flex-row sm:items-center justify-between gap-3"
                >
                  <div>
                    <div className="flex items-center gap-2 font-semibold text-slate-900">
                      <MapPin className="h-4 w-4 text-emerald-600" />
                      <span>{ride.pickupLocation}</span>
                      <ArrowRight className="h-3.5 w-3.5 text-slate-400" />
                      <span>{ride.dropLocation}</span>
                    </div>
                    <div className="flex items-center gap-4 text-xs text-slate-500 mt-1.5">
                      <span className="flex items-center gap-1">
                        <Calendar className="h-3.5 w-3.5" /> {ride.rideDate} at {ride.rideTime}
                      </span>
                      <span>{ride.availableSeats} seat(s) left</span>
                    </div>
                  </div>
                  <div className="flex items-center gap-3">
                    <span className="text-base font-bold text-emerald-700">₹{ride.price}</span>
                    <Link
                      to="/find-rides"
                      className="px-3.5 py-2 rounded-xl bg-slate-900 hover:bg-slate-800 text-white text-xs font-semibold"
                    >
                      Book
                    </Link>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Synced Identity Card */}
        <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-bold text-slate-900">Synced Identity</h2>
            <ShieldCheck className="h-5 w-5 text-emerald-600" />
          </div>
          <div className="space-y-2.5 text-sm">
            <div className="flex justify-between py-2 border-b border-slate-100">
              <span className="text-slate-500">Name</span>
              <span className="font-semibold text-slate-900">{profile?.name}</span>
            </div>
            <div className="flex justify-between py-2 border-b border-slate-100">
              <span className="text-slate-500">Email</span>
              <span className="font-medium text-slate-900 truncate max-w-[180px]">{profile?.email}</span>
            </div>
            <div className="flex justify-between py-2 border-b border-slate-100">
              <span className="text-slate-500">Phone</span>
              <span className="font-medium text-slate-900">{profile?.phone || '—'}</span>
            </div>
            <div className="flex justify-between py-2 border-b border-slate-100">
              <span className="text-slate-500">Gender</span>
              <span className="font-medium text-slate-900">{profile?.gender || '—'}</span>
            </div>
            <div className="flex justify-between py-2 border-b border-slate-100">
              <span className="text-slate-500">Auth / Profile ID</span>
              <span className="font-mono text-xs bg-slate-100 px-2 py-0.5 rounded">
                #{profile?.authUserId} / #{profile?.id}
              </span>
            </div>
          </div>
          <Link
            to="/profile"
            className="w-full py-2.5 px-4 rounded-xl border border-slate-300 hover:bg-slate-50 text-slate-800 text-xs font-semibold flex items-center justify-center gap-2"
          >
            <UserCircle className="h-4 w-4" />
            Manage Profile &amp; JWT Token
          </Link>
        </div>
      </div>
    </div>
  );
}
